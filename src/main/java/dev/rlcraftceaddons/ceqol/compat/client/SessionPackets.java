package dev.rlcraftceaddons.ceqol.compat.client;

import dev.rlcraftceaddons.ceqol.config.Feature;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Selective guards on the client thread after the original packet dispatch. */
public final class SessionPackets {
    private SessionPackets() {}

    static boolean valid(Object source,Object current,Object world,Object active) {
        return source!=null && source==current && world!=null && world==active;
    }

    public static boolean block(Object handler,Object world) {
        if(!Feature.STALE_PACKETS.enabled()) return true;
        Minecraft mc=Minecraft.getMinecraft();
        return valid(handler,mc.getConnection(),world,mc.world);
    }

    public static boolean entity(EntityPlayer player,MessageContext context) {
        if(!Feature.STALE_PACKETS.enabled()) return true;
        Minecraft mc=Minecraft.getMinecraft();
        return player!=null && player==mc.player && context!=null
                && valid(context.netHandler,mc.getConnection(),player.world,mc.world);
    }

    public static Runnable absorption(Runnable task,MessageContext context) {
        // Only the scheduled task may read the client player/world. The packet
        // may arrive before earlier login or dimension messages have run.
        return ()->{
            if(entity(Minecraft.getMinecraft().player,context)) task.run();
        };
    }
}
