package dev.rlcraftceaddons.ceqol.compat.client.bootstrap;

import org.junit.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import static org.junit.Assert.*;
import static org.objectweb.asm.Opcodes.*;

public class PackRenderTransformerTest {
    private final PackRenderTransformer transformer=new PackRenderTransformer();

    private static byte[] sample(String target,String method,String descriptor) {
        ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        out.visit(V1_8,ACC_PUBLIC,target.replace('.','/'),null,"java/lang/Object",null);
        MethodVisitor m=out.visitMethod(ACC_PUBLIC,method,descriptor,null,null);
        m.visitCode();
        m.visitInsn(RETURN);
        m.visitMaxs(0,0);
        m.visitEnd();
        out.visitEnd();
        return out.toByteArray();
    }

    private void check(String target,String method,String desc,String hook) {
        byte[] original=sample(target,method,desc);
        assertSame(original,transformer.transform(target,"other.Class",original));
        byte[] changed=transformer.transform(target,target,original);
        assertNotSame(original,changed);
        assertSame(changed,transformer.transform(target,target,changed));
        ClassNode node=new ClassNode();
        new ClassReader(changed).accept(node,0);
        MethodNode m=node.methods.get(0);
        assertEquals(hook,((MethodInsnNode)m.instructions.get(1)).name);
        assertEquals(IFEQ,m.instructions.get(2).getOpcode());
        assertEquals(RETURN,m.instructions.get(3).getOpcode());
        byte[] overload=sample(target,method,"()V");
        assertSame(overload,transformer.transform(target,target,overload));
    }

    @Test public void renderLibAndVanillaUseStaticEntityDraw() {
        for (String name:new String[]{"renderEntityStatic","func_188388_a"})
            check("net.minecraft.client.renderer.entity.RenderManager",name,
                    "(Lnet/minecraft/entity/Entity;FZ)V","skipAnimal");
    }

    @Test public void filtersParticlesAtAdmissionOnly() {
        for (String name:new String[]{"addEffect","func_78873_a"})
            check("net.minecraft.client.particle.ParticleManager",name,
                    "(Lnet/minecraft/client/particle/Particle;)V","skipParticle");
    }
}
