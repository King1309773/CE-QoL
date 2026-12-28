package dev.rlcraftceaddons.ceqol.compat.champions;

import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.config.FeatureConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;

/** SRP 1.9.21 generates new attribute UUIDs for these effects at JVM startup. */
public enum ParasiteEffects {
    RAGE("rage"), SENSES("senses");

    private final ResourceLocation id;
    private final String effectName;
    private final String prefix;

    ParasiteEffects(String name) {
        id = new ResourceLocation("srparasites", name);
        effectName = "mob_effect.srparasites:" + name;
        prefix = effectName + " ";
    }

    public static void afterLoad(EntityLivingBase entity, NBTTagCompound data) {
        if (entity.world == null || entity.world.isRemote || !data.hasKey("Attributes", 9)) return;
        FeatureConfig.get();
        if (Feature.RAGE_FIX.enabled()) RAGE.repair(entity);
        if (Feature.SENSES_FIX.enabled()) SENSES.repair(entity);
    }

    private void repair(EntityLivingBase entity) {
        Potion potion = Potion.REGISTRY.getObject(id);
        if (potion == null || !effectName.equals(potion.getName())) return;
        PotionEffect effect = entity.getActivePotionEffect(potion);
        int level = effect == null || effect.getDuration() <= 0 ? -1 : effect.getAmplifier();
        if (this == SENSES) {
            repair(entity, potion, level, SharedMonsterAttributes.FOLLOW_RANGE);
        } else {
            repair(entity, potion, level, SharedMonsterAttributes.ATTACK_DAMAGE);
            repair(entity, potion, level, SharedMonsterAttributes.MOVEMENT_SPEED);
        }
    }

    private void repair(EntityLivingBase entity, Potion potion, int level, IAttribute key) {
        AttributeModifier template = potion.getAttributeModifierMap().get(key);
        if (template == null || template.getOperation() != 2) return;
        IAttributeInstance attribute = entity.getEntityAttribute(key);
        if (attribute == null) return;
        double amount = level < 0 ? 0 : potion.getAttributeModifierAmount(level, template);
        reconcile(attribute, template, level, amount);
    }

    // Leave foreign modifiers intact, even in case of a UUID collision. Never refresh
    // the effect itself: its remaining duration, particles and amplifier must survive.
    void reconcile(IAttributeInstance attribute, AttributeModifier template, int level, double amount) {
        if (!Double.isFinite(amount)) return;
        AttributeModifier current = attribute.getModifier(template.getID());
        if (current != null && !isOurs(current)) return;
        boolean keep = current != null && level >= 0 && current.getName().equals(prefix + level)
                && current.getAmount() == amount;
        List<AttributeModifier> stale = null;
        for (AttributeModifier modifier : attribute.getModifiersByOperation(2)) {
            if ((keep && modifier.getID().equals(template.getID())) || !isOurs(modifier)) continue;
            if (stale == null) stale = new ArrayList<>();
            stale.add(modifier);
        }
        if (stale != null) for (AttributeModifier modifier : stale) attribute.removeModifier(modifier);
        if (!keep && level >= 0) {
            attribute.applyModifier(new AttributeModifier(template.getID(), prefix + level, amount, 2));
        }
    }

    private boolean isOurs(AttributeModifier modifier) {
        String name = modifier.getName();
        if (modifier.getOperation() != 2 || !name.startsWith(prefix) || name.length() == prefix.length()) return false;
        for (int i = prefix.length(); i < name.length(); i++) {
            char c = name.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }
}
