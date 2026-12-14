package dev.rlcraftceaddons.ceqol.compat.freecam.bootstrap;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Points Meldexun EntityCulling's CPU ray tracer at the camera actually rendering the scene. */
public final class FreeCamCullingTransformer implements IClassTransformer {
    private static final Logger LOG = LogManager.getLogger("CEQoL");
    private static final String TARGET = "meldexun.entityculling.util.CullingThread";
    private static final String MINECRAFT = "net/minecraft/client/Minecraft";
    private static final String ENTITY = "Lnet/minecraft/entity/Entity;";
    private static final String HOOK = "dev/rlcraftceaddons/ceqol/compat/freecam/FreeCamCullingCamera";

    @Override public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !TARGET.equals(transformedName)) return bytes;
        try {
            ClassReader reader = new ClassReader(bytes);
            ClassNode node = new ClassNode();
            reader.accept(node, 0);
            for (MethodNode method : node.methods) {
                if (!"run".equals(method.name) || !"()V".equals(method.desc)) continue;
                MethodInsnNode viewLookup = null;
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (!(instruction instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    if (HOOK.equals(call.owner) && "cameraForCulling".equals(call.name)) return bytes;
                    if (!isViewLookup(call)) continue;
                    if (viewLookup != null) return bytes;
                    viewLookup = call;
                }
                if (viewLookup == null) return bytes;
                method.instructions.set(viewLookup, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK,
                        "cameraForCulling", "(L" + MINECRAFT + ";)" + ENTITY, false));
                ClassWriter writer = new ClassWriter(reader, 0);
                node.accept(writer);
                LOG.info("Connected DebrisClient FreeCam to the EntityCulling ray tracer");
                return writer.toByteArray();
            }
        } catch (RuntimeException failure) {
            LOG.warn("Could not connect DebrisClient FreeCam to this EntityCulling version", failure);
        }
        return bytes;
    }

    private static boolean isViewLookup(MethodInsnNode call) {
        return call.getOpcode() == Opcodes.INVOKEVIRTUAL && MINECRAFT.equals(call.owner)
                && ("func_175606_aa".equals(call.name) || "getRenderViewEntity".equals(call.name))
                && ("()" + ENTITY).equals(call.desc);
    }
}
