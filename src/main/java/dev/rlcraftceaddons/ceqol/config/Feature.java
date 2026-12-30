package dev.rlcraftceaddons.ceqol.config;

/** Optional CE QoL behavior with defaults for new and existing installations. */
public enum Feature {
    QUALITY_PANEL("qualityPanel", false),
    QUALITY_PREVIEW("qualityPreview", false),
    SCRIPTED_DROPS("scriptedDrops", true),
    LYCANITES_DROPS("lycanitesDrops", true),
    LOOT_TABLE_DROPS("lootTableDrops", true),
    RS_QUALITY_TRANSFER("rsQualityTransfer", false),
    CHINESE_TRANSLATIONS("chineseTranslations", true),
    FISHING_SUMMARY("fishingSummary", false),
    FISHING_WATER_HINT("fishingWaterHint", false),
    TEMPERATURE_ITEM_TOOLTIP("temperatureItemTooltip", false),
    MOB_DROP_LOOKUP_SHORTCUT("mobDropLookupShortcut", false),
    QUALITY_TARGET_NOTICE("qualityTargetNotice", false),
    QUALITY_TARGET_PROTECTION("qualityTargetProtection", false, false),
    FULLSCREEN_IME("fullscreenIme", false, false),
    TEMPERATURE_WARNINGS_ONLY("temperatureWarningsOnly", false, false),
    FISHING_ROD_ONLY("fishingRodOnly", false, false),
    HEI_PINYIN("heiPinyin", true, false),
    HEI_COMMENTS("heiComments", true, false),
    SETTINGS_PINYIN("settingsPinyin", false, false),
    SETTINGS_COMMENTS("settingsComments", false, false),
    HIDE_NAUSEA("hideNausea", false, false),
    HIDE_BLINDNESS("hideBlindness", false, false),
    SHOW_INVISIBLE_MOBS("showInvisibleMobs", false, false),
    XAERO_BIOMES("xaeroBiomes", false, false),
    EXTRA_TOOLTIPS("extraTooltips", false, false),
    BAUBLE_REFILL("baubleRefill", false, false),
    BAUBLE_REROLL("baubleReroll", false, false),
    WARN_WITHER("warnWither", false, false),
    WARN_GORGON("warnGorgon", false, false),
    WARN_ELDER("warnElder", false, false),
    SCROLL_TOOLTIPS("scrollTooltips", false, false),
    RAIDS_CLEANUP("raidsCleanup", false),
    CARPET_CLEANUP("carpetCleanup", false),
    NETHER_CLEANUP("netherCleanup", true),
    MINING_RESYNC("miningResync", false),
    STALE_PACKETS("stalePackets", false),
    RS_GEAR("rsGear", false),
    RS_HOTBAR("rsHotbar", false, false),
    RS_CONFIRM("rsConfirm", false, false),
    LYCANITES_CHAMPIONS("lycanitesChampions", false, false),
    RAGE_FIX("rageFix", false, false),
    SENSES_FIX("sensesFix", false, false),
    LYCANITES_INCONTROL("lycanitesInControl", false, false),
    PERF_HUD("perfHud", false, false),
    PERF_LOG("perfLog", false, false),
    TILE_SCAN("tileScan", false, false),
    PARTICLE_CAP("particleCap", false, false),
    FAR_EFFECTS("farEffects", false, false),
    FAR_CREATURES("farCreatures", false, false),
    FILTER_CHECK("filterCheck", false, false),
    LYCANITES_INFERNAL("lycanitesInfernal", false, false),
    LYCANITES_PIERCE("lycanitesPierce", false, false);

    public final String key;
    public final boolean restart;
    public final boolean defaultEnabled;
    private volatile boolean enabled;

    Feature(String key, boolean restart) {
        this(key, restart, true);
    }

    Feature(String key, boolean restart, boolean defaultEnabled) {
        this.key = key;
        this.restart = restart;
        this.defaultEnabled = defaultEnabled;
        this.enabled = defaultEnabled;
    }

    public boolean enabled() { return enabled; }

    void activate(boolean enabled) { this.enabled = enabled; }
}
