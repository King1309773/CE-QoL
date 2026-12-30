package dev.rlcraftceaddons.ceqol.compat.champions;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.monster.IMob;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;

public final class InfernalEligibility {
    private static final AtomicBoolean warned=new AtomicBoolean();
    private InfernalEligibility() {}

    /** Called at the original INSTANCEOF instruction on the spawn path only. */
    public static boolean excludeOwnable(EntityLivingBase entity) {
        if (!(entity instanceof IEntityOwnable)) return false;
        if (!Feature.LYCANITES_INFERNAL.enabled() || !(entity instanceof IMob)
                || entity.world==null || entity.world.isRemote) return true;
        try {
            ResourceLocation id=EntityList.getKey(entity);
            if (id==null || !"lycanitesmobs".equals(id.getNamespace())) return true;
            if (((IEntityOwnable)entity).getOwnerId()!=null) return true;
            return Access.INSTANCE==null || !Access.INSTANCE.wild(entity);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            warn(e);
            return true;
        }
    }

    private static void warn(Throwable e) {
        if (warned.compareAndSet(false,true))
            LogManager.getLogger("CE QoL").warn("Could not verify Lycanites ownership, retaining Infernal Mobs exclusion",e);
    }

    // Resolve optional Lycanites members only when the first relevant wild mob spawns.
    private static final class Access {
        static final Access INSTANCE=load();
        private final Class<?> type;
        private final Method tamed, pet, bound, minion, master, player;
        private final Field pedestal, fromPedestal, altar;

        private static Access load() {
            try { return new Access(); }
            catch (ReflectiveOperationException | RuntimeException | LinkageError e) { warn(e); return null; }
        }
        private Access() throws ReflectiveOperationException {
            type=Class.forName("com.lycanitesmobs.core.entity.TameableCreatureEntity",false,
                    InfernalEligibility.class.getClassLoader());
            tamed=type.getMethod("isTamed");
            pet=type.getMethod("hasPetEntry");
            bound=type.getMethod("isBoundPet");
            minion=type.getMethod("isMinion");
            master=type.getMethod("getMasterTarget");
            player=type.getMethod("getPlayerOwner");
            pedestal=type.getField("summoningPedestal");
            fromPedestal=type.getField("fromSummoningPedestal");
            altar=type.getField("altarSummoned");
        }
        boolean wild(EntityLivingBase entity) throws ReflectiveOperationException {
            return type.isInstance(entity) && Boolean.FALSE.equals(tamed.invoke(entity))
                    && Boolean.FALSE.equals(pet.invoke(entity)) && Boolean.FALSE.equals(bound.invoke(entity))
                    && Boolean.FALSE.equals(minion.invoke(entity)) && !fromPedestal.getBoolean(entity)
                    && !altar.getBoolean(entity) && pedestal.get(entity)==null
                    && master.invoke(entity)==null && player.invoke(entity)==null;
        }
    }
}
