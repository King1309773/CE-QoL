import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Instruments a disposable copy of v涛.4's pinned HEI. */
public final class PatchHeiPhases {
    private static final String TARGET = "mezz/jei/gui/recipes/RecipesGui.class";
    private static final String PROBE = "smoke/FrameBench$HeiPhases";

    public static void main(String[] args) throws IOException {
        Path input = Paths.get(args[0]), output = Paths.get(args[1]);
        if (input.toAbsolutePath().normalize().equals(output.toAbsolutePath().normalize())) {
            throw new IOException("Expected separate input and output JARs");
        }
        try (ZipFile original = new ZipFile(input.toFile())) {
            ZipEntry target = original.getEntry(TARGET);
            if (target == null) throw new IOException("HEI RecipesGui is missing");
            byte[] patched;
            try (InputStream in = original.getInputStream(target)) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                copy(in, bytes);
                patched = instrument(bytes.toByteArray());
            }
            try (ZipOutputStream result = new ZipOutputStream(Files.newOutputStream(output))) {
                Enumeration<? extends ZipEntry> entries = original.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    result.putNextEntry(new ZipEntry(entry.getName()));
                    if (TARGET.equals(entry.getName())) result.write(patched);
                    else try (InputStream in = original.getInputStream(entry)) {
                        copy(in, result);
                    }
                    result.closeEntry();
                }
            }
        }
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[8192];
        int count;
        while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
    }

    private static byte[] instrument(byte[] bytes) throws IOException {
        ClassReader reader = new ClassReader(bytes);
        ClassNode gui = new ClassNode();
        reader.accept(gui, 0);
        hook(gui, "updateLayout", "()V", "Layout");
        hook(gui, "func_73863_a", "(IIF)V", "Draw");
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        gui.accept(writer);
        return writer.toByteArray();
    }

    private static void hook(ClassNode gui, String name, String signature, String phase) throws IOException {
        for (MethodNode method : gui.methods) {
            if (!name.equals(method.name) || !signature.equals(method.desc)) continue;
            method.instructions.insert(call("enter" + phase));
            int exits = 0;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (instruction.getOpcode() == Opcodes.RETURN) {
                    method.instructions.insertBefore(instruction, call("exit" + phase));
                    exits++;
                }
            }
            if (exits > 0) return;
        }
        throw new IOException("Unexpected HEI method " + name);
    }

    private static MethodInsnNode call(String method) {
        return new MethodInsnNode(Opcodes.INVOKESTATIC, PROBE, method, "()V", false);
    }
}
