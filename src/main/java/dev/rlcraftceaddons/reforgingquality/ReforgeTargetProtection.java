package dev.rlcraftceaddons.reforgingquality;

import net.minecraft.item.ItemStack;

/** Protects manual clicks from stale inputs, both in the prompt and while awaiting the result. */
final class ReforgeTargetProtection {
    private static final int SLOW_RESPONSE_TICKS = 60;
    private ItemStack equipment;
    private ItemStack material;
    private ItemStack pendingMaterial;
    private int waitTicks;

    boolean beginRequest(ItemStack input) {
        if (waiting() || isOpen() || input.isEmpty()) return false;
        pendingMaterial = input.copy();
        waitTicks = 0;
        return true;
    }

    boolean waiting() {
        return pendingMaterial != null;
    }

    boolean delayed() {
        return waiting() && waitTicks >= SLOW_RESPONSE_TICKS;
    }

    void tick(ItemStack current) {
        if (!waiting()) return;
        // QualityTools syncs equipment (slot 0) before material (slot 1). A reroll
        // can produce identical NBT, so wait for consumption even if quality changed.
        if (!ItemStack.areItemStacksEqual(pendingMaterial, current)) {
            pendingMaterial = null;
        } else if (!delayed()) {
            waitTicks++;
        }
    }

    boolean isOpen() {
        return equipment != null;
    }

    void arm(ItemStack equipment, ItemStack material) {
        if (waiting()) return;
        this.equipment = equipment.copy();
        this.material = material.copy();
    }

    void validate(ItemStack equipment, ItemStack material) {
        if (isOpen() && (!ItemStack.areItemStacksEqual(this.equipment, equipment)
                || !ItemStack.areItemStacksEqual(this.material, material))) {
            cancel();
        }
    }

    boolean confirm(ItemStack equipment, ItemStack material) {
        validate(equipment, material);
        if (!isOpen()) return false;
        cancel();
        return true;
    }

    void cancel() {
        equipment = null;
        material = null;
    }
}
