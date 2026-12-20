package dev.rlcraftceaddons.ceqol.compat.memory.bootstrap;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Only the two Unseen 0.6 world/template access sites. Keep original stack types and frames. */
public final class NetherStructureTransformer implements IClassTransformer, Opcodes {
    private static final String BASE = "com.unseen.nb.common.world.base.";
    private static final String HOOK = "dev/rlcraftceaddons/ceqol/compat/memory/NetherStructures";
    private static final String SERVER = "Lnet/minecraft/world/WorldServer;";
    private static final String WORLD = "Lnet/minecraft/world/World;";
    private static final String TEMPLATE = "Lnet/minecraft/world/gen/structure/template/Template;";

    @Override public byte[] transform(String name, String target, byte[] bytes) {
        boolean holder = (BASE+"IStructure").equals(target);
        if (bytes == null || (!holder && !(BASE+"WorldGenNB").equals(target))) return bytes;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        for (MethodNode method : node.methods) {
            if (holder) {
                if (!"<clinit>".equals(method.name)) continue;
                FieldInsnNode store = field(method, PUTSTATIC, "worldServer", SERVER);
                if (store == null) return bytes;
                method.instructions.insertBefore(store, call("retain", "("+SERVER+")"+SERVER));
            } else {
                if (!"getTemplate".equals(method.name) || !method.desc.equals("("+WORLD+")"+TEMPLATE)) continue;
                FieldInsnNode cache = field(method, GETFIELD, "template", TEMPLATE);
                FieldInsnNode world = field(method, GETSTATIC, "worldServer", SERVER);
                if (world == null || cache == null || cache.getNext().getOpcode()!=IFNULL) return bytes;
                method.instructions.insert(cache, call("cached", "("+TEMPLATE+")"+TEMPLATE));
                method.instructions.insert(world, call("resolve", "("+SERVER+WORLD+")"+SERVER));
                method.instructions.insert(world, new VarInsnNode(ALOAD, 1));
            }
            ClassWriter out = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(out);
            return out.toByteArray();
        }
        return bytes;
    }

    private static FieldInsnNode field(MethodNode method, int op, String key, String descriptor) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode()!=op) continue;
            FieldInsnNode f=(FieldInsnNode)insn;
            if (key.equals(f.name) && descriptor.equals(f.desc)) return f;
        }
        return null;
    }

    private static MethodInsnNode call(String name, String desc) {
        return new MethodInsnNode(INVOKESTATIC, HOOK, name, desc, false);
    }
}
