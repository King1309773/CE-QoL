package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.util.function.Predicate;
import net.minecraft.util.Util;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import dev.rlcraftceaddons.ceqol.compat.memory.NetherStructures;

final class FeatureAvailability {
    enum State {
        ENABLED("enabled", 0x9CCDC1),
        DISABLED("disabled", 0xB9C4C6),
        RESTART_PENDING("restart_pending", 0xF2CD8C),
        INCOMPATIBLE("incompatible", 0xFFC3A0),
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

    static String requirement(Feature feature) {
        if (feature == Feature.NETHER_CLEANUP) {
            ModContainer mod = Loader.instance().getIndexedModList().get("nb");
            return netherIssue(mod == null ? null : mod.getVersion());
        }
        return missing(feature, Loader::isModLoaded);
    }

    static String netherIssue(String installed) {
        if (installed == null) return "Unseen’s Nether Backport";
        if (NetherStructures.supports(installed)) return "";
        return installed + " → " + NetherStructures.SUPPORTED_VERSION;
    }

    static State runtime(Feature feature, boolean active, boolean saved, boolean missing,
                         boolean multiplayer, boolean chinese, boolean dropsHidden) {
        if (missing && feature == Feature.NETHER_CLEANUP && Loader.isModLoaded("nb")) return State.INCOMPATIBLE;
        return resolve(feature,active,saved,missing,multiplayer,chinese,dropsHidden);
    }

    static String detail(State state) {
        return state == State.INCOMPATIBLE ? "state.version_detail" : "state.missing_detail";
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
            case LYCANITES_PIERCE: case FAR_CREATURES: return loaded.test("lycanitesmobs") ? "" : "Lycanites Mobs";
            case LYCANITES_INCONTROL:
                if (!loaded.test("incontrol")) return "In Control!";
                return loaded.test("lycanitesmobs") ? "" : "Lycanites Mobs";
            case SENSES_FIX:
            case RAGE_FIX: return loaded.test("srparasites") ? "" : "Scape and Run: Parasites";
            case LYCANITES_INFERNAL:
                if (!loaded.test("infernalmobs")) return "Infernal Mobs";
                return loaded.test("lycanitesmobs") ? "" : "Lycanites Mobs";
            case LYCANITES_CHAMPIONS:
                if (!loaded.test("champions")) return "Champions";
                return loaded.test("lycanitesmobs") ? "" : "Lycanites Mobs";
            case LYCANITES_DROPS: return loaded.test("lycanitesmobs") ? "" : "Lycanites Mobs";
            case LOOT_TABLE_DROPS: return loaded.test("loottweaker") ? "" : "LootTweaker";
            case RS_GEAR: case RS_HOTBAR: case RS_CONFIRM: case RS_QUALITY_TRANSFER: return loaded.test("refinedstorage") ? "" : "Refined Storage";
            case FULLSCREEN_IME:
                return Util.getOSType() == Util.EnumOS.WINDOWS && loaded.test("cleanroom") ? "" : "Windows / Cleanroom";
            default: return "";
        }
    }

    static State resolve(Feature feature, boolean active, boolean saved, boolean missing,
                         boolean multiplayer, boolean chinese, boolean dropsHidden) {
        if (missing) return State.MISSING;
        if ((feature == Feature.SENSES_FIX || feature == Feature.LYCANITES_INCONTROL
                || feature == Feature.RAGE_FIX || feature == Feature.LYCANITES_PIERCE || feature == Feature.LYCANITES_INFERNAL || feature == Feature.LYCANITES_CHAMPIONS || feature == Feature.RS_QUALITY_TRANSFER || feature == Feature.RS_GEAR || feature == Feature.RS_HOTBAR) && multiplayer) return State.SERVER_CONTROLLED;
        if (multiplayer && (feature == Feature.RS_CONFIRM || feature == Feature.MINING_RESYNC || feature == Feature.NETHER_CLEANUP || feature == Feature.RAIDS_CLEANUP || feature == Feature.CARPET_CLEANUP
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
