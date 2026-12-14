package dev.rlcraftceaddons.ceqol.client.tools;

import java.lang.reflect.Method;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import org.apache.logging.log4j.LogManager;

/** Optional mod APIs. Each lookup is cached and an incompatible mod only disables its own probe. */
final class MobTraits {
    private static final Method CAP = find("c4.champions.common.capability.CapabilityChampionship",
            "getChampionship", EntityLiving.class);
    private static final Method RANK = find("c4.champions.common.capability.IChampionship", "getRank");
    private static final Method TIER = find("c4.champions.common.rank.Rank", "getTier");
    private static final Method PARENT = find("net.silentchaos512.scalinghealth.entity.EntityBlightFire", "getParent");
    private static final Method GOLD = find("lykrast.defiledlands.common.entity.passive.EntityBookWyrm", "isGolden");

    static boolean champions() { return CAP != null && RANK != null && TIER != null; }
    static boolean blights() { return PARENT != null; }

    private static Method find(String type, String name, Class<?>... params) {
        try {
            return Class.forName(type, false, MobTraits.class.getClassLoader()).getMethod(name, params);
        } catch (ClassNotFoundException absent) {
            return null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            LogManager.getLogger("CE QoL").warn("Cannot read {}.{}", type, name, e);
            return null;
        }
    }

    static int tier(EntityLiving mob) {
        if (!champions()) return 0;
        try {
            Object data = CAP.invoke(null, mob);
            Object rank = data == null ? null : RANK.invoke(data);
            if (rank != null) return (int) TIER.invoke(rank);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {}
        return 0;
    }

    static EntityLiving blightParent(Entity marker) {
        if (PARENT == null || !PARENT.getDeclaringClass().isInstance(marker)) return null;
        try {
            Object parent = PARENT.invoke(marker);
            if (parent instanceof EntityLiving) return (EntityLiving) parent;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {}
        return null;
    }

    static boolean golden(EntityLiving mob) {
        if (GOLD == null || !GOLD.getDeclaringClass().isInstance(mob)) return false;
        try {
            return (boolean) GOLD.invoke(mob);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
    }
}
