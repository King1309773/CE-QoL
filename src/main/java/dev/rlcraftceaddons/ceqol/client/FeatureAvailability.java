package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.util.function.Predicate;
import net.minecraft.util.Util;

final class FeatureAvailability {
    enum State {
        ENABLED("enabled", 0x9CCDC1),
        DISABLED("disabled", 0xB9C4C6),
        RESTART_PENDING("restart_pending", 0xF2CD8C),
        MISSING("missing", 0xFFC3A0),
        SERVER_CONTROLLED("server", 0xAFCBE4),
        SINGLEPLAYER("singleplayer", 0xAFCBE4),
        CHINESE_ONLY("chinese_only", 0xAFCBE4),
        JER_HIDDEN("jer_hidden", 0xAFCBE4);

        final String key;
        final int color;

        State(String key, int color) {
            this.key = key;
            this.color = color;
        }
    }

    static String missing(Feature feature, Predicate<String> loaded) {
        if (isDrop(feature)) {
            if (!loaded.test("jei")) return "HEI / JEI";
            if (!loaded.test("jeresources")) return "JER";
        }
        switch (feature) {
            case RAIDS_CLEANUP: return loaded.test("raids") ? "" : "Raids Backport";
            case NETHER_CLEANUP: return loaded.test("nb") ? "" : "Unseen’s Nether Backport";
            case CARPET_CLEANUP: return loaded.test("forgedcarpet") ? "" : "Forged Carpet";
            case BAUBLE_REFILL:
                if (!loaded.test("craftingtweaks") && !loaded.test("refinedstorage")) return "Crafting Tweaks / RS";
                return loaded.test("bountifulbaubles") ? "" : "Bountiful Baubles";
            case BAUBLE_REROLL: return loaded.test("bountifulbaubles") ? "" : "Bountiful Baubles";
            case WARN_GORGON: return loaded.test("iceandfire") ? "" : "Ice and Fire";
            case HEI_PINYIN:
            case HEI_COMMENTS:
                if (!loaded.test("jei")) return "HEI";
                return feature == Feature.HEI_PINYIN && !loaded.test("jecharacters") ? "JE Characters" : "";
            case SETTINGS_PINYIN: return loaded.test("jecharacters") ? "" : "JE Characters";
            case XAERO_BIOMES: return loaded.test("xaerominimap") || loaded.test("xaeroworldmap") ? "" : "Xaero";
            case SCRIPTED_DROPS: return loaded.test("crafttweaker") ? "" : "CraftTweaker";
            case LYCANITES_DROPS: return loaded.test("lycanitesmobs") ? "" : "Lycanites Mobs";
            case LOOT_TABLE_DROPS: return loaded.test("loottweaker") ? "" : "LootTweaker";
            case RS_QUALITY_TRANSFER: return loaded.test("refinedstorage") ? "" : "Refined Storage";
            case FULLSCREEN_IME:
                return Util.getOSType() == Util.EnumOS.WINDOWS && loaded.test("cleanroom") ? "" : "Windows / Cleanroom";
            default: return "";
        }
    }

    static State resolve(Feature feature, boolean active, boolean saved, boolean missing,
                         boolean multiplayer, boolean chinese, boolean dropsHidden) {
        if (missing) return State.MISSING;
        if (feature == Feature.RS_QUALITY_TRANSFER && multiplayer) return State.SERVER_CONTROLLED;
        if (multiplayer && (feature == Feature.NETHER_CLEANUP || feature == Feature.RAIDS_CLEANUP || feature == Feature.CARPET_CLEANUP
                || feature == Feature.QUALITY_PREVIEW || feature == Feature.QUALITY_TARGET_NOTICE
                || feature == Feature.QUALITY_TARGET_PROTECTION)) return State.SINGLEPLAYER;
        if ((feature == Feature.CHINESE_TRANSLATIONS || feature == Feature.XAERO_BIOMES) && !chinese) return State.CHINESE_ONLY;
        if (isDrop(feature) && dropsHidden) return State.JER_HIDDEN;
        if (feature.restart && active != saved) return State.RESTART_PENDING;
        return active ? State.ENABLED : State.DISABLED;
    }

    private static boolean isDrop(Feature feature) {
        return feature == Feature.SCRIPTED_DROPS || feature == Feature.LYCANITES_DROPS
                || feature == Feature.LOOT_TABLE_DROPS || feature == Feature.MOB_DROP_LOOKUP_SHORTCUT;
    }
}
