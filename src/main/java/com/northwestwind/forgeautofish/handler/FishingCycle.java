package com.northwestwind.forgeautofish.handler;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityFishHook;

/** Tracks a bite, the removal of its hook, and the appearance of the next hook. */
final class FishingCycle {
    private static final int RECAST_DELAY_TICKS = 10;
    private static final int ACK_TIMEOUT_TICKS = 60;

    enum Action { NONE, REEL, RECAST }

    private enum Stage { WAITING_FOR_BITE, WAITING_FOR_REMOVAL, WAITING_FOR_NEW_HOOK }

    private Stage stage = Stage.WAITING_FOR_BITE;
    private EntityFishHook pendingBite;
    private EntityFishHook processedHook;
    private int elapsedTicks;
    private boolean awaitingReelConfirmation;

    void queueBite(EntityFishHook hook) {
        // A new hook can bite before the next player tick sees it.
        if (stage != Stage.WAITING_FOR_BITE) cancelPending();
        pendingBite = hook;
    }

    Action tick(EntityFishHook hook, EntityPlayerSP player) {
        switch (stage) {
            case WAITING_FOR_REMOVAL:
                return waitForRemoval(hook);
            case WAITING_FOR_NEW_HOOK:
                elapsedTicks++;
                if (hook != null || elapsedTicks >= ACK_TIMEOUT_TICKS) cancelPending();
                return Action.NONE;
            default:
                boolean shouldReel = isLiveHook(hook, player) && pendingBite == hook && !processed(hook);
                pendingBite = null;
                if (!shouldReel) return Action.NONE;
                processedHook = hook;
                stage = Stage.WAITING_FOR_REMOVAL;
                elapsedTicks = 0;
                return Action.REEL;
        }
    }

    private Action waitForRemoval(EntityFishHook hook) {
        elapsedTicks++;
        if (hook != null && !processed(hook)) {
            // A manual cast has already supplied a different hook.
            cancelPending();
        } else if (hook == null && elapsedTicks >= RECAST_DELAY_TICKS) {
            stage = Stage.WAITING_FOR_NEW_HOOK;
            elapsedTicks = 0;
            return Action.RECAST;
        } else if (elapsedTicks >= ACK_TIMEOUT_TICKS) {
            cancelPending();
        }
        return Action.NONE;
    }

    void actionSent(Action action) {
        if (action == Action.REEL) awaitingReelConfirmation = true;
    }

    boolean confirmReel(EntityFishHook hook) {
        if (!awaitingReelConfirmation || hook != null) return false;
        awaitingReelConfirmation = false;
        return true;
    }

    void onManualUse(EntityFishHook hook) {
        // An already sent cast still needs its spawn guard if the player switches rods.
        if (hook == null && waitingForNewHook()) return;
        cancelPending();
        // The old bobber may remain visible and emit another splash until the server removes it.
        if (hook != null) processedHook = hook;
    }

    boolean processed(EntityFishHook hook) {
        return hook == processedHook;
    }

    static boolean isLiveHook(EntityFishHook hook, EntityPlayer player) {
        return hook != null && !hook.isDead && hook.getAngler() == player;
    }

    boolean waitingForRemoval() {
        return stage == Stage.WAITING_FOR_REMOVAL;
    }

    boolean waitingForNewHook() {
        return stage == Stage.WAITING_FOR_NEW_HOOK;
    }

    int remainingNewHookTicks() {
        return ACK_TIMEOUT_TICKS - elapsedTicks;
    }

    void reset() {
        cancelPending();
        processedHook = null;
    }

    private void cancelPending() {
        pendingBite = null;
        awaitingReelConfirmation = false;
        elapsedTicks = 0;
        stage = Stage.WAITING_FOR_BITE;
        // The same hook cannot trigger another reel after an acknowledgment timeout.
    }
}
