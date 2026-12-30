package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.config.Feature;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.resources.I18n;

/** A content source is independent of optional dependencies and active duplicate features. */
public final class SettingLabel {
    private SettingLabel() {}

    static String source(Feature feature) {
        switch (feature) {
            case QUALITY_PANEL: case QUALITY_PREVIEW:
            case QUALITY_TARGET_NOTICE: case QUALITY_TARGET_PROTECTION: return "Quality Tools";
            case TEMPERATURE_WARNINGS_ONLY: case TEMPERATURE_ITEM_TOOLTIP: return "Simple Difficulty";
            case WARN_GORGON: return "Ice and Fire";
            case BAUBLE_REFILL: case BAUBLE_REROLL: return "Bountiful Baubles";
            case RAIDS_CLEANUP: return "Raids Backport";
            case LYCANITES_PIERCE: case FAR_CREATURES: return "Lycanites Mobs";
            case LYCANITES_INCONTROL: return "In Control!";
            case SENSES_FIX:
            case RAGE_FIX: return "Scape and Run: Parasites";
            case LYCANITES_INFERNAL: return "Lycanites Mobs / Infernal Mobs";
            case LYCANITES_CHAMPIONS: return "Lycanites Mobs / Champions";
            case NETHER_CLEANUP: return "Unseen’s Nether Backport";
            case CARPET_CLEANUP: return "Forged Carpet";
            case RS_GEAR: case RS_HOTBAR: case RS_CONFIRM: case RS_QUALITY_TRANSFER: return "Refined Storage";
            case SCRIPTED_DROPS: return "CraftTweaker";
            case MOB_DROP_LOOKUP_SHORTCUT: return "HEI / JEI";
            case SETTINGS_PINYIN: case HEI_PINYIN: return "JE Characters";
            default: return "";
        }
    }

    static String full(String title, String source) {
        return source.isEmpty() || title.equalsIgnoreCase(source) ? title : I18n.format("ceqol.nav.source", title, source);
    }

    /** Keep the title intact when the parenthesized text would be cut off. */
    public static String inline(FontRenderer font, int width, String title, String source) {
        if (!source.isEmpty()) {
            String combined = full(title, source);
            if (font.getStringWidth(combined) <= width) return combined;
        }
        return title;
    }

    static String fit(FontRenderer font, int width, String title, String source) {
        if (!source.isEmpty() && !title.equalsIgnoreCase(source)) {
            String combined = full(title + "§7", source);
            if (font.getStringWidth(combined) <= width) return combined;
        }
        return ConfigButton.fit(font, title, width);
    }
}
