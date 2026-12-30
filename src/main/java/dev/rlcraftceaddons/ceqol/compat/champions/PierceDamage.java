package dev.rlcraftceaddons.ceqol.compat.champions;

import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.config.FeatureConfig;
import dev.rlcraftceaddons.ceqol.config.PierceSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import static dev.rlcraftceaddons.ceqol.config.PierceSettings.Option.*;

/** Only the actual Lycanites piercing call carries a context. Never mutate a shared DamageSource. */
public final class PierceDamage {
    private PierceDamage() {}

    private static final ThreadLocal<Hit> current=new ThreadLocal<>();
    private static final class Hit {
        final DamageSource source;
        final PierceSettings options;
        Hit(DamageSource source,PierceSettings options) { this.source=source; this.options=options; }
    }
    private static PierceSettings options(Entity target) {
        if (!Feature.LYCANITES_PIERCE.enabled() || target==null || target.world==null || target.world.isRemote)
            return null;
        PierceSettings p=FeatureConfig.get().pierce();
        return p.on(PLAYERS) && !(target instanceof EntityPlayer)?null:p;
    }

    public static double split(Entity target,float damage,double pierce) {
        PierceSettings p=options(target);
        return p==null?pierce:p.amount(pierce,damage);
    }

    public static boolean attack(Entity target,DamageSource source,float amount) {
        PierceSettings p=options(target);
        if (p==null || (!p.on(ENCHANT) && !p.on(RESIST))) return target.attackEntityFrom(source,amount);
        Hit previous=current.get();
        current.set(new Hit(source,p));
        try { return target.attackEntityFrom(source,amount); }
        finally {
            if (previous==null) current.remove(); else current.set(previous);
        }
    }

    private static PierceSettings active(DamageSource source) {
        Hit h=current.get();
        return h!=null && h.source==source?h.options:null;
    }

    // First Aid has separate absolute-damage checks for effects and local enchantments.
    public static boolean blockResistance(DamageSource source) {
        if (!source.isDamageAbsolute()) return false;
        PierceSettings p=active(source);
        return p==null || !p.on(RESIST);
    }
    public static boolean blockEnchantments(DamageSource source) {
        if (!source.isDamageAbsolute()) return false;
        PierceSettings p=active(source);
        return p==null || !p.on(ENCHANT);
    }

    // Vanilla shares a single early return, then checks resistance and EPF independently.
    public static boolean blockBoth(DamageSource source) {
        return source.isDamageAbsolute() && active(source)==null;
    }
    public static boolean resistance(boolean present,DamageSource source) {
        if (!present || !source.isDamageAbsolute()) return present;
        PierceSettings p=active(source);
        return p==null || p.on(RESIST);
    }
    public static int enchantments(int points,DamageSource source) {
        if (points==0 || !source.isDamageAbsolute()) return points;
        PierceSettings p=active(source);
        return p!=null && !p.on(ENCHANT)?0:points;
    }
}
