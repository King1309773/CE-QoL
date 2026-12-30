package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.config.Feature;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.*;
import net.minecraft.entity.*;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Render-only decisions. The whitelist deliberately excludes custom particle subclasses. */
public final class PackRender {
    static final class Budget {
        int accepted;
        boolean skip(double distanceSq,boolean cap,boolean far) {
            if (distanceSq<=64) return false;
            if (far && distanceSq>32*32) return true;
            if (!cap) return false;
            if (accepted>=80) return true;
            accepted++;
            return false;
        }
    }
    private static final Budget budget=new Budget();

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase==TickEvent.Phase.START) budget.accepted=0;
    }

    public static boolean skipParticle(Particle p) {
        boolean cap=Feature.PARTICLE_CAP.enabled(), far=Feature.FAR_EFFECTS.enabled();
        if ((!cap && !far) || p==null) return false;
        Class<?> c=p.getClass();
        if (c!=ParticleSmokeNormal.class && c!=ParticleCloud.class
                && c!=ParticlePortal.class && c!=ParticleFlame.class) return false;
        Minecraft mc=Minecraft.getMinecraft();
        if (!mc.isCallingFromMinecraftThread() || mc.world==null) return false;
        Entity eye=mc.getRenderViewEntity();
        AxisAlignedBB box=p.getBoundingBox();
        if (eye==null || box==null) return false;
        return budget.skip(eye.getDistanceSq((box.minX+box.maxX)*.5,box.minY,(box.minZ+box.maxZ)*.5),cap,far);
    }

    static boolean animal(String path) {
        switch (path) {
            case "maka": case "arisaur": case "yale": case "bobeko": return true;
            default: return false;
        }
    }

    public static boolean skipAnimal(Entity e) {
        if (!Feature.FAR_CREATURES.enabled() || !(e instanceof EntityLiving)) return false;
        Minecraft mc=Minecraft.getMinecraft();
        Entity eye=mc.getRenderViewEntity();
        if (eye==null || e.world!=mc.world || eye.getDistanceSq(e)<=48*48 || e==mc.pointedEntity) return false;
        ResourceLocation id=EntityList.getKey(e);
        if (id==null || !"lycanitesmobs".equals(id.getNamespace()) || !animal(id.getPath())) return false;
        EntityLiving living=(EntityLiving)e;
        return living.isNonBoss() && !e.hasCustomName() && !e.isGlowing() && !e.isRiding()
                && !e.isBeingRidden() && !living.getLeashed() && living.getAttackTarget()==null
                && !e.isBurning() && living.hurtTime==0 && MobTraits.tier(living)==0;
    }
}
