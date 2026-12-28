package dev.rlcraftceaddons.ceqol.compat.client.bootstrap;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Targets the five observed packet routes. No change to general task dispatch. */
public final class SessionTransformer implements IClassTransformer, Opcodes {
    private static final String GUARD="dev/rlcraftceaddons/ceqol/compat/client/SessionPackets";
    private static final String CONTEXT="Lnet/minecraftforge/fml/common/network/simpleimpl/MessageContext;";
    private static final String PLAYER="Lnet/minecraft/entity/player/EntityPlayer;";
    private static final String TABLE="net/minecraft/inventory/ContainerEnchantment";
    private static final String LEDGER="dev/rlcraftceaddons/ceqol/compat/client/OfferLedger";

    @Override public byte[] transform(String name,String target,byte[] bytes) {
        if(bytes==null || target==null) return bytes;
        switch(target) {
            case "net.minecraft.client.network.NetHandlerPlayClient":
            case "ichttt.mods.firstaid.common.network.MessageApplyAbsorption$Handler":
            case "net.ilexiconn.llibrary.server.network.AnimationMessage":
            case "com.github.alexthe666.iceandfire.message.MessageSirenSong":
            case "net.minecraft.inventory.ContainerEnchantment": break;
            default: return bytes;
        }
        try {
            ClassReader reader=new ClassReader(bytes);
            ClassNode node=new ClassNode();
            reader.accept(node,0);
            boolean changed=false;
            for(MethodNode m:node.methods) if(patch(node.name,m)) changed=true;
            if(!changed) return bytes;
            ClassWriter writer=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        } catch(RuntimeException incompatible) {
            org.apache.logging.log4j.LogManager.getLogger("CE QoL").warn("Skipped client hooks for {}",target,incompatible);
            return bytes;
        }
    }

    private static boolean patch(String owner,MethodNode m) {
        if((m.access&(ACC_STATIC|ACC_BRIDGE|ACC_ABSTRACT))!=0) return false;
        for(AbstractInsnNode x:m.instructions.toArray()) if(x instanceof MethodInsnNode) {
            String helper=((MethodInsnNode)x).owner;
            if(GUARD.equals(helper) || LEDGER.equals(helper)) return false;
        }
        if(TABLE.equals(owner)) return offers(m);
        if("onClientReceived".equals(m.name) && m.desc.equals("(Lnet/minecraft/client/Minecraft;L"+owner+";"+PLAYER+CONTEXT+")V")) {
            InsnList check=new InsnList();
            check.add(new VarInsnNode(ALOAD,3));
            check.add(new VarInsnNode(ALOAD,4));
            check.add(new MethodInsnNode(INVOKESTATIC,GUARD,"entity","("+PLAYER+CONTEXT+")Z",false));
            returnIfStale(check);
            m.instructions.insert(check);
            return true;
        }
        if(owner.endsWith("MessageApplyAbsorption$Handler") && "onMessage".equals(m.name)
                && m.desc.startsWith("(Lichttt/mods/firstaid/common/network/MessageApplyAbsorption;"+CONTEXT+")")) {
            for(AbstractInsnNode x:m.instructions.toArray()) if(x instanceof MethodInsnNode) {
                MethodInsnNode call=(MethodInsnNode)x;
                if(!("func_152344_a".equals(call.name)||"addScheduledTask".equals(call.name))
                        || !call.desc.startsWith("(Ljava/lang/Runnable;)")) continue;
                InsnList wrap=new InsnList();
                wrap.add(new VarInsnNode(ALOAD,2));
                wrap.add(new MethodInsnNode(INVOKESTATIC,GUARD,"absorption","(Ljava/lang/Runnable;"+CONTEXT+")Ljava/lang/Runnable;",false));
                m.instructions.insertBefore(call,wrap);
                return true;
            }
        }
        if(!m.desc.equals("(Lnet/minecraft/network/play/server/SPacketBlockChange;)V")
                && !m.desc.equals("(Lnet/minecraft/network/play/server/SPacketMultiBlockChange;)V")) return false;
        FieldInsnNode world=null;
        MethodInsnNode dispatch=null;
        for(AbstractInsnNode x:m.instructions.toArray()) {
            if(x instanceof MethodInsnNode) {
                MethodInsnNode call=(MethodInsnNode)x;
                if("net/minecraft/network/PacketThreadUtil".equals(call.owner)
                        && ("func_180031_a".equals(call.name)||"checkThreadAndEnqueue".equals(call.name))) dispatch=call;
            }
            if(x.getOpcode()==GETFIELD) {
                FieldInsnNode field=(FieldInsnNode)x;
                if(owner.equals(field.owner) && "Lnet/minecraft/client/multiplayer/WorldClient;".equals(field.desc)) world=field;
            }
        }
        if(world==null || dispatch==null) return false;
        InsnList check=new InsnList();
        check.add(new VarInsnNode(ALOAD,0));
        check.add(new VarInsnNode(ALOAD,0));
        check.add(new FieldInsnNode(GETFIELD,owner,world.name,world.desc));
        check.add(new MethodInsnNode(INVOKESTATIC,GUARD,"block","(Ljava/lang/Object;Ljava/lang/Object;)Z",false));
        returnIfStale(check);
        m.instructions.insert(dispatch,check);
        return true;
    }

    private static void returnIfStale(InsnList check) {
        LabelNode proceed=new LabelNode();
        check.add(new JumpInsnNode(IFNE,proceed));
        check.add(new InsnNode(RETURN));
        check.add(proceed);
        check.add(new FrameNode(F_SAME,0,null,0,null));
    }

    private static boolean offers(MethodNode m) {
        // SME replaces both vanilla callers. Observe their common result instead.
        if(!("func_178148_a".equals(m.name) || "getEnchantmentList".equals(m.name))
                || !"(Lnet/minecraft/item/ItemStack;II)Ljava/util/List;".equals(m.desc)) return false;
        boolean found=false;
        for(AbstractInsnNode x:m.instructions.toArray()) if(x.getOpcode()==ARETURN) {
            InsnList capture=new InsnList();
            capture.add(new InsnNode(DUP));
            capture.add(new VarInsnNode(ALOAD,0));
            capture.add(new VarInsnNode(ILOAD,2));
            capture.add(new VarInsnNode(ILOAD,3));
            capture.add(new MethodInsnNode(INVOKESTATIC,LEDGER,"record","(Ljava/util/List;L"+TABLE+";II)V",false));
            m.instructions.insertBefore(x,capture);
            found=true;
        }
        return found;
    }
}
