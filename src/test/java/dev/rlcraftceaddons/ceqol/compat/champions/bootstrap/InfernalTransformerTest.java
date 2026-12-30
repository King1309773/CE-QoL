package dev.rlcraftceaddons.ceqol.compat.champions.bootstrap;

import org.junit.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.junit.Assert.*;
import static org.objectweb.asm.Opcodes.*;

public class InfernalTransformerTest {
    private static final String TARGET="atomicstryker.infernalmobs.common.InfernalMobsCore";
    private static final String DESC="(Lnet/minecraft/entity/EntityLivingBase;)Z";
    private final InfernalTransformer transformer=new InfernalTransformer();

    private byte[] sample(boolean mob,boolean allow,boolean reject) {
        ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        out.visit(V1_8,ACC_PUBLIC,TARGET.replace('.','/'),null,"java/lang/Object",null);
        MethodVisitor m=out.visitMethod(ACC_PRIVATE,"isClassAllowed",DESC,null,null);
        m.visitCode();
        Label exit=new Label(),check=new Label();
        if (mob) {
            m.visitVarInsn(ALOAD,1);
            m.visitTypeInsn(INSTANCEOF,"net/minecraft/entity/monster/IMob");
            m.visitJumpInsn(IFEQ,exit);
        }
        m.visitVarInsn(ALOAD,1);
        m.visitTypeInsn(INSTANCEOF,"net/minecraft/entity/IEntityOwnable");
        m.visitJumpInsn(IFEQ,check);
        Label line=new Label();
        m.visitLabel(line);
        m.visitLineNumber(453,line);
        m.visitInsn(reject ? ICONST_0 : ICONST_1);
        m.visitInsn(IRETURN);
        m.visitLabel(check);
        m.visitVarInsn(ALOAD,0);
        m.visitVarInsn(ALOAD,1);
        m.visitMethodInsn(INVOKESPECIAL,TARGET.replace('.','/'),allow?"checkEntityClassAllowed":"other",DESC,false);
        m.visitInsn(IRETURN);
        m.visitLabel(exit);
        m.visitInsn(ICONST_0);
        m.visitInsn(IRETURN);
        m.visitMaxs(0,0);
        m.visitEnd();
        out.visitEnd();
        return out.toByteArray();
    }

    @Test public void onlyReplaceOwnerCheckOnce() {
        byte[] original=sample(true,true,true);
        assertSame(original,transformer.transform(TARGET,"other.Class",original));
        byte[] patched=transformer.transform(TARGET,TARGET,original);
        assertNotSame(original,patched);
        assertSame(patched,transformer.transform(TARGET,TARGET,patched));
        ClassNode node=new ClassNode();
        new ClassReader(patched).accept(node,0);
        int count=0;
        for (AbstractInsnNode ins:node.methods.get(0).instructions.toArray()) {
            if (ins.getOpcode()==INSTANCEOF) {
                assertEquals("net/minecraft/entity/monster/IMob",((TypeInsnNode)ins).desc);
                count++;
            } else if (ins instanceof MethodInsnNode) {
                String method=((MethodInsnNode)ins).name;
                assertEquals(count==1?"excludeOwnable":"checkEntityClassAllowed",method);
                count++;
            }
        }
        assertEquals(3,count);
    }

    @Test public void unknownLayoutsStayUntouched() {
        for (byte[] input:new byte[][]{sample(false,true,true),sample(true,false,true),sample(true,true,false)})
            assertSame(input,transformer.transform(TARGET,TARGET,input));
    }
}
