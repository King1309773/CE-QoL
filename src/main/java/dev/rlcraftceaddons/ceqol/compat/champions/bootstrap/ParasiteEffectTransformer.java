package dev.rlcraftceaddons.ceqol.compat.champions.bootstrap;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Repair persisted modifiers after vanilla has read both Attributes and ActiveEffects. */
public final class ParasiteEffectTransformer implements IClassTransformer, Opcodes {
    private static final String TARGET = "net.minecraft.entity.EntityLivingBase";
    private static final String HOOK = "dev/rlcraftceaddons/ceqol/compat/champions/ParasiteEffects";
    private static final String TAG = "Lnet/minecraft/nbt/NBTTagCompound;";

    @Override public byte[] transform(String name, String target, byte[] bytes) {
        if (bytes == null || !TARGET.equals(target)) return bytes;
        try {
            ClassReader reader = new ClassReader(bytes);
            ClassNode type = new ClassNode();
            reader.accept(type, 0);
            for (MethodNode method : type.methods) {
                if (!("readEntityFromNBT".equals(method.name) || "func_70037_a".equals(method.name))
                        || !method.desc.equals("(" + TAG + ")V") || (method.access & ACC_STATIC) != 0) continue;
                for (AbstractInsnNode i : method.instructions.toArray()) {
                    if (i instanceof MethodInsnNode && HOOK.equals(((MethodInsnNode)i).owner)) return bytes;
                }
                for (AbstractInsnNode i : method.instructions.toArray()) {
                    if (i.getOpcode() != RETURN) continue;
                    InsnList code = new InsnList();
                    code.add(new VarInsnNode(ALOAD, 0));
                    code.add(new VarInsnNode(ALOAD, 1));
                    code.add(new MethodInsnNode(INVOKESTATIC, HOOK, "afterLoad",
                            "(Lnet/minecraft/entity/EntityLivingBase;" + TAG + ")V", false));
                    method.instructions.insertBefore(i, code);
                }
                ClassWriter out = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
                type.accept(out);
                return out.toByteArray();
            }
            LogManager.getLogger("CE QoL").warn("SRP effect repair unavailable: missing living entity NBT reader");
        } catch (RuntimeException incompatible) {
            LogManager.getLogger("CE QoL").warn("Skipped SRP effect repair hook", incompatible);
        }
        return bytes;
    }
}
