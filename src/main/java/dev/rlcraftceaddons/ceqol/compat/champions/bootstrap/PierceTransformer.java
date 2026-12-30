package dev.rlcraftceaddons.ceqol.compat.champions.bootstrap;

import net.minecraft.launchwrapper.IClassTransformer;
import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.util.ArrayList;
import java.util.List;

/** Keep Lycanites' own split, shield handling, i-frames, attribution and hit callbacks. */
public final class PierceTransformer implements IClassTransformer, Opcodes {
    private static final String HOOK="dev/rlcraftceaddons/ceqol/compat/champions/PierceDamage";
    private static final String ENTITY="Lnet/minecraft/entity/Entity;";
    private static final String SOURCE="Lnet/minecraft/util/DamageSource;";
    private static final String DAMAGE="("+SOURCE+"F)";

    @Override public byte[] transform(String name,String target,byte[] bytes) {
        if (bytes==null || target==null) return bytes;
        boolean creature="com.lycanitesmobs.core.entity.BaseCreatureEntity".equals(target);
        boolean firstAid="ichttt.mods.firstaid.common.util.ArmorUtils".equals(target);
        boolean vanilla="net.minecraft.entity.EntityLivingBase".equals(target);
        if (!creature && !firstAid && !vanilla) return bytes;
        try {
            ClassReader reader=new ClassReader(bytes);
            ClassNode node=new ClassNode();
            reader.accept(node,0);
            int edits=0;
            for (MethodNode m:node.methods) {
                for (AbstractInsnNode i:m.instructions.toArray())
                    if (i instanceof MethodInsnNode && HOOK.equals(((MethodInsnNode)i).owner)) return bytes;
                if (creature) {
                    boolean melee="attackEntityAsMob".equals(m.name) && ("("+ENTITY+"D)Z").equals(m.desc);
                    boolean ranged="doRangedDamage".equals(m.name)
                            && ("("+ENTITY+"Lnet/minecraft/entity/projectile/EntityThrowable;FZ)Z").equals(m.desc);
                    if ((melee || ranged) && patchSplit(m)) edits++;
                } else if (firstAid) {
                    boolean potion="applyGlobalPotionModifiers".equals(m.name);
                    if (!potion && !"applyEnchantmentModifiers".equals(m.name)) continue;
                    MethodInsnNode check=absoluteCheck(m);
                    if (check==null) continue;
                    m.instructions.set(check,call(potion?"blockResistance":"blockEnchantments","("+SOURCE+")Z"));
                    edits++;
                } else if (("applyPotionDamageCalculations".equals(m.name) || "func_70672_c".equals(m.name))
                        && (DAMAGE+"F").equals(m.desc) && patchVanilla(m)) edits++;
            }
            if (edits!=(vanilla?1:2)) {
                LogManager.getLogger("CE QoL").warn("Unknown piercing damage layout, leaving {} unchanged",target);
                return bytes;
            }
            ClassWriter writer=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        } catch (RuntimeException e) {
            LogManager.getLogger("CE QoL").warn("Skipping piercing adjustment in "+target,e);
            return bytes;
        }
    }

    private static MethodInsnNode call(String name,String desc) {
        return new MethodInsnNode(INVOKESTATIC,HOOK,name,desc,false);
    }
    private static AbstractInsnNode previous(AbstractInsnNode node) {
        do { node=node.getPrevious(); } while (node!=null && node.getOpcode()<0);
        return node;
    }
    private static boolean patchSplit(MethodNode m) {
        VarInsnNode damage=null, pierce=null;
        List<MethodInsnNode> hits=new ArrayList<>();
        boolean read=false,absolute=false;
        for (AbstractInsnNode i:m.instructions.toArray()) {
            if (i instanceof MethodInsnNode) {
                MethodInsnNode f=(MethodInsnNode)i;
                if (f.name.equals("getPierce") && f.desc.equals("()D")) read=true;
                if ("func_151518_m".equals(f.name) || "setDamageIsAbsolute".equals(f.name)) absolute=true;
                if (("func_70097_a".equals(f.name) || "attackEntityFrom".equals(f.name)) && (DAMAGE+"Z").equals(f.desc)) {
                    if (absolute) hits.add(f);
                    absolute=false;
                }
            }
            if (!read || i.getOpcode()!=DCMPG) continue;
            AbstractInsnNode p=previous(i);
            if (p==null || p.getOpcode()!=DLOAD) continue;
            AbstractInsnNode convert=previous(p);
            if (convert==null || convert.getOpcode()!=F2D) continue;
            AbstractInsnNode d=previous(convert);
            if (d==null || d.getOpcode()!=FLOAD || damage!=null) return false;
            damage=(VarInsnNode)d;
            pierce=(VarInsnNode)p;
        }
        if (damage==null || hits.size()!=2 || (m.access&ACC_STATIC)!=0) return false;
        // Adjust the local after the shield override, before both the full and partial paths.
        InsnList code=new InsnList();
        code.add(new VarInsnNode(ALOAD,1));
        code.add(new VarInsnNode(FLOAD,damage.var));
        code.add(new VarInsnNode(DLOAD,pierce.var));
        code.add(call("split","("+ENTITY+"FD)D"));
        code.add(new VarInsnNode(DSTORE,pierce.var));
        m.instructions.insertBefore(damage,code);
        for (MethodInsnNode hit:hits) m.instructions.set(hit,call("attack","("+ENTITY+SOURCE+"F)Z"));
        return true;
    }

    private static MethodInsnNode absoluteCheck(MethodNode m) {
        for (AbstractInsnNode i:m.instructions.toArray()) if (i instanceof MethodInsnNode) {
            MethodInsnNode f=(MethodInsnNode)i;
            if (("func_151517_h".equals(f.name) || "isDamageAbsolute".equals(f.name))
                    && "net/minecraft/util/DamageSource".equals(f.owner) && "()Z".equals(f.desc)) return f;
        }
        return null;
    }
    private static boolean patchVanilla(MethodNode m) {
        MethodInsnNode abs=absoluteCheck(m), potion=null, epf=null;
        for (AbstractInsnNode i:m.instructions.toArray()) if (i instanceof MethodInsnNode) {
            MethodInsnNode f=(MethodInsnNode)i;
            if (("func_70644_a".equals(f.name) || "isPotionActive".equals(f.name))
                    && "(Lnet/minecraft/potion/Potion;)Z".equals(f.desc)) {
                if (potion!=null) return false;
                potion=f;
            }
            if (("func_77508_a".equals(f.name) || "getEnchantmentModifierDamage".equals(f.name))
                    && ("(Ljava/lang/Iterable;"+SOURCE+")I").equals(f.desc)) epf=f;
        }
        if (abs==null || potion==null || epf==null) return false;
        m.instructions.set(abs,call("blockBoth","("+SOURCE+")Z"));
        filter(m,potion,"resistance","Z");
        filter(m,epf,"enchantments","I");
        return true;
    }
    private static void filter(MethodNode method,MethodInsnNode site,String name,String type) {
        InsnList code=new InsnList();
        code.add(new VarInsnNode(ALOAD,1));
        code.add(call(name,"("+type+SOURCE+")"+type));
        method.instructions.insert(site,code);
    }
}
