package dev.rlcraftceaddons.ceqol.compat.ime;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import java.lang.reflect.Method;
import org.lwjgl.opengl.Display;

/** Reads the game's existing Windows IME context without opening or changing it. */
final class WindowsIme {
    private static final int MAX_BYTES = 65536;
    private static final int MAX_LISTS = 8;
    private final Imm32 imm;
    private final Method glfwWindow;
    private final Method win32Window;
    private final TsfCandidates tsf;
    private final IntByReference listCount = new IntByReference();
    private Memory buffer;

    WindowsIme() throws ReflectiveOperationException {
        glfwWindow = Display.class.getMethod("getWindow");
        win32Window = glfwNativeClass().getMethod("glfwGetWin32Window", long.class);
        imm = Native.loadLibrary("imm32", Imm32.class);
        tsf = new TsfCandidates();
    }

    private static Class<?> glfwNativeClass() throws ClassNotFoundException {
        try {
            return Class.forName("org.lwjgl.glfw.GLFWNativeWin32");
        } catch (ClassNotFoundException standardPackageAbsent) {
            return Class.forName("org.lwjgl3.glfw.GLFWNativeWin32");
        }
    }

    ImeCandidates currentPage() throws ReflectiveOperationException {
        ImeCandidates page = tsf.currentPage();
        if (!page.entries.isEmpty()) return page;
        return immPage();
    }

    private ImeCandidates immPage() throws ReflectiveOperationException {
        long window = ((Number) glfwWindow.invoke(null)).longValue();
        if (window == 0) return ImeCandidates.EMPTY;
        long hwnd = ((Number) win32Window.invoke(null, window)).longValue();
        if (hwnd == 0) return ImeCandidates.EMPTY;
        Pointer handle = new Pointer(hwnd);
        Pointer context = imm.ImmGetContext(handle);
        if (context == null) return ImeCandidates.EMPTY;
        try {
            listCount.setValue(0);
            imm.ImmGetCandidateListCountW(context, listCount);
            int lists = Math.min(Math.max(1, listCount.getValue()), MAX_LISTS);
            for (int index = 0; index < lists; index++) {
                int required = imm.ImmGetCandidateListW(context, index, null, 0);
                if (required <= 0 || required > MAX_BYTES) continue;
                if (buffer == null || buffer.size() < required) buffer = new Memory(required);
                int written = imm.ImmGetCandidateListW(context, index, buffer, required);
                if (written <= 0 || written > required) continue;
                ImeCandidates page = ImeCandidates.read(buffer.getByteArray(0, written));
                if (!page.entries.isEmpty()) return page;
            }
            return ImeCandidates.EMPTY;
        } finally {
            imm.ImmReleaseContext(handle, context);
        }
    }

    public interface Imm32 extends StdCallLibrary {
        Pointer ImmGetContext(Pointer window);
        int ImmReleaseContext(Pointer window, Pointer context);
        int ImmGetCandidateListCountW(Pointer context, IntByReference count);
        int ImmGetCandidateListW(Pointer context, int index, Pointer buffer, int size);
    }
}
