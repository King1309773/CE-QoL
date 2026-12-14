package dev.rlcraftceaddons.ceqol.compat.drops;

import dev.rlcraftceaddons.ceqol.compat.drops.RecentDropHistory.Entry;
import dev.rlcraftceaddons.ceqol.config.ConfigFileStore;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

/** Stores local selections as registry IDs and numeric variant IDs. */
public final class MobDropFavoritesStore {
    public static final String FILE_NAME = "ceqol-mob-favorites.cfg";
    public static final int LIMIT = 64;
    private static final int MAX_BYTES = 32 * 1024;
    private static final String CATEGORY = "favorites";
    private static final String KEY = "entries";
    private static final Pattern REGISTRY_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    private final File file;

    public MobDropFavoritesStore(File file) {
        this.file = file;
    }

    public List<String> portableEntries() throws IOException {
        List<String> result = new ArrayList<>();
        for (Entry entry : load()) result.add(serialize(entry));
        return Collections.unmodifiableList(result);
    }

    public boolean replacePortableEntries(List<String> expected, List<String> next) throws IOException {
        return replace(decode(expected.toArray(new String[0])), decode(next.toArray(new String[0])));
    }

    public static void validatePortableEntry(String value) throws IOException {
        try {
            parseEntry(value);
        } catch (IllegalArgumentException failure) {
            throw new IOException("Invalid favorite identifier", failure);
        }
    }

    public static boolean isKnown(String value) { return MobDropLookupShortcut.isKnown(parseEntry(value)); }

    public static String label(String value) { return MobDropLookupShortcut.recentName(parseEntry(value)); }

    List<Entry> load() throws IOException {
        if (!file.exists()) return Collections.emptyList();
        if (!file.isFile() || Files.size(file.toPath()) > MAX_BYTES) {
            throw new IOException("Favorites file is invalid or too large");
        }
        try {
            return readEntries(ConfigFileStore.read(file));
        } catch (IllegalArgumentException failure) {
            throw new IOException("Favorites file has an invalid entry", failure);
        }
    }

    List<Entry> update(Entry entry, boolean save) throws IOException {
        synchronized (ConfigFileStore.class) {
            List<Entry> original = load();
            if (original.contains(entry) == save) return original;
            if (save && original.size() == LIMIT) throw new FullException();
            List<Entry> updated = new ArrayList<>(original);
            if (save) updated.add(entry);
            else updated.remove(entry);
            if (!replace(original, updated)) throw new IOException("Favorites changed before saving");
            return Collections.unmodifiableList(updated);
        }
    }

    private boolean replace(List<Entry> original, List<Entry> updated) throws IOException {
        synchronized (ConfigFileStore.class) {
            if (!load().equals(original)) return false;
            if (original.equals(updated)) return true;
            String[] serialized = updated.stream().map(MobDropFavoritesStore::serialize).toArray(String[]::new);
            ConfigFileStore.write(file, config -> {
                if (!readEntries(config).equals(original)) {
                    throw new IllegalStateException("Favorites changed before saving");
                }
                config.get(CATEGORY, KEY, new String[0]).set(serialized);
            }, config -> config.getConfigFile().length() <= MAX_BYTES && readEntries(config).equals(updated));
            return true;
        }
    }

    private static List<Entry> readEntries(Configuration config) {
        if (!config.hasKey(CATEGORY, KEY)) return Collections.emptyList();
        Property property = config.getCategory(CATEGORY).get(KEY);
        if (!property.isList() || property.getType() != Property.Type.STRING) {
            throw new IllegalArgumentException("Invalid favorites list");
        }
        return decode(property.getStringList());
    }

    private static List<Entry> decode(String[] values) {
        if (values.length > LIMIT) throw new IllegalArgumentException("Too many favorites entries");
        Set<Entry> entries = new LinkedHashSet<>();
        for (String value : values) {
            if (!entries.add(parseEntry(value))) {
                throw new IllegalArgumentException("Invalid or duplicate favorites identifier");
            }
        }
        return Collections.unmodifiableList(new ArrayList<>(entries));
    }

    private static Entry parseEntry(String value) {
        if (value.length() > MAX_BYTES) throw new IllegalArgumentException("Favorite identifier is too long");
        String[] parts = value.split(" ", -1);
        if (parts.length != 3 || !REGISTRY_ID.matcher(parts[0]).matches()) {
            throw new IllegalArgumentException("Invalid favorites identifier");
        }
        Entry entry = new Entry(new ResourceLocation(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
        if (!serialize(entry).equals(value)) throw new IllegalArgumentException("Invalid favorites identifier");
        return entry;
    }

    private static String serialize(Entry entry) {
        if (!entry.isVariant() && (entry.subspecies != -1 || entry.variant != -1)) {
            throw new IllegalArgumentException("Invalid favorites variant");
        }
        return entry.mob + " " + entry.subspecies + " " + entry.variant;
    }

    static final class FullException extends IOException {
        private FullException() {
            super("Favorites list is full");
        }
    }
}
