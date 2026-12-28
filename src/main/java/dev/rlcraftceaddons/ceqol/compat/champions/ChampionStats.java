package dev.rlcraftceaddons.ceqol.compat.champions;

import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.config.FeatureConfig;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import static net.minecraft.entity.SharedMonsterAttributes.*;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;

/** Server only. No entity references, per-tick work or persistent second set of attributes. */
public final class ChampionStats {
    private static volatile Access access;
    private static volatile boolean unavailable;

    private ChampionStats() {}

    public static void restore(EntityLiving mob) {
        if (mob.world == null || mob.world.isRemote || unavailable) return;
        // A dedicated server loads our core plugin without the client mod's preInit.
        FeatureConfig.get();
        if (!Feature.LYCANITES_CHAMPIONS.enabled()) return;
        try {
            Access api = access;
            if (api == null) {
                if (!Loader.isModLoaded("champions")) return;
                access = api = new Access();
            }
            api.restore(mob);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            unavailable = true;
            LogManager.getLogger("CE QoL").warn("Disabling incompatible Lycanites champion stat fix", failure);
        }
    }

    // Read the live Champions rank and growth config, including custom tiers.
    private static final class Access {
        final Method capability, rank, factor;
        final Field growth, health, damage, armor, knockback;

        Access() throws ReflectiveOperationException {
            capability = Class.forName("c4.champions.common.capability.CapabilityChampionship")
                    .getMethod("getChampionship", EntityLiving.class);
            rank = capability.getReturnType().getMethod("getRank");
            factor = rank.getReturnType().getMethod("getGrowthFactor");
            growth = Class.forName("c4.champions.common.config.ConfigHandler").getField("growth");
            health = growth.getType().getField("health");
            damage = growth.getType().getField("attackDamage");
            armor = growth.getType().getField("armor");
            knockback = growth.getType().getField("knockbackResist");
        }

        void restore(EntityLiving mob) throws ReflectiveOperationException {
            Object cap = capability.invoke(null, mob);
            Object current = cap == null ? null : rank.invoke(cap);
            if (current == null) return;
            int scale = (Integer) factor.invoke(current);
            if (scale <= 0) return;
            Object config = growth.get(null);
            IAttributeInstance hp = mob.getEntityAttribute(MAX_HEALTH);
            IAttributeInstance atk = mob.getEntityAttribute(ATTACK_DAMAGE);
            IAttributeInstance def = mob.getEntityAttribute(ARMOR);
            IAttributeInstance kb = mob.getEntityAttribute(KNOCKBACK_RESISTANCE);
            if (hp == null || atk == null || def == null || kb == null) return;
            // These four bases have just been reset by Lycanites. Calling Rank.applyGrowth
            // would also stack untouched toughness and attack speed, and heal the mob.
            double h = hp.getBaseValue() * (1 + scale * health.getDouble(config));
            double a = atk.getBaseValue() * (1 + scale * damage.getDouble(config));
            double d = def.getBaseValue() + scale * armor.getDouble(config);
            double k = kb.getBaseValue() + scale * knockback.getDouble(config);
            if (!(h > 0) || !Double.isFinite(h) || !Double.isFinite(a) || !Double.isFinite(d) || !Double.isFinite(k)) return;
            hp.setBaseValue(h);
            atk.setBaseValue(a);
            def.setBaseValue(d);
            kb.setBaseValue(k);
        }
    }
}
