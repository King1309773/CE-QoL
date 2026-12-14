package dev.rlcraftceaddons.ceqol.compat.freecam;

import dev.rlcraftceaddons.ceqol.compat.freecam.bootstrap.FreeCamCullingTransformer;
import org.junit.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

public class FreeCamCullingTransformerTest {
    private static final String TARGET = "meldexun/entityculling/util/CullingThread";
    private static final String MINECRAFT = "net/minecraft/client/Minecraft";
    private static final String ENTITY = "Lnet/minecraft/entity/Entity;";

    @Test public void redirectsOnlyTheWorkerViewLookup() {
        for (String originalName : new String[]{"getRenderViewEntity", "func_175606_aa"}) {
            byte[] original = worker(originalName, 1);
            byte[] updated = transform(original);
            ClassNode node = new ClassNode();
            new ClassReader(updated).accept(node, 0);
            MethodInsnNode view = viewCall(node.methods.get(0));
            assertEquals(Opcodes.INVOKESTATIC, view.getOpcode());
            assertEquals("cameraForCulling", view.name);
            assertEquals("(L" + MINECRAFT + ";)" + ENTITY, view.desc);
            MethodInsnNode otherLookup = viewCall(node.methods.get(1));
            assertEquals(originalName, otherLookup.name);
            assertEquals(MINECRAFT, otherLookup.owner);
        }
    }

    @Test public void leavesUnrecognizedOrAmbiguousWorkersAlone() {
        byte[] noMatch = worker("someOtherCameraLookup", 1);
        byte[] ambiguous = worker("getRenderViewEntity", 2);
        assertSame(noMatch, transform(noMatch));
        assertSame(ambiguous, transform(ambiguous));
    }

    private static byte[] transform(byte[] bytes) {
        return new FreeCamCullingTransformer().transform(null, TARGET.replace('/', '.'), bytes);
    }

    private static MethodInsnNode viewCall(MethodNode method) {
        return (MethodInsnNode) method.instructions.get(1);
    }

    private static byte[] worker(String cameraMethod, int lookups) {
        ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, TARGET, null, "java/lang/Thread", null);
        writeMethod(writer, "run", cameraMethod, lookups);
        writeMethod(writer, "unrelated", cameraMethod, 1);
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static void writeMethod(ClassWriter writer, String name, String cameraMethod, int lookups) {
        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC, name, "()V", null, null);
        method.visitCode();
        for (int lookup = 0; lookup < lookups; lookup++) {
            method.visitInsn(Opcodes.ACONST_NULL);
            method.visitMethodInsn(Opcodes.INVOKEVIRTUAL, MINECRAFT, cameraMethod, "()" + ENTITY, false);
            method.visitInsn(Opcodes.POP);
        }
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(1, 1);
        method.visitEnd();
    }
}
