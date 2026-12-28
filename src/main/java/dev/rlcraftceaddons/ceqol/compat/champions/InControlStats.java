package dev.rlcraftceaddons.ceqol.compat.champions;

import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.config.FeatureConfig;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.Loader;

/** Remember the rule, never the resulting base: Lycanites can change level or variant later. */
public final class InControlStats {
    private static final String KEY = "ceqol:incontrol";
    private InControlStats() {}

    public static void record(EntityLivingBase entity, Object action, boolean health, float factor, float add) {
        if (entity == null || entity.world == null || entity.world.isRemote || action == null) return;
        FeatureConfig.get();
        if (!Feature.LYCANITES_INCONTROL.enabled() || !Float.isFinite(factor) || !Float.isFinite(add)) return;
        // Only In Control's CheckSpawn and EntityJoinWorld getters use these two actions.
        // McJtyTools is also shared with unrelated mods.
        String source = action.getClass().getName();
        boolean join = source.equals("mcjty.incontrol.rules.SpawnRule$4");
        if (!join && !source.equals("mcjty.incontrol.rules.SpawnRule$3")) return;
        for (Class<?> type = entity.getClass(); type != null; type = type.getSuperclass()) {
            if (!"com.lycanitesmobs.core.entity.BaseCreatureEntity".equals(type.getName())) continue;
            NBTTagCompound data = entity.getEntityData();
            if (!data.hasKey(KEY, 10)) data.setTag(KEY, new NBTTagCompound());
            remember(data.getCompoundTag(KEY), health, join, factor, add);
            return;
        }
    }

    static void remember(NBTTagCompound rules, boolean health, boolean join, float factor, float add) {
        String key = key(health, join);
        // Each event uses the first matching rule. Replace, never append, on rejoin.
        rules.setFloat(key + "Factor", factor);
        rules.setFloat(key + "Add", add);
    }

    private static String key(boolean health, boolean join) {
        if (health) return join ? "joinHealth" : "spawnHealth";
        return join ? "joinDamage" : "spawnDamage";
    }

    public static void restore(EntityLiving mob) {
        // Called directly after ChampionStats.restore, which initializes server settings.
        if (mob.world == null || mob.world.isRemote || !Feature.LYCANITES_INCONTROL.enabled()
                || !mob.getEntityData().hasKey(KEY, 10) || !Loader.isModLoaded("incontrol")) return;
        NBTTagCompound rules = mob.getEntityData().getCompoundTag(KEY);
        apply(mob.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH), rules, true);
        apply(mob.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE), rules, false);
    }

    static void apply(IAttributeInstance attr, NBTTagCompound rules, boolean health) {
        if (attr == null) return;
        double base = attr.getBaseValue();
        double value = adjust(adjust(base, rules, key(health, false)), rules, key(health, true));
        if (Double.isFinite(value) && value != base && (health ? value > 0 : value >= 0)) attr.setBaseValue(value);
    }

    private static double adjust(double base, NBTTagCompound rules, String key) {
        if (!rules.hasKey(key + "Factor", 5) || !rules.hasKey(key + "Add", 5)) return base;
        return base * rules.getFloat(key + "Factor") + rules.getFloat(key + "Add");
    }
}
