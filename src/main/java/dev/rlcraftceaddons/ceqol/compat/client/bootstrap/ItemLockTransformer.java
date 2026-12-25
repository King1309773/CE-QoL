package dev.rlcraftceaddons.ceqol.compat.client.bootstrap;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.apache.logging.log4j.LogManager;

/** Stop local predictions before the container or TrashSlot changes the player's stack. */
public final class ItemLockTransformer implements IClassTransformer, Opcodes {
    static final String HOOK="dev/rlcraftceaddons/ceqol/client/tools/ItemLocks";
    private static final String STACK="Lnet/minecraft/item/ItemStack;";
    private static final String CLICK="IILnet/minecraft/inventory/ClickType;Lnet/minecraft/entity/player/EntityPlayer;";
    private static final String NET="net/minecraftforge/fml/common/network/simpleimpl/";

    @Override public byte[] transform(String name,String target,byte[] bytes) {
        if(target==null || bytes==null) return bytes;
        switch(target) {
            case "net.minecraft.client.gui.inventory.GuiContainer":
            case "net.minecraft.client.gui.GuiTextField":
            case "net.minecraft.client.multiplayer.PlayerControllerMP":
            case "net.minecraft.client.entity.EntityPlayerSP":
            case "com.tmtravlr.qualitytools.reforging.GuiReforgingStation":
            case "net.blay09.mods.trashslot.client.deletion.DefaultDeletionProvider":
            case "net.blay09.mods.trashslot.client.deletion.CreativeDeletionProvider":
            case "com.raoulvdberge.refinedstorage.gui.grid.GuiGrid": break;
            default:return bytes;
        }
        try {
            ClassReader reader=new ClassReader(bytes);
            ClassNode node=new ClassNode();
            reader.accept(node,0);
            boolean changed=false;
            for(MethodNode m:node.methods) if(patch(target,m)) changed=true;
            if(!changed) return bytes;
            ClassWriter writer=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        } catch(RuntimeException failure) {
            LogManager.getLogger("CE QoL").warn("Item protection unavailable for {}",target,failure);
            return bytes;
        }
    }

    private static boolean wearGuard(MethodNode m) {
        boolean attack=false, mine=false;
        switch(m.name) {
            case "func_78764_a": case "attackEntity": attack=true; break;
            case "func_180511_b": case "clickBlock": case "func_180512_c": case "onPlayerDamageBlock": mine=true; break;
            case "func_187099_a": case "processRightClickBlock": case "func_187101_a": case "processRightClick":
            case "func_187097_a": case "func_187102_a": case "interactWithEntity": break;
            default:return false;
        }
        String hand="Lnet/minecraft/util/EnumHand;", result="Lnet/minecraft/util/EnumActionResult;";
        if(!m.desc.endsWith(attack?")V":mine?")Z":hand+")"+result)) return false;
        InsnList guard=new InsnList();
        if(mine || attack) guard.add(new MethodInsnNode(INVOKESTATIC,HOOK,"mainHand","()"+hand,false));
        else guard.add(new VarInsnNode(ALOAD,Type.getArgumentTypes(m.desc).length));
        guard.add(new MethodInsnNode(INVOKESTATIC,HOOK,"prevent","("+hand+")Z",false));
        LabelNode proceed=new LabelNode();
        guard.add(new JumpInsnNode(IFEQ,proceed));
        if(mine) guard.add(new InsnNode(ICONST_0));
        else if(!attack) guard.add(new MethodInsnNode(INVOKESTATIC,HOOK,"refused","()"+result,false));
        guard.add(new InsnNode(attack?RETURN:mine?IRETURN:ARETURN));
        guard.add(proceed);
        guard.add(new FrameNode(F_SAME,0,null,0,null));
        m.instructions.insert(guard);
        return true;
    }

    private static boolean patch(String target,MethodNode m) {
        if((m.access&ACC_STATIC)!=0 || m.instructions.size()==0) return false;
        for(AbstractInsnNode n:m.instructions.toArray())
            if(n instanceof MethodInsnNode && HOOK.equals(((MethodInsnNode)n).owner)) return false;
        if(target.endsWith(".PlayerControllerMP") && wearGuard(m)) return true;
        if(target.endsWith(".GuiTextField") && m.desc.equals("(Z)V")
                && (m.name.equals("setFocused") || m.name.equals("func_146195_b"))) {
            for(AbstractInsnNode n:m.instructions.toArray()) if(n.getOpcode()==RETURN) {
                InsnList observe=new InsnList();
                observe.add(new VarInsnNode(ALOAD,0));
                observe.add(new MethodInsnNode(INVOKESTATIC,HOOK,"observe",
                        "(Lnet/minecraft/client/gui/GuiTextField;)V",false));
                m.instructions.insertBefore(n,observe);
            }
            return true;
        }
        // Only the user key path. Never interfere with death, disconnect or forced server close.
        if(target.endsWith(".GuiContainer") && m.desc.equals("(CI)V")
                && (m.name.equals("keyTyped") || m.name.equals("func_73869_a"))) {
            for(AbstractInsnNode n:m.instructions.toArray()) if(n instanceof MethodInsnNode) {
                MethodInsnNode call=(MethodInsnNode)n;
                if(call.owner.equals("net/minecraft/client/entity/EntityPlayerSP") && call.desc.equals("()V")
                        && (call.name.equals("closeScreen") || call.name.equals("func_71053_j"))) {
                    m.instructions.set(n,new MethodInsnNode(INVOKESTATIC,HOOK,"closeFromKey",
                            "(Lnet/minecraft/client/entity/EntityPlayerSP;)V",false));
                    return true;
                }
            }
            return false;
        }
        if(target.endsWith(".GuiGrid")) {
            boolean changed=false;
            for(AbstractInsnNode n:m.instructions.toArray()) if(n instanceof MethodInsnNode) {
                MethodInsnNode call=(MethodInsnNode)n;
                if(call.owner.equals(NET+"SimpleNetworkWrapper") && call.name.equals("sendToServer")
                        && call.desc.equals("(L"+NET+"IMessage;)V")) {
                    m.instructions.set(n,new MethodInsnNode(INVOKESTATIC,HOOK,"sendGrid",
                            "(L"+NET+"SimpleNetworkWrapper;L"+NET+"IMessage;)V",false));
                    changed=true;
                }
            }
            return changed;
        }
        InsnList guard=new InsnList();
        String method,descriptor;
        boolean drop=false, click=false;
        if(target.endsWith(".PlayerControllerMP") && (m.name.equals("func_187098_a") || m.name.equals("windowClick"))
                && m.desc.equals("(I"+CLICK+")"+STACK)) {
            click=true;
            guard.add(new VarInsnNode(ILOAD,2));
            guard.add(new VarInsnNode(ILOAD,3));
            guard.add(new VarInsnNode(ALOAD,4));
            guard.add(new VarInsnNode(ALOAD,5));
            method="click"; descriptor="("+CLICK+")Z";
        } else if(target.endsWith(".EntityPlayerSP") && (m.name.equals("func_71040_bB") || m.name.equals("dropItem"))
                && m.desc.equals("(Z)Lnet/minecraft/entity/item/EntityItem;")) {
            drop=true;
            guard.add(new VarInsnNode(ILOAD,1));
            method="drop"; descriptor="(Z)Z";
        } else if(target.endsWith(".GuiReforgingStation") && (m.name.equals("func_146284_a") || m.name.equals("actionPerformed"))
                && m.desc.equals("(Lnet/minecraft/client/gui/GuiButton;)V")) {
            method="station"; descriptor="()Z";
        } else if(m.name.equals("deleteMouseItem") && m.desc.equals("(Lnet/minecraft/entity/player/EntityPlayer;"+STACK+"Lnet/blay09/mods/trashslot/client/SlotTrash;Z)V")) {
            guard.add(new VarInsnNode(ALOAD,2));
            method="trash"; descriptor="("+STACK+")Z";
        } else if(m.name.equals("deleteContainerItem") && m.desc.equals("(Lnet/minecraft/inventory/Container;IZ)V")) {
            guard.add(new VarInsnNode(ALOAD,1));
            guard.add(new VarInsnNode(ILOAD,2));
            guard.add(new VarInsnNode(ILOAD,3));
            method="trashSlot"; descriptor="(Lnet/minecraft/inventory/Container;IZ)Z";
        } else return false;
        guard.add(new MethodInsnNode(INVOKESTATIC,HOOK,method,descriptor,false));
        LabelNode proceed=new LabelNode();
        guard.add(new JumpInsnNode(IFEQ,proceed));
        if(drop) guard.add(new InsnNode(ACONST_NULL));
        if(click) guard.add(new MethodInsnNode(INVOKESTATIC,HOOK,"empty","()"+STACK,false));
        guard.add(new InsnNode(click||drop?ARETURN:RETURN));
        guard.add(proceed);
        guard.add(new FrameNode(F_SAME,0,null,0,null));
        m.instructions.insert(guard);
        return true;
    }
}