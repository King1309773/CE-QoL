package com.northwestwind.forgeautofish.handler;

import java.util.Locale;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

final class FishingMessages {
    private static final String SUMMARY = "ceqol.fishing.summary";

    static ITextComponent toggle(boolean enabled) {
        return new TextComponentTranslation("toggle.forgeautofish", enabled ? "\u00a7aEnabled" : "\u00a7cDisabled");
    }

    static ITextComponent lowDurability() {
        return new TextComponentTranslation("ceqol.fishing.low_notice");
    }

    static ITextComponent reelLimit() {
        return new TextComponentTranslation("ceqol.fishing.limit_notice");
    }

    static ITextComponent summary(FishingSessionStats stats, ItemStack rod, String reason) {
        long seconds = stats.elapsedSeconds();
        String duration = String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
        return new TextComponentTranslation(SUMMARY, duration, stats.confirmedReels(), durability(rod),
                new TextComponentTranslation(SUMMARY + ".reason." + reason));
    }

    private static Object durability(ItemStack rod) {
        if (rod.isEmpty()) return new TextComponentTranslation(SUMMARY + ".no_rod");
        if (!rod.isItemStackDamageable()) return new TextComponentTranslation(SUMMARY + ".unbreakable");
        return Math.max(0L, (long) rod.getMaxDamage() - rod.getItemDamage());
    }
}
