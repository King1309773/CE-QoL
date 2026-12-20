// Minecraft 1.12.2 has signed classes in the default package. Keep the agent separate.
package ceqol.verification.cursor;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import org.objectweb.asm.*;

/** Loaded only by run-isolated.py, never by the distributed mod or the player's JVM. */
public final class FixtureCursorGuard implements ClassFileTransformer {
    // Forge's ASM 5 and Cleanroom's ASM 9 are already on their respective classpaths.
    private static final int API = "1.8".equals(System.getProperty("java.specification.version"))
            ? Opcodes.ASM5 : 9 << 16;

    public static void premain(String args, Instrumentation instrumentation) {
        // Resolve ASM before registering. A missing dependency must prevent startup.
        new ClassWriter(0);
        instrumentation.addTransformer(new FixtureCursorGuard());
        System.err.println("[fixture] cursor guard active");
    }

    @Override public byte[] transform(ClassLoader loader, String name, Class<?> old,
                                      ProtectionDomain domain, byte[] bytes) {
        if (name == null) return null;
        final String[] blocked;
        switch (name) {
            case "org/lwjgl/input/Mouse":
            case "org/lwjglx/input/Mouse":
                blocked = new String[]{"setGrabbed(Z)V", "setCursorPosition(II)V"};
                break;
            case "org/lwjgl/opengl/WindowsDisplay":
                blocked = new String[]{"setupCursorClipping(J)V", "resetCursorClipping()V",
                                       "centerCursor(J)V", "setCursorPosition(II)V"};
                break;
            case "org/lwjgl/glfw/GLFW":
                blocked = new String[]{"glfwSetCursorPos(JDD)V", "glfwSetInputMode(JII)V"};
                break;
            default: return null;
        }
        try {
            ClassReader reader = new ClassReader(bytes);
            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            int[] matched = {0};
            reader.accept(new ClassVisitor(API, writer) {
                @Override public MethodVisitor visitMethod(int flags, String method, String desc,
                                                           String signature, String[] exceptions) {
                    MethodVisitor out = super.visitMethod(flags, method, desc, signature, exceptions);
                    for (String target : blocked) {
                        if (!target.equals(method + desc)) continue;
                        matched[0]++;
                        if (method.equals("glfwSetInputMode")) {
                            // Keep unrelated modes (e.g. sticky keys) intact.
                            return new MethodVisitor(API, out) {
                                @Override public void visitCode() {
                                    super.visitCode();
                                    Label original = new Label();
                                    visitVarInsn(Opcodes.ILOAD, 2);
                                    visitLdcInsn(0x33001); // GLFW_CURSOR
                                    visitJumpInsn(Opcodes.IF_ICMPNE, original);
                                    visitInsn(Opcodes.RETURN);
                                    visitLabel(original);
                                    visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                                }
                            };
                        }
                        out.visitCode();
                        out.visitInsn(Opcodes.RETURN);
                        out.visitMaxs(0, 0);
                        out.visitEnd();
                        return null;
                    }
                    return out;
                }
            }, 0);
            if (matched[0] != blocked.length) throw new IllegalStateException("Unknown cursor API in " + name);
            System.err.println("[fixture] guarded " + name);
            return writer.toByteArray();
        } catch (Throwable error) {
            // A transformer exception would silently load the unguarded class.
            error.printStackTrace();
            return new byte[]{0}; // refuse to define an unguarded input backend
        }
    }
}
