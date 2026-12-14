package dev.rlcraftceaddons.ceqol.compat.glow;

import dev.rlcraftceaddons.ceqol.compat.glow.bootstrap.MobGlowTransformer;
import org.junit.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.junit.Assert.*;

public class MobGlowTransformerTest {
    private static final String TARGET = "net.minecraft.client.renderer.RenderGlobal";
    private final MobGlowTransformer transformer = new MobGlowTransformer();

    private static byte[] fixture(String methodName, String glowName, int count) {
        ClassWriter out = new ClassWriter(0);
        out.visit(Opcodes.V1_8,Opcodes.ACC_PUBLIC,TARGET.replace('.','/'),null,"java/lang/Object",null);
        String entity = "net/minecraft/entity/Entity";
        String signature = "(L"+entity+";L"+entity+";Lnet/minecraft/client/renderer/culling/ICamera;)Z";
        if (methodName.equals("shouldRenderOutlines")) signature = "(L"+entity+";)Z";
        for(String name : new String[]{methodName,"otherPass"}) {
            MethodVisitor mv = out.visitMethod(Opcodes.ACC_PRIVATE,name,signature,null,null);
            mv.visitCode();
            for(int i=0;i<count;i++) {
                if(i>0) mv.visitInsn(Opcodes.POP);
                mv.visitVarInsn(Opcodes.ALOAD,1);
                mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL,entity,glowName,"()Z",false);
            }
            mv.visitInsn(Opcodes.IRETURN);
            mv.visitMaxs(1,4);
            mv.visitEnd();
        }
        out.visitEnd();
        return out.toByteArray();
    }

    @Test public void onlyRedirectsOneOutlineQueryInDevAndPack() {
        for(boolean dev:new boolean[]{true,false}) {
            String name=dev?"isGlowing":"func_184202_aL";
            byte[] raw=fixture(dev?"isOutlineActive":"func_184383_a",name,1);
            byte[] updated=transformer.transform(null,TARGET,raw);
            ClassNode node=new ClassNode();
            new ClassReader(updated).accept(node,0);
            MethodInsnNode hooked=(MethodInsnNode)node.methods.get(0).instructions.get(1);
            assertEquals(Opcodes.INVOKESTATIC,hooked.getOpcode());
            assertEquals("visible",hooked.name);
            assertEquals("(Lnet/minecraft/entity/Entity;)Z",hooked.desc);
            assertEquals(name,((MethodInsnNode)node.methods.get(1).instructions.get(1)).name);
            assertSame(updated,transformer.transform(null,TARGET,updated));
        }
    }

    @Test public void hooksRenderLibWhenItReplacesTheVanillaPass() {
        byte[] raw=fixture("shouldRenderOutlines","func_184202_aL",1);
        byte[] updated=transformer.transform(null,"meldexun.renderlib.renderer.entity.EntityRenderer",raw);
        ClassNode node=new ClassNode();
        new ClassReader(updated).accept(node,0);
        assertEquals("visible",((MethodInsnNode)node.methods.get(0).instructions.get(1)).name);
        assertEquals("func_184202_aL",((MethodInsnNode)node.methods.get(1).instructions.get(1)).name);
        assertSame(raw,transformer.transform(null,TARGET,raw));
    }

    @Test public void skipsUnrecognizedOrAmbiguousPasses() {
        byte[] multiple=fixture("isOutlineActive","isGlowing",2);
        assertSame(multiple,transformer.transform(null,TARGET,multiple));
        byte[] other=fixture("isOutlineActive","isInvisible",1);
        assertSame(other,transformer.transform(null,TARGET,other));
        byte[] compatible=fixture("isOutlineActive","isGlowing",1);
        assertSame(compatible,transformer.transform(null,"net.minecraft.entity.Entity",compatible));
    }
}
