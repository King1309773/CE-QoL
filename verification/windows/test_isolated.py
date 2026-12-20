"""No game, windows or native mouse operations. Use the fixture JDKs and ASM libraries."""
import importlib.util
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

SCRIPT = Path(__file__).with_name("run-isolated.py").resolve()
spec = importlib.util.spec_from_file_location("isolated", SCRIPT)
launcher = importlib.util.module_from_spec(spec)
spec.loader.exec_module(launcher)


class Isolation(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory(prefix="mouse test ", dir=SCRIPT.parents[2] / "build")
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.game = self.root / "game"
        self.game.mkdir()
        self.options = self.game / "options.txt"
        self.options.write_text("fullscreen:true\nsoundCategory_master:1.0\n", encoding="utf8")

    def run_fixture(self, stock):
        # Stand-ins fail before reaching any native code. Removing the guard must fail this test.
        java = Path(os.environ["CE_JAVA8" if stock else "CE_JAVA25"])
        cp = os.environ["CE_ASM8" if stock else "CE_ASM25"]
        package = "org.lwjgl.input" if stock else "org.lwjglx.input"
        source = self.root / "Mouse.java"
        source.write_text("package "+package+""";
public class Mouse {
    public static void setGrabbed(boolean grab) { throw new AssertionError("capture"); }
    public static void setCursorPosition(int x,int y) { throw new AssertionError("warp"); }
    public static void main(String[] args) {
        setGrabbed(true);
        setCursorPosition(20, 10);
        org.lwjgl.glfw.GLFW.glfwSetInputMode(1,0x33001,0x34003);
        org.lwjgl.glfw.GLFW.glfwSetCursorPos(1,1,2);
        org.lwjgl.glfw.GLFW.glfwSetInputMode(1,0x33002,1);
        if (!org.lwjgl.glfw.GLFW.passed) throw new AssertionError("non-cursor mode lost");
        System.out.println("PASS");
    }
}""", encoding="ascii")
        glfw = self.root / "GLFW.java"
        glfw.write_text("""package org.lwjgl.glfw;
public class GLFW {
    public static boolean passed;
    public static void glfwSetInputMode(long w,int mode,int value) {
        if(mode==0x33001) throw new AssertionError("GLFW capture");
        passed=true;
    }
    public static void glfwSetCursorPos(long w,double x,double y) { throw new AssertionError("GLFW warp"); }
}""", encoding="ascii")
        subprocess.run([java.with_name("javac.exe"), "-d", self.game, source, glfw],
                       check=True, creationflags=subprocess.CREATE_NO_WINDOW)
        args = ["-cp", ".;"+cp, package+".Mouse"]
        cmd = [sys.executable, "-B", SCRIPT]
        if stock:
            (self.root / "launch-stock.json").write_text(json.dumps(dict(
                FilePath=str(java), WorkingDirectory=str(self.game),
                Arguments='-cp "' + args[1] + '" ' + args[2])), encoding="utf8")
        else:
            (self.root / "java.args").write_text("".join('"'+s.replace("\\","/")+'"\n' for s in args), encoding="utf8")
            cmd.append(java)
        result = subprocess.run([*cmd, self.root], capture_output=True, text=True, timeout=40)
        err = self.root / "stderr.log"
        self.assertEqual(result.returncode, 0, result.stderr + (err.read_text(errors="replace") if err.exists() else ""))
        self.assertIn("PASS", (self.root / "stdout.log").read_text())
        self.assertIn("cursor bounds unchanged", (self.root/"desktop-probe.log").read_text())
        self.assertEqual(self.options.read_text().splitlines(), ["soundCategory_master:0.0","fullscreen:false"])

    def test_stock(self):
        self.run_fixture(True)

    def test_probe_has_no_input_station(self):
        with patch.object(sys, "argv", [str(SCRIPT), "--probe-only", str(self.root)]):
            self.assertEqual(launcher.main(), 0)
        self.assertIn("interactive=False", (self.root/"desktop-probe.log").read_text())

    def test_cleanroom(self):
        self.run_fixture(False)

    def test_changed_clip_stops_only_the_child(self):
        # Simulate a narrowed rectangle without ever changing the real desktop.
        with patch.object(launcher, "cursor_rect", create=True,
                          side_effect=[(0,0,1920,1080),(50,60,300,200)]):
            with self.assertRaisesRegex(RuntimeError, "cursor"):
                launcher.run_on(launcher.active_name(), [sys.executable, "-c", "import time;time.sleep(1)"],
                                self.root, self.root/"out", self.root/"err", 5)

    def test_unknown_input_desktop_refuses_launch(self):
        with patch.object(launcher, "active_name", return_value=None), \
                patch.object(sys, "argv", [str(SCRIPT), str(self.root)]):
            with self.assertRaisesRegex(RuntimeError, "desktop"):
                launcher.main()
        self.assertFalse((self.root/"stdout.log").exists())
        self.assertIn("fullscreen:true", self.options.read_text())


if __name__ == "__main__":
    unittest.main()
