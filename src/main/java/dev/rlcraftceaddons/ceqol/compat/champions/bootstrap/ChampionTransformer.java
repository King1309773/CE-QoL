package dev.rlcraftceaddons.ceqol.compat.champions.bootstrap;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Run after the base stats have been replaced and before Lycanites sets current health. */
public final class ChampionTransformer implements IClassTransformer, Opcodes {
    private static final String TARGET = "com.lycanitesmobs.core.entity.BaseCreatureEntity";
    private static final String HOOK = "dev/rlcraftceaddons/ceqol/compat/champions/ChampionStats";

    @Override public byte[] transform(String name, String target, byte[] bytes) {
        if (bytes == null || !TARGET.equals(target)) return bytes;
        try {
            ClassNode type = new ClassNode();
            new ClassReader(bytes).accept(type, 0);
            Set<String> resets = new HashSet<>(Arrays.asList("getHealth", "getDamage", "getArmor", "getKnockbackResistance"));
            MethodNode refresh = null;
            for (MethodNode method : type.methods) {
                if (!"()V".equals(method.desc)) continue;
                if ("refreshAttributes".equals(method.name)) refresh = method;
                if (!"applyDynamicAttributes".equals(method.name)) continue;
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode) insn;
                    if (!"com/lycanitesmobs/core/entity/CreatureStats".equals(call.owner)
                            || !"()D".equals(call.desc) || !(call.getNext() instanceof MethodInsnNode)) continue;
                    MethodInsnNode setter = (MethodInsnNode) call.getNext();
                    if ("(D)V".equals(setter.desc) && ("func_111128_a".equals(setter.name)
                            || "setBaseValue".equals(setter.name))) resets.remove(call.name);
                }
            }
            if (!resets.isEmpty() || refresh == null) throw new IllegalStateException("Unknown stat reset");
            MethodInsnNode point = null;
            for (AbstractInsnNode insn : refresh.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) insn;
                if (HOOK.equals(call.owner)) return bytes;
                if (type.name.equals(call.owner) && "applyDynamicAttributes".equals(call.name) && "()V".equals(call.desc)) {
                    if (point != null) throw new IllegalStateException("Multiple stat resets");
                    point = call;
                }
            }
            if (point == null) throw new IllegalStateException("No stat refresh");
            InsnList extra = new InsnList();
            extra.add(new VarInsnNode(ALOAD, 0));
            extra.add(new MethodInsnNode(INVOKESTATIC, HOOK, "restore", "(Lnet/minecraft/entity/EntityLiving;)V", false));
            // In Control adjusts the grown bases, including for mobs with no champion rank.
            extra.add(new VarInsnNode(ALOAD, 0));
            extra.add(new MethodInsnNode(INVOKESTATIC, "dev/rlcraftceaddons/ceqol/compat/champions/InControlStats",
                    "restore", "(Lnet/minecraft/entity/EntityLiving;)V", false));
            refresh.instructions.insert(point, extra);
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            type.accept(writer);
            return writer.toByteArray();
        } catch (RuntimeException failure) {
            LogManager.getLogger("CE QoL").warn("Skipping incompatible Lycanites attribute refresh", failure);
            return bytes;
        }
    }
}
