package dev.rlcraftceaddons.ceqol.compat.glow.bootstrap;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Replace only the glow query in the client outline pass. Keep spectator and camera checks intact. */
public final class MobGlowTransformer implements IClassTransformer {
    private static final String ENTITY = "net/minecraft/entity/Entity";
    private static final String HOOK = "dev/rlcraftceaddons/ceqol/client/tools/MobGlow";
    private static final String DESC = "(L"+ENTITY+";L"+ENTITY+";Lnet/minecraft/client/renderer/culling/ICamera;)Z";

    @Override public byte[] transform(String name, String transformedName, byte[] bytes) {
        boolean renderLib = "meldexun.renderlib.renderer.entity.EntityRenderer".equals(transformedName);
        if (bytes == null || (!renderLib && !"net.minecraft.client.renderer.RenderGlobal".equals(transformedName))) return bytes;
        try {
            ClassReader reader = new ClassReader(bytes);
            ClassNode node = new ClassNode();
            reader.accept(node, 0);
            for (MethodNode method : node.methods) {
                if (renderLib) {
                    if (!"shouldRenderOutlines".equals(method.name) || !"(Lnet/minecraft/entity/Entity;)Z".equals(method.desc)) continue;
                } else if (!DESC.equals(method.desc) || !("isOutlineActive".equals(method.name)
                        || "func_184383_a".equals(method.name))) continue;
                MethodInsnNode query = null;
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode)insn;
                    if (HOOK.equals(call.owner)) return bytes;
                    if (call.getOpcode() == Opcodes.INVOKEVIRTUAL && ENTITY.equals(call.owner)
                            && "()Z".equals(call.desc) && ("isGlowing".equals(call.name) || "func_184202_aL".equals(call.name))) {
                        if (query != null) return bytes;
                        query = call;
                    }
                }
                if (query == null) break;
                method.instructions.set(query, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOK, "visible",
                        "(L"+ENTITY+";)Z", false));
                ClassWriter writer = new ClassWriter(reader, 0);
                node.accept(writer);
                return writer.toByteArray();
            }
            LogManager.getLogger("CE QoL").warn("No compatible mob outline pass found in {}", transformedName);
        } catch (RuntimeException ex) {
            LogManager.getLogger("CE QoL").warn("Could not connect mob outlines",ex);
        }
        return bytes;
    }
}
