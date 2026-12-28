package dev.rlcraftceaddons.ceqol.compat.champions.bootstrap;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Observe actual health and damage writes from the embedded McJtyTools rule engine.
 * Never rerun spawn conditions or other actions (gear, loot, potion effects, etc.). */
public final class InControlTransformer implements IClassTransformer, Opcodes {
    private static final String HOOK = "dev/rlcraftceaddons/ceqol/compat/champions/InControlStats";
    private static final String ACTION = "(FFLmcjty/tools/rules/RuleBase$EventGetter;)V";

    @Override public byte[] transform(String name, String target, byte[] bytes) {
        if (bytes == null || !"mcjty.tools.rules.RuleBase".equals(target)) return bytes;
        try {
            ClassReader reader = new ClassReader(bytes);
            ClassNode node = new ClassNode();
            reader.accept(node, 0);
            int patched = 0;
            for (MethodNode method : node.methods) {
                if ((method.access & ACC_STATIC) == 0 || !ACTION.equals(method.desc)) continue;
                boolean health = method.name.startsWith("lambda$addHealthAction$");
                if (!health && !method.name.startsWith("lambda$addDamageAction$")) continue;
                int entity = -1;
                MethodInsnNode setter = null;
                for (AbstractInsnNode i : method.instructions.toArray()) {
                    if (!(i instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode)i;
                    if (HOOK.equals(call.owner)) return bytes;
                    if ("getEntityLiving".equals(call.name) && "()Lnet/minecraft/entity/EntityLivingBase;".equals(call.desc)
                            && i.getNext().getOpcode() == ASTORE) entity = ((VarInsnNode)i.getNext()).var;
                    if ("net/minecraft/entity/ai/attributes/IAttributeInstance".equals(call.owner)
                            && ("func_111128_a".equals(call.name) || "setBaseValue".equals(call.name))
                            && "(D)V".equals(call.desc)) {
                        if (setter != null) throw new IllegalStateException("Multiple attribute writes");
                        setter = call;
                    }
                }
                if (entity < 0 || setter == null) throw new IllegalStateException("Unknown spawn rule");
                InsnList code = new InsnList();
                code.add(new VarInsnNode(ALOAD, entity));
                code.add(new VarInsnNode(ALOAD, 2));
                code.add(new InsnNode(health ? ICONST_1 : ICONST_0));
                code.add(new VarInsnNode(FLOAD, 0));
                code.add(new VarInsnNode(FLOAD, 1));
                code.add(new MethodInsnNode(INVOKESTATIC, HOOK, "record",
                        "(Lnet/minecraft/entity/EntityLivingBase;Ljava/lang/Object;ZFF)V", false));
                method.instructions.insert(setter, code);
                patched |= health ? 1 : 2;
            }
            if (patched != 3) throw new IllegalStateException("Missing spawn actions");
            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        } catch (RuntimeException failure) {
            LogManager.getLogger("CE QoL").warn("Skipping incompatible In Control attribute actions", failure);
            return bytes;
        }
    }
}
