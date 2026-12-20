package dev.rlcraftceaddons.ceqol.compat.memory;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.PlayerAdvancements;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;

/** Server-thread cleanup for the local integrated server only. No client-world references. */
public final class SessionCleanup {
    private boolean raids, carpet;
    private WeakReference<MinecraftServer> server = new WeakReference<>(null);
    private final List<WeakReference<EntityPlayerMP>> pending = new ArrayList<>();

    public void register() {
        raids = Loader.isModLoaded("raids");
        carpet = Loader.isModLoaded("forgedcarpet");
        if (raids || carpet) MinecraftForge.EVENT_BUS.register(this);
    }

    public void starting(MinecraftServer local) {
        pending.clear();
        server = new WeakReference<>(local);
    }

    @SubscribeEvent
    public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        if (player.server != server.get()) return;
        // PlayerList fires logout before PlayerAdvancements.dispose(). Defer until after disposal.
        if ((raids && Feature.RAIDS_CLEANUP.enabled()) || (carpet && Feature.CARPET_CLEANUP.enabled()))
            pending.add(new WeakReference<>(player));
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !pending.isEmpty()) flush(false);
    }

    public void stopped() {
        try {
            flush(true);
        } finally {
            server.clear();
        }
    }

    private void flush(boolean stopping) {
        MinecraftServer local = server.get();
        try {
            if (local == null) return;
            Set<EntityPlayerMP> departed = Collections.newSetFromMap(new IdentityHashMap<>());
            for (WeakReference<EntityPlayerMP> ref : pending) {
                EntityPlayerMP p = ref.get();
                if (p != null && p.server == local && (stopping ||
                        local.getPlayerList().getPlayerByUUID(p.getUniqueID()) != p)) departed.add(p);
            }
            if (raids && Feature.RAIDS_CLEANUP.enabled() && !departed.isEmpty()) {
                try {
                    for (Object trigger : CriteriaTriggers.getAll()) {
                        if (!trigger.getClass().getName().equals("net.smileycorp.raids.common.util.RaidsCriterionTrigger")) continue;
                        Map<?,?> listeners = (Map<?,?>) field(trigger.getClass(), "listeners").get(trigger);
                        for (EntityPlayerMP p : departed) {
                            PlayerAdvancements progress = p.getAdvancements();
                            if (progress != null) removeEmpty(listeners, progress);
                        }
                    }
                } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                    raids = false;
                    LogManager.getLogger("CE QoL").warn("Raids cleanup unavailable", ex);
                }
            }
            if (carpet && Feature.CARPET_CLEANUP.enabled() && (stopping || !departed.isEmpty())) {
                try {
                    Class<?> handler = Class.forName("carpet.forge.network.CarpetPacketHandler");
                    Map<?,?> remote = (Map<?,?>) field(handler, "remoteCarpetPlayers").get(null);
                    Set<?> valid = (Set<?>) field(handler, "validCarpetPlayers").get(null);
                    removePlayers(remote, valid, p -> stopping
                            ? p instanceof EntityPlayerMP && ((EntityPlayerMP)p).server == local : departed.contains(p));
                    if (stopping) {
                        Field current = field(Class.forName("carpet.forge.CarpetServer"), "minecraft_server");
                        if (current.get(null) == local) current.set(null, null);
                    }
                } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                    carpet = false;
                    LogManager.getLogger("CE QoL").warn("Forged Carpet cleanup unavailable", ex);
                }
            }
        } finally {
            pending.clear();
        }
    }

    private static Field field(Class<?> owner, String key) throws NoSuchFieldException {
        Field f = owner.getDeclaredField(key);
        f.setAccessible(true);
        return f;
    }

    static void removeEmpty(Map<?,?> listeners, Object progress) {
        listeners.entrySet().removeIf(e -> e.getKey() == progress && e.getValue() instanceof Set
                && ((Set<?>)e.getValue()).isEmpty());
    }

    static void removePlayers(Map<?,?> remote, Set<?> valid, Predicate<Object> departed) {
        remote.keySet().removeIf(departed);
        valid.removeIf(departed);
    }
}
