package dev.rlcraftceaddons.ceqol.compat.champions.bootstrap;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

/** Replace only the ownable veto. Keep Infernal Mobs' permission, RNG and rank handling. */
public final class InfernalTransformer implements IClassTransformer, Opcodes {
    private static final String TARGET="atomicstryker.infernalmobs.common.InfernalMobsCore";
    private static final String HOOK="dev/rlcraftceaddons/ceqol/compat/champions/InfernalEligibility";
    private static final String ENTITY="(Lnet/minecraft/entity/EntityLivingBase;)Z";

    @Override public byte[] transform(String name,String target,byte[] bytes) {
        if (bytes==null || !TARGET.equals(target)) return bytes;
        try {
            ClassReader reader=new ClassReader(bytes);
            ClassNode node=new ClassNode();
            reader.accept(node,0);
            for (MethodNode method:node.methods) {
                if (!"isClassAllowed".equals(method.name) || !ENTITY.equals(method.desc)
                        || (method.access & ACC_STATIC)!=0) continue;
                TypeInsnNode veto=null;
                boolean hostile=false, permission=false;
                for (AbstractInsnNode ins:method.instructions.toArray()) {
                    if (ins.getOpcode()==INSTANCEOF) {
                        TypeInsnNode test=(TypeInsnNode)ins;
                        if ("net/minecraft/entity/monster/IMob".equals(test.desc)) hostile=true;
                        if (!"net/minecraft/entity/IEntityOwnable".equals(test.desc)) continue;
                        if (!hostile || veto!=null || !rejectsOwner(test)) return bytes;
                        veto=test;
                    } else if (ins instanceof MethodInsnNode) {
                        MethodInsnNode call=(MethodInsnNode)ins;
                        if (HOOK.equals(call.owner)) return bytes;
                        if (veto!=null && node.name.equals(call.owner) && "checkEntityClassAllowed".equals(call.name)
                                && ENTITY.equals(call.desc)) permission=true;
                    }
                }
                if (veto==null || !permission) break;
                method.instructions.set(veto,new MethodInsnNode(INVOKESTATIC,HOOK,"excludeOwnable",ENTITY,false));
                ClassWriter writer=new ClassWriter(reader,0);
                node.accept(writer);
                return writer.toByteArray();
            }
            LogManager.getLogger("CE QoL").warn("Unknown Infernal Mobs eligibility checks, leaving them unchanged");
        } catch (RuntimeException e) {
            LogManager.getLogger("CE QoL").warn("Skipping Infernal Mobs compatibility",e);
        }
        return bytes;
    }

    // Line numbers, labels and stack-map frames can separate consecutive opcodes.
    private static AbstractInsnNode step(AbstractInsnNode ins,boolean forward) {
        do {
            ins=forward?ins.getNext():ins.getPrevious();
        } while (ins!=null && ins.getOpcode()<0);
        return ins;
    }

    private static boolean rejectsOwner(TypeInsnNode test) {
        AbstractInsnNode load=step(test,false), branch=step(test,true);
        if (!(load instanceof VarInsnNode) || load.getOpcode()!=ALOAD || ((VarInsnNode)load).var!=1
                || branch==null || branch.getOpcode()!=IFEQ) return false;
        AbstractInsnNode zero=step(branch,true);
        if (zero==null || zero.getOpcode()!=ICONST_0) return false;
        AbstractInsnNode ret=step(zero,true);
        return ret!=null && ret.getOpcode()==IRETURN && step(ret,true)==step(((JumpInsnNode)branch).label,true);
    }
}
