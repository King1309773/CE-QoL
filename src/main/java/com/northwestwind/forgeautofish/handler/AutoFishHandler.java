package com.northwestwind.forgeautofish.handler;

import com.northwestwind.forgeautofish.AutoFishSettings;
import com.northwestwind.forgeautofish.keybind.KeyBinds;
import dev.rlcraftceaddons.ceqol.config.Feature;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.item.ItemFishingRod;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.CPacketPlayerTryUseItem;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Client-only fishing actions driven by real bite sounds and acknowledged hook changes. */
public class AutoFishHandler {
    private static final double BITE_SOUND_RADIUS_SQUARED = 1.0;
    private static final int HUD_CUE_TICKS = 30;

    private final FishingCycle cycle = new FishingCycle();
    private final FishingSessionStats stats = new FishingSessionStats();
    private boolean autofishenabled;
    private String stopReason;
    private EntityPlayerSP sessionPlayer;
    private WorldClient sessionWorld;
    private NetHandlerPlayClient sessionConnection;
    private ItemStack boundRod = ItemStack.EMPTY;
    private int boundSlot = -1;
    private boolean needsManualCast;
    private int previousRecastTicks;
    private EntityFishHook observedHook;
    private String hudCue;
    private int hudCueTicks;

    @SubscribeEvent
    @SideOnly(Side.CLIENT)
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        handleToggle();
    }

    @SubscribeEvent
    @SideOnly(Side.CLIENT)
    public void onMouseInput(InputEvent.MouseInputEvent event) {
        handleToggle();
    }

    private synchronized void handleToggle() {
        if (KeyBinds.autofish == null || !KeyBinds.autofish.isPressed()) return;
        while (KeyBinds.autofish.isPressed()) {
            // Consume repeats now, so unrelated input cannot replay a toggle.
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (!bindSession(mc)) return;
        if (autofishenabled) {
            ItemStack rod = trackRod();
            confirmReel(sessionPlayer.fishEntity);
            showSummary(rod, "manual");
            autofishenabled = false;
        } else {
            autofishenabled = true;
            stats.start();
        }
        stopReason = null;
        resetRod();
        observedHook = sessionPlayer.fishEntity;
        dev.rlcraftceaddons.ceqol.client.tools.ClientNotices.show(sessionPlayer,"fishing",FishingMessages.toggle(autofishenabled),false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    @SideOnly(Side.CLIENT)
    public synchronized void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!autofishenabled || event.getHand() != EnumHand.MAIN_HAND) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (event.getEntityPlayer() != mc.player || !bindSession(mc)) return;
        if (trackRod().isEmpty()) return;
        EntityFishHook hook = sessionPlayer.fishEntity;
        // Account for an already removed hook before discarding unsent actions.
        confirmReel(hook);
        cycle.onManualUse(hook);
        hudCueTicks = 0;
        if (hook != null) {
            previousRecastTicks = 0;
        } else if (previousRecastTicks == 0) {
            needsManualCast = false;
        }
    }

    @SubscribeEvent
    @SideOnly(Side.CLIENT)
    public synchronized void onSound(PlaySoundEvent event) {
        if (!autofishenabled) return;
        ISound sound = event.getSound();
        if (sound instanceof dev.rlcraftceaddons.ceqol.client.tools.SoundSample) return;
        if (sound == null || sound.getSoundLocation() == null
            || !"minecraft:entity.bobber.splash".equals(sound.getSoundLocation().toString())) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (!bindSession(mc) || trackRod().isEmpty() || needsManualCast) return;
        EntityFishHook hook = sessionPlayer.fishEntity;
        if (!FishingCycle.isLiveHook(hook, sessionPlayer) || cycle.processed(hook)) return;
        double dx = sound.getXPosF() - hook.posX;
        double dy = sound.getYPosF() - hook.posY;
        double dz = sound.getZPosF() - hook.posZ;
        if (dx * dx + dy * dy + dz * dz <= BITE_SOUND_RADIUS_SQUARED) {
            cycle.queueBite(hook);
        }
        // Observe the event only. Muting/replacing the sound is left to other mods.
    }

    @SubscribeEvent
    @SideOnly(Side.CLIENT)
    public synchronized void onClientTick(TickEvent.ClientTickEvent event) {
        // Player ticks stop when the client returns to the menu.
        if (event.phase != TickEvent.Phase.END || sessionWorld == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world != sessionWorld || mc.player != sessionPlayer
                || sessionPlayer.isDead || mc.getConnection() != sessionConnection) {
            clearSession();
        }
    }

    @SubscribeEvent
    @SideOnly(Side.CLIENT)
    public synchronized void onPlayerTick(TickEvent.PlayerTickEvent event) {
        // A physical client also contains the single-player logical server.
        if (event.side != Side.CLIENT || event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null) {
            clearSession();
            return;
        }
        if (event.player != mc.player || !bindSession(mc)) return;
        if (!autofishenabled) {
            cycle.reset();
            if ("low_durability".equals(stopReason) && !belowReserve(sessionPlayer.getHeldItemMainhand())) {
                stopReason = null;
            }
            return;
        }

        ItemStack rod = trackRod();
        EntityFishHook hook = sessionPlayer.fishEntity;
        if (previousRecastTicks > 0) previousRecastTicks = hook == null ? previousRecastTicks - 1 : 0;
        if (!rod.isEmpty()) confirmReel(hook);
        if (belowReserve(rod)) {
            stopAutomatically(rod, "low_durability", FishingMessages.lowDurability());
            return;
        }
        int limit = AutoFishSettings.confirmedReelLimit;
        if (limit > 0 && stats.confirmedReels() >= limit) {
            stopAutomatically(rod, "reel_limit", FishingMessages.reelLimit());
            return;
        }
        if (rod.isEmpty() || needsManualCast) return;

        updateCastCue(hook);
        FishingCycle.Action action = cycle.tick(hook, sessionPlayer);
        if (action != FishingCycle.Action.NONE) {
            sessionConnection.sendPacket(new CPacketPlayerTryUseItem(EnumHand.MAIN_HAND));
            cycle.actionSent(action);
            if (action == FishingCycle.Action.REEL) showHudCue("bite");
        }
    }

    private boolean belowReserve(ItemStack rod) {
        return AutoFishSettings.protectRod && isRod(rod) && rod.isItemStackDamageable()
                && (long) rod.getMaxDamage() - rod.getItemDamage()
                <= Math.max(1, Math.min(100, AutoFishSettings.durabilityReserve));
    }

    private void updateCastCue(EntityFishHook hook) {
        if (hudCueTicks > 0) hudCueTicks--;
        if (hook != observedHook && FishingCycle.isLiveHook(hook, sessionPlayer) && !cycle.processed(hook)) {
            observedHook = hook;
            // An acknowledged recast can happen before the player has finished reading the bite cue.
            showHudCue(hudCueTicks > 0 && "bite".equals(hudCue) ? "bite_recast" : "cast");
        }
    }

    private void showHudCue(String cue) {
        hudCue = cue;
        hudCueTicks = HUD_CUE_TICKS;
    }

    private boolean bindSession(Minecraft mc) {
        EntityPlayerSP player = mc.player;
        WorldClient world = mc.world;
        NetHandlerPlayClient connection = mc.getConnection();
        if (player == null || world == null || connection == null || player.isDead) {
            clearSession();
            return false;
        }
        if (player != sessionPlayer || world != sessionWorld || connection != sessionConnection) {
            resetRod();
            sessionPlayer = player;
            sessionWorld = world;
            sessionConnection = connection;
            observedHook = player.fishEntity;
            if (autofishenabled) stats.start();
        }
        return true;
    }

    private ItemStack trackRod() {
        ItemStack held = sessionPlayer.getHeldItemMainhand();
        if (!isRod(held)) {
            if (boundSlot >= 0 || sessionPlayer.fishEntity != null) invalidateRod();
            boundRod = ItemStack.EMPTY;
            boundSlot = -1;
            return ItemStack.EMPTY;
        }
        if (boundSlot >= 0 && !matchesBoundRod(held)) invalidateRod();
        boundRod = held;
        boundSlot = sessionPlayer.inventory.currentItem;
        return held;
    }

    private boolean matchesBoundRod(ItemStack held) {
        if (boundSlot != sessionPlayer.inventory.currentItem) return false;
        if (held == boundRod) return true;

        // The server replaces the stack object to sync reel wear. In that window, more wear
        // on an otherwise matching stack in the same slot is indistinguishable from that update.
        return cycle.waitingForRemoval() && held.getItem() == boundRod.getItem()
            && held.getCount() == boundRod.getCount() && held.isItemStackDamageable()
            && held.getItemDamage() > boundRod.getItemDamage()
            && ItemStack.areItemStackTagsEqual(held, boundRod);
    }

    private boolean isRod(ItemStack held) {
        return !held.isEmpty() && held.getItem() instanceof ItemFishingRod;
    }

    private void confirmReel(EntityFishHook hook) {
        if (cycle.confirmReel(hook)) stats.recordReel();
    }

    private void showSummary(ItemStack rod, String reason) {
        if (Feature.FISHING_SUMMARY.enabled()) {
            sessionPlayer.sendStatusMessage(FishingMessages.summary(stats, rod, reason), false);
        }
    }

    private void stopAutomatically(ItemStack rod, String reason, ITextComponent notice) {
        showSummary(rod, reason);
        autofishenabled = false;
        stopReason = reason;
        resetRod();
        dev.rlcraftceaddons.ceqol.client.tools.ClientNotices.show(sessionPlayer,"fishing",notice,true);
    }

    private void invalidateRod() {
        if (cycle.waitingForNewHook()) {
            // A recast already sent can still spawn a bobber for the previous rod.
            previousRecastTicks = cycle.remainingNewHookTicks();
        }
        cycle.reset();
        needsManualCast = true;
        hudCueTicks = 0;
    }

    private void resetRod() {
        cycle.reset();
        boundRod = ItemStack.EMPTY;
        boundSlot = -1;
        needsManualCast = false;
        previousRecastTicks = 0;
        observedHook = null;
        hudCueTicks = 0;
    }

    private void clearSession() {
        resetRod();
        stopReason = null;
        sessionPlayer = null;
        sessionWorld = null;
        sessionConnection = null;
    }

    public synchronized String statusKey() {
        if (stopReason != null) return stopReason;
        if (!autofishenabled) return "off";
        if (sessionPlayer == null) return "no_session";
        ItemStack rod = sessionPlayer.getHeldItemMainhand();
        if (!isRod(rod)) return "no_rod";
        if (previousRecastTicks > 0) return "waiting_hook";
        if (needsManualCast || (boundSlot >= 0 && !matchesBoundRod(rod))) return "manual_cast";
        if (cycle.waitingForRemoval()) return "recasting";
        if (cycle.waitingForNewHook()) return "waiting_hook";
        EntityFishHook hook = sessionPlayer.fishEntity;
        if (!FishingCycle.isLiveHook(hook, sessionPlayer)) return "manual_cast";
        return cycle.processed(hook) ? "manual_reset" : "waiting_bite";
    }

    public synchronized String hudStatusKey() {
        if (Feature.FISHING_ROD_ONLY.enabled()
                && (sessionPlayer == null || !isRod(sessionPlayer.getHeldItemMainhand()))) return "off";
        String status = statusKey();
        if (hudCueTicks > 0 && ("waiting_bite".equals(status) || "recasting".equals(status)
                || "waiting_hook".equals(status))) return hudCue;
        return status;
    }

    public synchronized long confirmedReels() {
        return stats.confirmedReels();
    }
}
