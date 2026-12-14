package dev.rlcraftceaddons.ceqol.sharedconfig;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** A closed list of instance-local client files. Profiles never provide filesystem paths. */
public final class SharedSettingsCatalog {
    private static final String PROFILE = "{profile}";
    private static final String MINIMAP = "xaero/minimap/";
    private static final String WORLD_MAP = "xaero/world-map/";

    public static final List<Target> TARGETS = Collections.unmodifiableList(Arrays.asList(
            new Target("bluesclient", "bluesclient", "bluesclient.json", JsonSettingsCodec.bluesClient()),
            new Target("debrisclient", "debrisclient", "debrisclient.json", JsonSettingsCodec.debrisClient()),
            new Target("debrisclient.inventory", "debrisclient", "debrisclient_inventory.json",
                    JsonSettingsCodec.debrisInventory()),
            new Target("firstaid", "firstaid", "firstaid.cfg", ForgeSettingsCodec.firstAid()),
            new Target("inventoryhud", "inventoryhud", "inventoryhud.cfg", ForgeSettingsCodec.inventoryHud()),
            new Target("inventoryhud.baubles", "inventoryhud", "InventoryHUD/baubles.json",
                    JsonSettingsCodec.inventoryBaubles()),
            new Target("xaerominimap.client", "xaerominimap", MINIMAP + "client.cfg", XaeroSettingsCodec.minimapClient()),
            new Target("xaerominimap.profile", "xaerominimap", MINIMAP + "profiles/{profile}.cfg",
                    MINIMAP + "client.cfg", XaeroSettingsCodec.minimapProfile()),
            new Target("xaerominimap.hud", "xaerominimap", "xaerohud.txt", XaeroSettingsCodec.hudLayout()),
            new Target("xaerominimap.info", "xaerominimap", MINIMAP + "profiles/info_display_config/{profile}.cfg.txt",
                    MINIMAP + "client.cfg", XaeroSettingsCodec.infoDisplay()),
            new Target("xaerominimap.radar", "xaerominimap", MINIMAP + "profiles/entity_radar_categories/{profile}.cfg.json",
                    MINIMAP + "client.cfg", XaeroSettingsCodec.radarCategories()),
            new Target("xaeroworldmap.client", "xaeroworldmap", WORLD_MAP + "client.cfg", XaeroSettingsCodec.worldMapClient()),
            new Target("xaeroworldmap.profile", "xaeroworldmap", WORLD_MAP + "profiles/{profile}.cfg",
                    WORLD_MAP + "client.cfg", XaeroSettingsCodec.worldMapProfile()),
            new Target("spartanhudbaubles", "spartanhudbaubles", "spartanhudbaubles.cfg",
                    ForgeSettingsCodec.spartanHudBaubles())));

    private SharedSettingsCatalog() { }

    @FunctionalInterface
    public interface Reader {
        byte[] read(String relative) throws IOException;
    }

    public static final class Target {
        public final String id;
        public final String mod;
        public final SettingsCodec codec;
        private final String path;
        private final String selector;

        private Target(String id, String mod, String path, SettingsCodec codec) {
            this(id, mod, path, null, codec);
        }

        private Target(String id, String mod, String path, String selector, SettingsCodec codec) {
            this.id = id;
            this.mod = mod;
            this.path = path;
            this.selector = selector;
            this.codec = codec;
        }

        public String relative(Reader reader) throws IOException {
            if (selector == null) return path;
            byte[] config = reader.read(selector);
            String profile = config == null ? "default" : XaeroSettingsCodec.activeProfile(config);
            return path.replace(PROFILE, profile);
        }

        /** Recovery targets the original file even if the active slot has since changed. */
        public boolean isKnownRelative(String relative) {
            if (selector == null) return path.equals(relative);
            int index = path.indexOf(PROFILE);
            String prefix = path.substring(0, index);
            String suffix = path.substring(index + PROFILE.length());
            int end = relative.length() - suffix.length();
            return end > index && relative.startsWith(prefix) && relative.endsWith(suffix)
                    && XaeroSettingsCodec.validProfileName(relative.substring(index, end));
        }
    }
}
