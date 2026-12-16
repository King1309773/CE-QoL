package dev.rlcraftceaddons.ceqol.compat.client.bootstrap;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Only change the selected GUI or renderer calls. Never patch potion state or Biome itself. */
public final class ClientExtrasTransformer implements IClassTransformer, Opcodes {
    private static final String ROOT = "dev/rlcraftceaddons/ceqol/client/tools/";
    private static final String REFILL = "dev/rlcraftceaddons/ceqol/compat/rs/BaubleRefill";
    private static final String VISUAL = ROOT + "VisualOptions";
    private static final String SEARCH = ROOT + "SearchSupport";
    private static final String BIOME = "net/minecraft/world/biome/Biome";
    private static final String MODE = "Lmezz/jei/config/Config$SearchMode;";

    @Override public byte[] transform(String name, String target, byte[] bytes) {
        if (bytes == null || target == null) return bytes;
        switch (target) {
            case "net.minecraftforge.fml.client.config.GuiUtils":
            case "net.blay09.mods.craftingtweaks.client.ClientProvider":
            case "net.minecraft.client.entity.EntityPlayerSP":
            case "net.minecraft.client.renderer.EntityRenderer":
            case "net.minecraft.client.renderer.entity.RenderLivingBase":
            case "xaero.hud.minimap.info.BuiltInInfoDisplays$16":
            case "xaero.map.gui.GuiMap":
            case "fi.dy.masa.malilib.gui.widgets.WidgetListBase":
            case "fi.dy.masa.malilib.gui.widgets.WidgetListConfigOptions":
            case "mezz.jei.search.PrefixInfo": break;
            default: return bytes;
        }
        try {
            ClassReader reader = new ClassReader(bytes);
            ClassNode node = new ClassNode();
            reader.accept(node, 0);
            boolean changed = false;
            for (MethodNode method : node.methods) {
                if (method.instructions.size() == 0) continue;
                boolean seen = false;
                for (AbstractInsnNode n : method.instructions.toArray()) {
                    if (n instanceof MethodInsnNode) {
                        String owner=((MethodInsnNode)n).owner;
                        if (owner.startsWith(ROOT) || owner.equals(REFILL)) { seen=true; break; }
                    }
                }
                if (!seen && patch(target, node, method)) {
                    changed = true;
                    LogManager.getLogger("CE QoL").debug("Client feature hook {}.{}", target, method.name);
                }
            }
            if (!changed) return bytes;
            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        } catch (RuntimeException ex) {
            LogManager.getLogger("CE QoL").warn("Skipping optional display/search hooks in {}", target, ex);
            return bytes;
        }
    }

    private static MethodInsnNode hook(String owner, String name, String desc) {
        return new MethodInsnNode(INVOKESTATIC, owner, name, desc, false);
    }

    private static boolean patch(String target, ClassNode node, MethodNode method) {
        String name = method.name, desc = method.desc;
        InsnList code = method.instructions;
        boolean nausea = name.equals("onLivingUpdate") || name.equals("func_70636_d")
                || name.equals("setupCameraTransform") || name.equals("func_78479_a");
        boolean blind = name.equals("updateFogColor") || name.equals("func_78466_h")
                || name.equals("setupFog") || name.equals("func_78468_a");
        boolean changed = false;
        for (AbstractInsnNode n : code.toArray()) {
            if (target.equals("net.minecraftforge.fml.client.config.GuiUtils") && name.equals("drawHoveringText")
                    && desc.equals("(Lnet/minecraft/item/ItemStack;Ljava/util/List;IIIIILnet/minecraft/client/gui/FontRenderer;)V")
                    && n.getOpcode()==NEW && ((TypeInsnNode)n).desc.equals("net/minecraftforge/client/event/RenderTooltipEvent$Color")) {
                // Read the actual tooltip Y local passed to Color after Forge has wrapped and clamped the lines.
                AbstractInsnNode arg=n.getNext();
                int[] args={DUP,ALOAD,ALOAD,ILOAD,ILOAD};
                for (int op:args) {
                    if (arg==null || arg.getOpcode()!=op) return false;
                    arg=arg.getNext();
                }
                int y=((VarInsnNode)arg.getPrevious()).var;
                InsnList adjust=new InsnList();
                adjust.add(new VarInsnNode(ALOAD,0));
                adjust.add(new VarInsnNode(ALOAD,1));
                adjust.add(new VarInsnNode(ILOAD,2));
                adjust.add(new VarInsnNode(ILOAD,3));
                adjust.add(new VarInsnNode(ILOAD,5));
                adjust.add(new VarInsnNode(ILOAD,y));
                adjust.add(hook(ROOT+"LongTooltips","place","(Lnet/minecraft/item/ItemStack;Ljava/util/List;IIII)I"));
                adjust.add(new VarInsnNode(ISTORE,y));
                code.insertBefore(n,adjust);
                return true;
            }
            if (target.equals("mezz.jei.search.PrefixInfo") && n.getOpcode() == ARETURN
                    && node.fields.stream().anyMatch(f -> f.name.equals("prefix") && f.desc.equals("C"))) {
                boolean mode = name.equals("getMode") && desc.equals("()"+MODE);
                boolean strings = name.equals("getStrings") && desc.equals("(Lmezz/jei/gui/ingredients/IIngredientListElement;)Ljava/util/Collection;");
                if (!mode && !strings) continue;
                code.insertBefore(n, new VarInsnNode(ALOAD,0));
                code.insertBefore(n, new FieldInsnNode(GETFIELD,node.name,"prefix","C"));
                if (mode) {
                    code.insertBefore(n,hook(SEARCH,"mode","(Ljava/lang/Object;C)Ljava/lang/Object;"));
                    code.insertBefore(n,new TypeInsnNode(CHECKCAST,"mezz/jei/config/Config$SearchMode"));
                } else code.insertBefore(n,hook(SEARCH,"names","(Ljava/util/Collection;C)Ljava/util/Collection;"));
                changed = true;
            }
            if (target.endsWith(".WidgetListConfigOptions") && name.equals("getEntryStringsForFilter")
                    && desc.equals("(Lfi/dy/masa/malilib/gui/GuiConfigsBase$ConfigOptionWrapper;)Ljava/util/List;")
                    && n.getOpcode() == ARETURN) {
                code.insertBefore(n, new VarInsnNode(ALOAD,1));
                code.insertBefore(n,hook(SEARCH,"comments","(Ljava/util/List;Ljava/lang/Object;)Ljava/util/List;"));
                changed = true;
            }
            if (!(n instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode)n;
            if (target.equals("net.blay09.mods.craftingtweaks.client.ClientProvider") && name.equals("refillLastCrafted")
                    && call.owner.equals("net/minecraft/item/ItemStack") && call.getOpcode()==INVOKESTATIC
                    && (call.name.equals("areItemStackTagsEqual") || call.name.equals("func_77970_a"))
                    && call.desc.equals("(Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;)Z")) {
                code.insertBefore(n,new InsnNode(DUP2));
                code.insert(n,hook(REFILL,"refill",
                        "(Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;Z)Z"));
                changed=true;
            }
            if (target.endsWith(".WidgetListBase") && name.equals("matchesFilter")
                    && desc.equals("(Ljava/lang/String;Ljava/lang/String;)Z") && call.owner.equals("java/lang/String")
                    && call.name.equals("indexOf") && call.desc.equals("(Ljava/lang/String;)I")) {
                // Preserve indexOf for other transformers and keep MaLiLib's per-token OR behavior.
                code.insertBefore(n,new InsnNode(DUP2));
                code.insert(n,hook(SEARCH,"matchIndex","(Ljava/lang/String;Ljava/lang/String;I)I"));
                changed = true;
            }
            if (target.startsWith("xaero.") && call.owner.equals(BIOME)
                    && (call.name.equals("getBiomeName") || call.name.equals("func_185359_l"))
                    && call.desc.equals("()Ljava/lang/String;") && call.getOpcode()==INVOKEVIRTUAL) {
                code.insertBefore(n,new InsnNode(DUP));
                code.insert(n,hook(VISUAL,target.endsWith(".GuiMap")?"worldName":"miniName",
                        "(L"+BIOME+";Ljava/lang/String;)Ljava/lang/String;"));
                changed = true;
            }
            if (target.endsWith(".RenderLivingBase") && (name.equals("isVisible") || name.equals("func_193115_c"))
                    && desc.equals("(Lnet/minecraft/entity/EntityLivingBase;)Z")
                    && (call.name.equals("isInvisible") || call.name.equals("func_82150_aj")) && call.desc.equals("()Z")) {
                code.insertBefore(n,new InsnNode(DUP));
                code.insert(n,hook(VISUAL,"invisible","(Lnet/minecraft/entity/EntityLivingBase;Z)Z"));
                changed = true;
            }
            if ((!nausea && !blind) || !call.desc.equals("(Lnet/minecraft/potion/Potion;)Z")
                    || !(n.getPrevious() instanceof FieldInsnNode)) continue;
            FieldInsnNode field = (FieldInsnNode)n.getPrevious();
            if (!field.owner.equals("net/minecraft/init/MobEffects")) continue;
            if (nausea && (field.name.equals("NAUSEA") || field.name.equals("field_76431_k"))) {
                code.insert(n,hook(VISUAL,"nausea","(Z)Z"));
                changed = true;
            }
            if (blind && (field.name.equals("BLINDNESS") || field.name.equals("field_76440_q"))) {
                code.insert(n,hook(VISUAL,"blindness","(Z)Z"));
                changed = true;
            }
        }
        return changed;
    }
}
