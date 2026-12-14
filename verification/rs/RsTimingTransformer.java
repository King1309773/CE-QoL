package smoke;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Test-only clocks around the actual server packet handler. No product bytecode is changed on disk. */
public final class RsTimingTransformer implements IClassTransformer {
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (!"com.raoulvdberge.refinedstorage.network.MessageGridTransfer".equals(transformedName)) return bytes;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        int matched = 0;
        for (MethodNode method : node.methods) {
            if (!"handle".equals(method.name) || !method.desc.startsWith("(Lcom/raoulvdberge/refinedstorage/network/MessageGridTransfer;")) continue;
            matched++;
            method.instructions.insert(new MethodInsnNode(Opcodes.INVOKESTATIC,"smoke/RsE2eSmoke","handlerStart","()V",false));
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn.getOpcode() == Opcodes.RETURN)
                    method.instructions.insertBefore(insn,new MethodInsnNode(Opcodes.INVOKESTATIC,"smoke/RsE2eSmoke","handlerEnd","()V",false));
            }
        }
        if (matched != 1) throw new IllegalStateException("RS benchmark handler shape changed: " + matched);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        System.out.println("RS_E2E_TIMING_HOOK_READY");
        return writer.toByteArray();
    }
}
