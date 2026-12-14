"""Run a muted Minecraft fixture on a Win32 desktop distinct from the input desktop."""
import argparse
import ctypes as ct
from ctypes import wintypes as wt
import json
import msvcrt
import os
from pathlib import Path
import subprocess
import sys
import uuid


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


def check(value):
    if not value:
        raise ct.WinError(ct.get_last_error())
    return value


def name(handle):
    check(handle)
    buffer = ct.create_unicode_buffer(256)
    check(object_info(handle, 2, buffer, ct.sizeof(buffer), None))  # UOI_NAME
    return buffer.value


def active_name():
    handle = input_desktop(0, False, 0x0001)  # DESKTOP_READOBJECTS
    if not handle and ct.get_last_error() == 5:
        # The lock screen can deny this read. A newly created desktop still remains
        # isolated because neither the launcher nor its probe switches desktops.
        return None
    check(handle)
    try:
        return name(handle)
    finally:
        close_desktop(handle)


def run_on(desktop, command, working, stdout, stderr, seconds, raw_arguments=None):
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
            result = wait(process.process, seconds * 1000)
            if result != 0:
                raise RuntimeError(f"Isolated child {process.pid} wait result: {result:#x}")
            status = wt.DWORD()
            check(exit_code(process.process, ct.byref(status)))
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
        foreground = active_name()
        print(f"Attached desktop={current}, active desktop={foreground or 'unreadable'}", flush=True)
        return 0 if current == sys.argv[2] and current != foreground else 1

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
    station = name(window_station())
    foreground = active_name()
    private = f"CEQoL-{uuid.uuid4().hex}"
    # No desktop switch. The test can draw its own windows on this independent desktop.
    handle = check(create_desktop(private, None, None, 0, 0x01FF, None))
    try:
        desktop = f"{station}\\{private}"
        probe_out = fixture / "desktop-probe.log"
        probe = [sys.executable, str(Path(__file__).resolve()), "--identify", private]
        status = run_on(desktop, probe, fixture, probe_out, fixture / "desktop-probe-error.log", 15)
        observed = active_name()
        if status or observed == private or (foreground is not None and observed is not None and foreground != observed):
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
        status = run_on(desktop, command, working, fixture / "stdout.log", fixture / "stderr.log",
                        args.timeout, raw)
        return status if 0 <= status < 256 else 1
    finally:
        close_desktop(handle)


if __name__ == "__main__":
    raise SystemExit(main())
