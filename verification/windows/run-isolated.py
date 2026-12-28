"""Run a muted Minecraft fixture on a private noninteractive Win32 window station."""
import argparse
import ctypes as ct
from ctypes import wintypes as wt
import json
import msvcrt
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import time
import uuid
import zipfile


class StartupInfo(ct.Structure):
    _fields_ = [
        ("cb", wt.DWORD), ("reserved", wt.LPWSTR), ("desktop", wt.LPWSTR),
        ("title", wt.LPWSTR), ("x", wt.DWORD), ("y", wt.DWORD),
        ("xSize", wt.DWORD), ("ySize", wt.DWORD), ("xChars", wt.DWORD),
        ("yChars", wt.DWORD), ("fill", wt.DWORD), ("flags", wt.DWORD),
        ("show", wt.WORD), ("reservedSize", wt.WORD), ("reservedBytes", ct.c_void_p),
        ("stdin", wt.HANDLE), ("stdout", wt.HANDLE), ("stderr", wt.HANDLE),
    ]


class ProcessInfo(ct.Structure):
    _fields_ = [("process", wt.HANDLE), ("thread", wt.HANDLE),
                ("pid", wt.DWORD), ("tid", wt.DWORD)]


def api(dll, name, result, *args):
    function = getattr(dll, name)
    function.argtypes = args
    function.restype = result
    return function


user = ct.WinDLL("user32", use_last_error=True)
kernel = ct.WinDLL("kernel32", use_last_error=True)
create_desktop = api(user, "CreateDesktopW", wt.HANDLE, wt.LPCWSTR, wt.LPCWSTR,
                     ct.c_void_p, wt.DWORD, wt.DWORD, ct.c_void_p)
close_desktop = api(user, "CloseDesktop", wt.BOOL, wt.HANDLE)
input_desktop = api(user, "OpenInputDesktop", wt.HANDLE, wt.DWORD, wt.BOOL, wt.DWORD)
thread_desktop = api(user, "GetThreadDesktop", wt.HANDLE, wt.DWORD)
window_station = api(user, "GetProcessWindowStation", wt.HANDLE)
create_station = api(user, "CreateWindowStationW", wt.HANDLE, wt.LPCWSTR, wt.DWORD, wt.DWORD, ct.c_void_p)
set_station = api(user, "SetProcessWindowStation", wt.BOOL, wt.HANDLE)
close_station = api(user, "CloseWindowStation", wt.BOOL, wt.HANDLE)
object_info = api(user, "GetUserObjectInformationW", wt.BOOL, wt.HANDLE, ct.c_int,
                  ct.c_void_p, wt.DWORD, ct.POINTER(wt.DWORD))
thread_id = api(kernel, "GetCurrentThreadId", wt.DWORD)
create_process = api(kernel, "CreateProcessW", wt.BOOL, wt.LPCWSTR, wt.LPWSTR,
                     ct.c_void_p, ct.c_void_p, wt.BOOL, wt.DWORD, ct.c_void_p,
                     wt.LPCWSTR, ct.POINTER(StartupInfo), ct.POINTER(ProcessInfo))
wait = api(kernel, "WaitForSingleObject", wt.DWORD, wt.HANDLE, wt.DWORD)
exit_code = api(kernel, "GetExitCodeProcess", wt.BOOL, wt.HANDLE, ct.POINTER(wt.DWORD))
terminate = api(kernel, "TerminateProcess", wt.BOOL, wt.HANDLE, wt.UINT)
close = api(kernel, "CloseHandle", wt.BOOL, wt.HANDLE)
get_clip = api(user, "GetClipCursor", wt.BOOL, ct.POINTER(wt.RECT))


def check(value):
    if not value:
        raise ct.WinError(ct.get_last_error())
    return value


def name(handle):
    check(handle)
    buffer = ct.create_unicode_buffer(256)
    check(object_info(handle, 2, buffer, ct.sizeof(buffer), None))  # UOI_NAME
    return buffer.value


def interactive(station):
    flags = (wt.DWORD * 3)()  # USEROBJECTFLAGS
    check(object_info(station, 1, flags, ct.sizeof(flags), None))
    return bool(flags[2] & 1)  # WSF_VISIBLE


def active_name():
    handle = input_desktop(0, False, 0x0001)  # DESKTOP_READOBJECTS
    if not handle and ct.get_last_error() == 5:
        # Fail closed when the lock screen prevents verifying input isolation.
        return None
    check(handle)
    try:
        return name(handle)
    finally:
        close_desktop(handle)


def cursor_rect():
    rect = wt.RECT()
    check(get_clip(ct.byref(rect)))
    return rect.left, rect.top, rect.right, rect.bottom


def build_guard(java, arguments, output):
    # Both the stock -cp "..." and Cleanroom's quoted argument file carry ASM.
    match = re.search(r'(?:^|\s)"?-(?:cp|classpath)"?\s+"([^"]+)"', arguments)
    jars = match.group(1).split(";") if match else []
    asm = next((p for p in jars if re.fullmatch(r"asm(?:-debug-all)?-[\d.]+\.jar", Path(p).name)), None)
    if not asm or not Path(asm).is_file():
        raise RuntimeError("Cannot compile cursor guard without the fixture's ASM library.")
    subprocess.run([Path(java).with_name("javac.exe"), "-proc:none", "-cp", asm, "-d", output,
                    Path(__file__).with_name("FixtureCursorGuard.java").resolve()],
                   check=True, timeout=30, creationflags=subprocess.CREATE_NO_WINDOW)
    jar = output / "cursor.jar"
    with zipfile.ZipFile(jar, "x") as archive:
        archive.writestr("META-INF/MANIFEST.MF",
                         "Manifest-Version: 1.0\r\nPremain-Class: ceqol.verification.cursor.FixtureCursorGuard\r\n\r\n")
        for file in output.glob("ceqol/verification/cursor/FixtureCursorGuard*.class"):
            archive.write(file, file.relative_to(output).as_posix())
    return "-javaagent:../" + output.name + "/" + jar.name


def run_on(desktop, command, working, stdout, stderr, seconds, raw_arguments=None):
    original_clip = cursor_rect()
    with open(os.devnull, "rb") as source, stdout.open("wb") as output, stderr.open("wb") as errors:
        handles = [msvcrt.get_osfhandle(stream.fileno()) for stream in (source, output, errors)]
        for handle in handles:
            os.set_handle_inheritable(handle, True)
        startup = StartupInfo()
        startup.cb = ct.sizeof(startup)
        startup.desktop = desktop
        startup.flags = 0x0100  # STARTF_USESTDHANDLES
        startup.stdin, startup.stdout, startup.stderr = handles
        process = ProcessInfo()
        text = subprocess.list2cmdline(command)
        if raw_arguments is not None:
            text += " " + raw_arguments
        command_line = ct.create_unicode_buffer(text)
        check(create_process(command[0], command_line, None, None, True, 0x08000000,
                             None, str(working), ct.byref(startup), ct.byref(process)))
        try:
            deadline = time.monotonic() + seconds
            target = desktop.split("\\")[-1]
            samples = 0
            while True:
                result = wait(process.process, 100)
                samples += 1
                # Never move the pointer or undo a restriction imposed by another app.
                observed_clip = cursor_rect()
                if observed_clip != original_clip:
                    raise RuntimeError(f"Desktop cursor limits changed from {original_clip} to {observed_clip}. Stopping the isolated child.")
                if result == 0:
                    break
                if result != 258 or time.monotonic() >= deadline:
                    raise RuntimeError(f"Isolated child {process.pid} wait result: {result:#x}")
                current = active_name()
                if not current or current == target:
                    raise RuntimeError("Cannot verify the input desktop. Stopping the isolated child.")
                attached = thread_desktop(process.tid)
                if attached and name(attached) != target:
                    raise RuntimeError("The child is on the wrong desktop.")
            status = wt.DWORD()
            check(exit_code(process.process, ct.byref(status)))
            if stdout.name == "stdout.log":
                with (stdout.parent / "desktop-probe.log").open("a", encoding="utf8") as log:
                    print(f"Guard checked {samples} times, cursor bounds unchanged {original_clip}", file=log)
            return status.value
        finally:
            if wait(process.process, 0) == 258:
                terminate(process.process, 124)
                wait(process.process, 5000)
            close(process.thread)
            close(process.process)


def main():
    if len(sys.argv) == 3 and sys.argv[1] == "--identify":
        current = name(thread_desktop(thread_id()))
        station = name(window_station())
        visible = interactive(window_station())
        print(f"Attached desktop={current}, station={station}, interactive={visible}", flush=True)
        return 0 if not visible and f"{station}\\{current}" == sys.argv[2] else 1

    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("java", type=Path, nargs="?")
    parser.add_argument("fixture", type=Path)
    parser.add_argument("--probe-only", action="store_true")
    parser.add_argument("--timeout", type=int, default=480)
    args = parser.parse_args()
    fixture = args.fixture.resolve(strict=True)
    build = Path(__file__).resolve().parents[2] / "build"
    if build.resolve() not in fixture.parents:
        parser.error("the fixture must be inside the workspace build directory")
    original = check(window_station())
    foreground = active_name()
    if not foreground:
        raise RuntimeError("Cannot verify the input desktop. Java was not started.")
    private = f"CEQoL-{uuid.uuid4().hex}"
    # A separate desktop on WinSta0 can still affect the interactive cursor.
    # Only this launcher changes station, briefly, to create the child's desktop.
    station = create_station(private, 0, 0x02000000, None)  # MAXIMUM_ALLOWED
    if not station and ct.get_last_error() == 5:
        # Windows can assign a noninteractive station for this logon even when named creation is denied.
        # The desktop remains unique. Never use an interactive station.
        station = create_station(None, 0, 0x02000000, None)
    check(station)
    handle = None
    try:
        station_name = name(station)
        if interactive(station) or not station_name or station_name == name(original):
            raise RuntimeError("Expected a private noninteractive window station.")
        check(set_station(station))
        try:
            handle = check(create_desktop(private, None, None, 0, 0x01FF, None))
        finally:
            check(set_station(original))
        desktop = f"{station_name}\\{private}"
        probe_out = fixture / "desktop-probe.log"
        probe = [sys.executable, str(Path(__file__).resolve()), "--identify", desktop]
        status = run_on(desktop, probe, fixture, probe_out, fixture / "desktop-probe-error.log", 15)
        observed = active_name()
        if status or observed == private or foreground != observed:
            raise RuntimeError("Cannot verify separate desktop; Java was not started.")
        print(probe_out.read_text().strip(), flush=True)
        if args.probe_only:
            return 0
        working = (fixture / "game").resolve(strict=True)
        options = (working / "options.txt").resolve(strict=True)
        if working.parent != fixture or options.parent != working:
            raise RuntimeError("Game options must be inside the fixture.")
        current = options.read_text(encoding="utf-8-sig").splitlines()
        lines = [line for line in current if not line.startswith(("soundCategory_master:", "fullscreen:"))]
        options.write_text("\n".join(lines + ["soundCategory_master:0.0", "fullscreen:false", ""]), encoding="utf-8")
        stock = fixture / "launch-stock.json"
        if stock.is_file():
            launch = json.loads(stock.read_text(encoding="utf-8-sig"))
            if Path(launch["WorkingDirectory"]).resolve() != working.resolve():
                raise RuntimeError("Stock launch directory must be inside the fixture.")
            command = [str(Path(launch["FilePath"]).resolve(strict=True))]
            raw = launch["Arguments"]
        else:
            if args.java is None:
                parser.error("the java executable is required")
            command = [str(args.java.resolve(strict=True)), "@" + str(fixture / "java.args")]
            raw = None
        with tempfile.TemporaryDirectory(dir=fixture, prefix="guard-") as temp:
            arguments = raw if raw is not None else (fixture / "java.args").read_text(encoding="utf-8-sig")
            command.insert(1, build_guard(command[0], arguments, Path(temp)))
            try:
                status = run_on(desktop, command, working, fixture / "stdout.log", fixture / "stderr.log",
                                args.timeout, raw)
            except (RuntimeError, OSError) as error:
                with probe_out.open("a", encoding="utf8") as log:
                    print(f"Guard aborted: {error}", file=log)
                raise
        return status if 0 <= status < 256 else 1
    finally:
        if handle:
            close_desktop(handle)
        close_station(station)


if __name__ == "__main__":
    raise SystemExit(main())
