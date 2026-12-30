package dev.rlcraftceaddons.ceqol.compat.client.bootstrap;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Client targets only. Keep both original implementations intact behind the opt-in guards. */
public final class PackRenderTransformer implements IClassTransformer, Opcodes {
    private static final String HOOK="dev/rlcraftceaddons/ceqol/client/tools/PackRender";
    @Override public byte[] transform(String name,String target,byte[] bytes) {
        if (bytes==null) return null;
        boolean particles="net.minecraft.client.particle.ParticleManager".equals(target);
        if (!particles && !"net.minecraft.client.renderer.entity.RenderManager".equals(target)) return bytes;
        // RenderLib bypasses RenderManager.shouldRender and calls renderEntityStatic directly.
        String method=particles?"addEffect":"renderEntityStatic";
        String srg=particles?"func_78873_a":"func_188388_a";
        String type=particles?"Lnet/minecraft/client/particle/Particle;":"Lnet/minecraft/entity/Entity;";
        String desc="("+type+(particles?")V":"FZ)V");
        try {
            ClassReader reader=new ClassReader(bytes);
            ClassNode node=new ClassNode();
            reader.accept(node,0);
            for (MethodNode m:node.methods) {
                if ((!method.equals(m.name) && !srg.equals(m.name)) || !desc.equals(m.desc)
                        || (m.access&(ACC_STATIC|ACC_ABSTRACT|ACC_NATIVE))!=0) continue;
                for (AbstractInsnNode ins:m.instructions.toArray())
                    if (ins instanceof MethodInsnNode && HOOK.equals(((MethodInsnNode)ins).owner)) return bytes;
                InsnList head=new InsnList();
                head.add(new VarInsnNode(ALOAD,1));
                head.add(new MethodInsnNode(INVOKESTATIC,HOOK,particles?"skipParticle":"skipAnimal","("+type+")Z",false));
                LabelNode original=new LabelNode();
                head.add(new JumpInsnNode(IFEQ,original));
                head.add(new InsnNode(RETURN));
                head.add(original);
                head.add(new FrameNode(F_SAME,0,null,0,null));
                m.instructions.insert(head);
                ClassWriter writer=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);
                node.accept(writer);
                return writer.toByteArray();
            }
            LogManager.getLogger("CE QoL").warn("Skipping incompatible client method {}.{}",target,method);
        } catch (RuntimeException ex) {
            LogManager.getLogger("CE QoL").warn("Skipping render optimization for "+target,ex);
        }
        return bytes;
    }
}
