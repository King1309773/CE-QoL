package dev.rlcraftceaddons.ceqol.compat.ime.bootstrap;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Observes text boxes that the current screen actually draws, including nested Xaero widgets. */
public final class ImeTextFieldTransformer implements IClassTransformer {
    private static final String FIELD_CLASS = "net.minecraft.client.gui.GuiTextField";

    @Override public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !FIELD_CLASS.equals(transformedName)) return bytes;
        try {
            ClassReader reader = new ClassReader(bytes);
            ClassNode node = new ClassNode();
            reader.accept(node, 0);
            for (MethodNode method : node.methods) {
                if (!"()V".equals(method.desc) || (!"func_146194_f".equals(method.name)
                        && !"drawTextBox".equals(method.name))) continue;
                InsnList observer = new InsnList();
                observer.add(new VarInsnNode(Opcodes.ALOAD, 0));
                observer.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "dev/rlcraftceaddons/ceqol/compat/ime/FullscreenIme", "observeTextField",
                        "(Lnet/minecraft/client/gui/GuiTextField;)V", false));
                method.instructions.insert(observer);
                ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
                node.accept(writer);
                return writer.toByteArray();
            }
        } catch (RuntimeException failure) {
            LogManager.getLogger("CEQoL").warn("Could not observe text field drawing for fullscreen IME", failure);
        }
        return bytes;
    }
}
