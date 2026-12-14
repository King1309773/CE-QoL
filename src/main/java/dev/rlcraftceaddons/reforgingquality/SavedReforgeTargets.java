package dev.rlcraftceaddons.reforgingquality;

import com.google.common.io.BaseEncoding;
import dev.rlcraftceaddons.ceqol.config.ConfigFileStore;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

/** Local preferences keyed by the Quality Tools pool and untranslated quality names. */
public final class SavedReforgeTargets {
    public static final String FILE_NAME = "ceqol-reforge-targets.cfg";
    private static final String CATEGORY = "targets";
    private static final String ACTIVE = "active_target_groups";
    private static final String DEFAULT = "default";
    private static final String GROUP_PREFIX = "target_groups.p_";
    private static final String ARCHIVED = "archived";
    private static final BaseEncoding HEX = BaseEncoding.base16().lowerCase();
    static final int MAX_NAME_LENGTH = 32;
    private static volatile long revision;
    private final File file;

    public SavedReforgeTargets(File file) {
        this.file = file;
    }

    static long revision() { return revision; }

    public List<String> load(String pool) throws IOException {
        checkFile();
        if (!file.exists()) return Collections.emptyList();
        Configuration config = ConfigFileStore.read(file);
        Property property = config.hasCategory(CATEGORY) ? config.getCategory(CATEGORY).get(pool) : null;
        try {
            return property == null ? Collections.emptyList() : readIds(property, pool);
        } catch (IllegalArgumentException failure) {
            throw new IOException("Invalid reforge targets for " + pool, failure);
        }
    }

    public void save(String pool, List<String> ids) throws IOException {
        synchronized (SavedReforgeTargets.class) {
            Groups before = groups(pool);
            String group = before.active == null ? "" : before.active;
            if (before.archived.contains(group)) throw new IOException("Choose a named reforge target group");
            Map<String, List<String>> entries = new LinkedHashMap<>(before.entries);
            entries.put(group, ids);
            updatePool(pool, before, new Groups(group, entries, before.archived));
        }
    }

    Groups groups(String pool) throws IOException {
        checkFile();
        try {
            return file.exists() ? readGroups(ConfigFileStore.read(file), pool)
                    : Groups.EMPTY;
        } catch (IllegalArgumentException failure) {
            throw new IOException("Invalid target groups for " + pool, failure);
        }
    }

    boolean saveNamed(String pool, String name, List<String> ids) throws IOException {
        String trimmed = name.trim();
        if (!validName(trimmed)) throw new IllegalArgumentException("Invalid target group name");
        return selectGroup(pool, trimmed, ids);
    }

    boolean activate(String pool, String name) throws IOException {
        return selectGroup(pool, name, null);
    }

    private boolean selectGroup(String pool, String name, List<String> newIds) throws IOException {
        synchronized (SavedReforgeTargets.class) {
            Groups before = groups(pool);
            List<String> saved = before.entries.get(name);
            if (newIds == null && (saved == null || before.archived.contains(name))
                    || newIds != null && saved != null) return false;
            if (name.equals(before.active)) return true;
            List<String> selected = newIds == null ? saved : newIds;
            Map<String, List<String>> entries = new LinkedHashMap<>(before.entries);
            entries.put(name, selected);
            updatePool(pool, before, new Groups(name, entries, before.archived));
            return true;
        }
    }

    boolean rename(String pool, String from, String to) throws IOException {
        if (!validName(to)) throw new IllegalArgumentException("Invalid target group name");
        synchronized (SavedReforgeTargets.class) {
            Groups before = groups(pool);
            if (!before.entries.containsKey(from) || before.entries.containsKey(to)) return false;
            Map<String, List<String>> entries = new LinkedHashMap<>(before.entries);
            entries.put(to, entries.remove(from));
            Set<String> archived = new LinkedHashSet<>(before.archived);
            if (archived.remove(from)) archived.add(to);
            updatePool(pool, before, new Groups(from.equals(before.active) ? to : before.active, entries, archived));
            return true;
        }
    }

    boolean archive(String pool, String name, boolean archive) throws IOException {
        synchronized (SavedReforgeTargets.class) {
            Groups before = groups(pool);
            if (!before.entries.containsKey(name) || before.archived.contains(name) == archive) return false;
            Set<String> archived = new LinkedHashSet<>(before.archived);
            if (archive) archived.add(name);
            else archived.remove(name);
            String active = before.active;
            if (name.equals(active)) {
                active = before.entries.keySet().stream().filter(group -> !archived.contains(group)).findFirst().orElse(null);
            } else if (active == null && !archive) {
                active = name;
            }
            updatePool(pool, before, new Groups(active, before.entries, archived));
            return true;
        }
    }

    private void updatePool(String pool, Groups before, Groups after) throws IOException {
        if (before.equals(after)) return;
        ConfigFileStore.write(file, config -> {
            if (!before.equals(readGroups(config, pool))) {
                throw new IllegalStateException("Target groups changed before save");
            }
            writePool(config, pool, after);
        }, config -> after.equals(readGroups(config, pool)));
        revision++;
    }

    public Map<String, Groups> library() throws IOException {
        checkFile();
        try {
            return file.exists() ? readLibrary(ConfigFileStore.read(file)) : Collections.emptyMap();
        } catch (IllegalArgumentException failure) {
            throw new IOException("Invalid reforge target groups", failure);
        }
    }

    public boolean replaceLibrary(Map<String, Groups> expected, Map<String, Groups> next) throws IOException {
        synchronized (SavedReforgeTargets.class) {
            if (!library().equals(expected)) return false;
            if (expected.equals(next)) return true;
            ConfigFileStore.write(file, config -> {
                if (!readLibrary(config).equals(expected)) {
                    throw new IllegalStateException("Target groups changed before save");
                }
                Set<String> pools = new LinkedHashSet<>(expected.keySet());
                pools.addAll(next.keySet());
                for (String pool : pools) {
                    Groups group = next.getOrDefault(pool, Groups.EMPTY);
                    if (!group.equals(expected.get(pool))) writePool(config, pool, group);
                }
            }, config -> readLibrary(config).equals(next));
            revision++;
            return true;
        }
    }

    public Map<String, List<String>> snapshot() throws IOException {
        checkFile();
        try {
            return file.exists() ? readTargets(ConfigFileStore.read(file)) : Collections.emptyMap();
        } catch (IllegalArgumentException failure) {
            throw new IOException("Invalid reforge targets", failure);
        }
    }

    /** Active group names for comparing personal backup changes. An empty name is the default group. */
    public Map<String, String> activeGroupNames() throws IOException {
        checkFile();
        if (!file.exists()) return Collections.emptyMap();
        Configuration config = ConfigFileStore.read(file);
        Map<String, String> result = new LinkedHashMap<>();
        try {
            for (String pool : readTargets(config).keySet()) result.put(pool, activeName(config, pool));
        } catch (IllegalArgumentException failure) {
            throw new IOException("Invalid active target groups", failure);
        }
        return Collections.unmodifiableMap(result);
    }

    /** Replaces the reviewed active selections so existing personal backups remain compatible. */
    public boolean replace(Map<String, List<String>> expected, Map<String, List<String>> next) throws IOException {
        synchronized (SavedReforgeTargets.class) {
            if (!snapshot().equals(expected)) return false;
            if (expected.equals(next)) return true;
            ConfigFileStore.write(file, config -> {
                if (!readTargets(config).equals(expected)) {
                    throw new IllegalStateException("Reforge targets changed before save");
                }
                for (String pool : expected.keySet()) {
                    if (next.containsKey(pool)) continue;
                    config.getCategory(CATEGORY).remove(pool);
                    if (config.hasCategory(ACTIVE)) config.getCategory(ACTIVE).remove(pool);
                }
                for (Map.Entry<String, List<String>> entry : next.entrySet()) {
                    String pool = entry.getKey();
                    if (entry.getValue().equals(expected.get(pool))) continue;
                    writeSelection(config, pool, activeName(config, pool), entry.getValue());
                }
            }, config -> readTargets(config).equals(next));
            revision++;
            return true;
        }
    }

    private void checkFile() throws IOException {
        if (Files.isSymbolicLink(file.toPath()) || file.exists() && !file.isFile()) {
            throw new IOException("Invalid reforge target file");
        }
    }

    public static boolean validName(String name) {
        return !name.isEmpty() && name.length() <= MAX_NAME_LENGTH && name.equals(name.trim())
                && name.codePoints().noneMatch(ch -> Character.isISOControl(ch) || ch == '\u00a7'
                        || ch >= Character.MIN_SURROGATE && ch <= Character.MAX_SURROGATE);
    }

    private static Groups readGroups(Configuration config, String pool) {
        Map<String, List<String>> entries = new LinkedHashMap<>();
        String groupCategory = groupCategory(pool);
        if (config.hasCategory(groupCategory)) {
            for (Map.Entry<String, Property> entry : config.getCategory(groupCategory).entrySet()) {
                String key = entry.getKey();
                if (!DEFAULT.equals(key) && !key.startsWith("n_")) continue;
                String name = groupName(key);
                entries.put(name, readIds(entry.getValue(), pool));
            }
        }
        Property property = config.hasCategory(CATEGORY) ? config.getCategory(CATEGORY).get(pool) : null;
        String active = property == null ? null : activeName(config, pool);
        if (active != null) entries.put(active, readIds(property, pool));
        Property flag = config.hasCategory(groupCategory) ? config.getCategory(groupCategory).get(ARCHIVED) : null;
        Set<String> archived = new LinkedHashSet<>();
        if (flag != null) {
            for (String key : readIds(flag, pool)) archived.add(groupName(key));
        }
        return new Groups(active, entries, archived);
    }

    private static Map<String, Groups> readLibrary(Configuration config) {
        Map<String, Groups> result = new LinkedHashMap<>();
        Set<String> pools = new LinkedHashSet<>(readTargets(config).keySet());
        for (String category : config.getCategoryNames()) {
            if (!category.startsWith(GROUP_PREFIX)) continue;
            String pool = new String(HEX.decode(category.substring(GROUP_PREFIX.length())), StandardCharsets.UTF_8);
            if (pool.isEmpty() || !category.equals(groupCategory(pool))) {
                throw new IllegalArgumentException("Invalid target group pool");
            }
            pools.add(pool);
        }
        for (String pool : pools) {
            Groups groups = readGroups(config, pool);
            if (!groups.entries.isEmpty()) result.put(pool, groups);
        }
        return Collections.unmodifiableMap(result);
    }

    private static void writePool(Configuration config, String pool, Groups groups) {
        String category = groupCategory(pool);
        if (config.hasCategory(category)) {
            for (String key : new ArrayList<>(config.getCategory(category).keySet())) {
                if (DEFAULT.equals(key) || ARCHIVED.equals(key) || key.startsWith("n_")) {
                    config.getCategory(category).remove(key);
                }
            }
        }
        groups.entries.forEach((name, ids) -> writeGroup(config, pool, name, ids));
        if (!groups.archived.isEmpty()) {
            String[] flags = groups.archived.stream().map(SavedReforgeTargets::groupKey).toArray(String[]::new);
            config.get(category, ARCHIVED, flags).set(flags);
        }
        if (groups.active == null) {
            if (config.hasCategory(CATEGORY)) config.getCategory(CATEGORY).remove(pool);
            if (config.hasCategory(ACTIVE)) config.getCategory(ACTIVE).remove(pool);
        } else {
            writeSelection(config, pool, groups.active, groups.entries.get(groups.active));
        }
    }

    private static String activeName(Configuration config, String pool) {
        Property property = config.hasCategory(ACTIVE) ? config.getCategory(ACTIVE).get(pool) : null;
        if (property == null) return "";
        if (property.getType() != Property.Type.STRING || property.isList()) {
            throw new IllegalArgumentException("Invalid active target group for " + pool);
        }
        return groupName(property.getString());
    }

    private static void writeSelection(Configuration config, String pool, String name, List<String> ids) {
        String[] selected = ids.toArray(new String[0]);
        config.get(CATEGORY, pool, selected).set(selected);
        if (name.isEmpty()) {
            if (config.hasCategory(ACTIVE)) config.getCategory(ACTIVE).remove(pool);
        } else {
            writeGroup(config, pool, name, ids);
            String key = groupKey(name);
            config.get(ACTIVE, pool, key).set(key);
        }
    }

    private static void writeGroup(Configuration config, String pool, String name, List<String> ids) {
        String[] selected = ids.toArray(new String[0]);
        config.get(groupCategory(pool), groupKey(name), selected).set(selected);
    }

    private static String groupCategory(String pool) {
        return GROUP_PREFIX + HEX.encode(pool.getBytes(StandardCharsets.UTF_8));
    }

    private static String groupKey(String name) {
        return name.isEmpty() ? DEFAULT : "n_" + HEX.encode(name.getBytes(StandardCharsets.UTF_8));
    }

    private static String groupName(String key) {
        if (DEFAULT.equals(key)) return "";
        if (key.startsWith("n_")) {
            String name = new String(HEX.decode(key.substring(2)), StandardCharsets.UTF_8);
            if (validName(name) && key.equals(groupKey(name))) return name;
        }
        throw new IllegalArgumentException("Invalid target group name");
    }

    private static Map<String, List<String>> readTargets(Configuration config) {
        if (!config.hasCategory(CATEGORY)) return Collections.emptyMap();
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (Map.Entry<String, Property> entry : config.getCategory(CATEGORY).entrySet()) {
            result.put(entry.getKey(), readIds(entry.getValue(), entry.getKey()));
        }
        return Collections.unmodifiableMap(result);
    }

    private static List<String> readIds(Property value, String pool) {
        if (value.getType() != Property.Type.STRING || !value.isList()) {
            throw new IllegalArgumentException("Invalid reforge targets for " + pool);
        }
        return Collections.unmodifiableList(Arrays.asList(value.getStringList()));
    }

    public static final class Groups {
        public static final Groups EMPTY = new Groups(null, Collections.emptyMap(), Collections.emptySet());
        public final String active;
        public final Map<String, List<String>> entries;
        public final Set<String> archived;

        public Groups(String active, Map<String, List<String>> entries, Set<String> archived) {
            if (active != null && (!entries.containsKey(active) || archived.contains(active))
                    || !entries.keySet().containsAll(archived)) {
                throw new IllegalArgumentException("Invalid active or archived reforge target group");
            }
            this.active = active;
            Map<String, List<String>> copy = new LinkedHashMap<>();
            entries.forEach((name, ids) -> copy.put(name, Collections.unmodifiableList(new ArrayList<>(ids))));
            this.entries = Collections.unmodifiableMap(copy);
            this.archived = Collections.unmodifiableSet(new LinkedHashSet<>(archived));
        }

        @Override public boolean equals(Object other) {
            if (!(other instanceof Groups)) return false;
            Groups groups = (Groups) other;
            return Objects.equals(active, groups.active) && entries.equals(groups.entries) && archived.equals(groups.archived);
        }

        @Override public int hashCode() {
            return Objects.hash(active, entries, archived);
        }
    }
}
