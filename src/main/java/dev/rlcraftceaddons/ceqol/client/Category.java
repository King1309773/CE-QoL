package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.client.SettingsSearch.Entry;
import java.util.*;
import static dev.rlcraftceaddons.ceqol.client.SettingsSearch.Entry.*;

/** Single ordering shared by the home grid, category lists, bookmarks and search paths. */
enum Category {
    HUD(TEMPERATURE_PAGE, THIRST_PAGE, HUD_LAYOUT, TEMP_ALERTS_ONLY),
    ITEMS(EXTRA_TOOLTIPS, TEMPERATURE_TOOLTIP, SCROLL_TOOLTIPS, RS_TRANSFER, RS_GEAR, RS_HOTBAR, RS_CONFIRM, BAUBLE_REFILL, ITEM_LOCK),
    FORGE(QUALITY_PANEL, QUALITY_PREVIEW, QUALITY_TARGET_NOTICE, QUALITY_TARGET_PROTECTION,
            AUTO_ROLL, BAUBLE_REROLL, ANVIL_LEVEL, PLAN_BOOKS, ENCHANT_OFFERS),
    EXPLORE(CONTAINER_GLOW, DROP_HIGHLIGHT, RARE, CHAMPION, BLIGHT, WARN_WITHER, WARN_GORGON, WARN_ELDER, CAMERA, QUICK_POINT),
    FISH(FISH_PAGE, FISHING_KEY, FISHING_ROD_ONLY, FISHING_WATER_HINT, FISHING_SUMMARY),
    HEI(MOB_DROP_SHORTCUT, SCRIPTED_DROPS, LYCANITES_DROPS, LOOT_TABLE_DROPS, HEI_PINYIN, HEI_COMMENTS),
    MEDIA(MUTE_SOUNDS, HIDE_NAUSEA, HIDE_BLINDNESS, SHOW_INVISIBLE_MOBS),
    INPUT(FULLSCREEN_IME, TRANSLATIONS, MINING_RESYNC, LYCANITES_CHAMPIONS, LYCANITES_INFERNAL, LYCANITES_PIERCE, RAGE_FIX, SENSES_FIX, LYCANITES_INCONTROL, STALE_PACKETS, XAERO_BIOMES, SETTINGS_PINYIN, SETTINGS_COMMENTS, RAIDS_CLEANUP, CARPET_CLEANUP, NETHER_CLEANUP),
    PERFORMANCE(PERF_HUD, PERF_LOG, TILE_SCAN, PARTICLE_CAP, FAR_EFFECTS, FAR_CREATURES, FILTER_CHECK),
    BACKUPS(PRESET_LIBRARY, PERSONAL_BACKUP, HELPER_SETTINGS),
    FAVORITES(), RECENT();

    final List<Entry> entries;
    Category(Entry... entries) {
        this.entries = Collections.unmodifiableList(Arrays.asList(entries));
    }

    String key() { return "ceqol.nav." + name(); }
    private static final Map<Entry, Category> INDEX = new EnumMap<>(Entry.class);
    static {
        for (Category group : values()) for (Entry e : group.entries)
            if (INDEX.put(e, group) != null) throw new IllegalStateException("Duplicate setting " + e);
        for (Entry e : Entry.values()) {
            if (INDEX.containsKey(e)) continue;
            switch (e.screen) {
                case CEQoLConfigScreen.TEMPERATURE:
                case CEQoLConfigScreen.THIRST: INDEX.put(e, HUD); break;
                case CEQoLConfigScreen.FISHING_SETTINGS: INDEX.put(e, FISH); break;
                case CEQoLConfigScreen.TOOLS:
                    if (e == MOB_HIGHLIGHT || e == MOB_PERFORMANCE) INDEX.put(e, EXPLORE);
                    else if (e.control >= 3 && e.control <= 6) INDEX.put(e, MEDIA);
                    break;
                default: break;
            }
        }
    }
    static Category of(Entry entry) { return INDEX.get(entry); }
}
