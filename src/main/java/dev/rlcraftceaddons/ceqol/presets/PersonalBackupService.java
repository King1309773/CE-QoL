package dev.rlcraftceaddons.ceqol.presets;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.rlcraftceaddons.ceqol.client.BackupOptions;
import com.google.gson.JsonPrimitive;
import dev.rlcraftceaddons.ceqol.compat.drops.MobDropFavoritesStore;
import dev.rlcraftceaddons.reforgingquality.SavedReforgeTargets;
import dev.rlcraftceaddons.reforgingquality.SavedReforgeTargets.Groups;
import dev.rlcraftceaddons.visualcontrols.binding.BindingEditor;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfile;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfilePlan;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfileStore;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Portable snapshots reuse the respective preset, key profile and target writers. */
public final class PersonalBackupService {
    private static final String DIRECTORY = "personal-backups";
    private static final String UNDO_DIRECTORY = "personal-backup-undo";
    private static final Object RESTORE_LOCK = new Object();
    private static final String FORMAT = "ceqol-personal-backup";
    private static final int VERSION = 5;
    private static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss", Locale.ROOT);
    private final java.io.File directory;
    private final PresetFiles files;
    private final PresetService presets;
    private final BindingEditor bindings;
    private final SavedReforgeTargets targets;
    private final BindingProfileStore profiles;
    private final MobDropFavoritesStore favorites;
    private final Predicate<String> favoriteKnown;

    public enum Group {
        TEMPERATURE, HYDRATION, FISHING, KEYS, TARGETS, PROFILES, FAVORITES, FEATURES, TOOLS, MOBS, SOUNDS, PINS;

        public String key() { return name().toLowerCase(Locale.ROOT); }
    }

    public PersonalBackupService(Path config, PresetService presets, BindingEditor bindings, SavedReforgeTargets targets) {
        this(config, presets, bindings, targets, MobDropFavoritesStore::isKnown);
    }

    PersonalBackupService(Path config, PresetService presets, BindingEditor bindings, SavedReforgeTargets targets,
            Predicate<String> favoriteKnown) {
        this.directory = config.toFile();
        this.files = new PresetFiles(config);
        this.presets = presets;
        this.bindings = bindings;
        this.targets = targets;
        this.profiles = new BindingProfileStore(config);
        this.favorites = new MobDropFavoritesStore(config.resolve(MobDropFavoritesStore.FILE_NAME).toFile());
        this.favoriteKnown = favoriteKnown;
    }

    public Path directory() throws IOException { return files.directory(DIRECTORY); }

    public List<Path> backups() throws IOException { return files.paths(DIRECTORY); }

    public Path exportCurrent() throws IOException {
        String name = "CE QoL " + TIME.format(LocalDateTime.now());
        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT);
        root.addProperty("version", VERSION);
        root.add("settings", presets.capture("Personal backup", "all").getAsJsonObject("settings"));
        root.add("keys", BindingProfileStore.document(bindings.captureProfile("Personal backup")));
        root.add("targets", PersonalTargetLibrary.encode(targets.library()));
        PersonalPortableGroups portable = portableGroups(true, true);
        root.add("profiles", portable.encodeProfiles());
        root.add("favorites", portable.encodeFavorites());
        root.add("options", BackupOptions.capture(directory).encode());
        byte[] bytes = PresetJson.encode(root);
        decode(bytes, name);
        for (int suffix = 0; suffix < 100; suffix++) {
            String filename = suffix == 0 ? name : name + " " + suffix;
            try {
                Path path = files.unusedTarget(DIRECTORY, filename, null);
                PresetFiles.write(path, bytes, false);
                return path;
            } catch (FileAlreadyExistsException collision) {
                // A same-second export gets its own file.
            }
        }
        throw new IOException("No available backup filename");
    }

    public Snapshot read(Path selected) throws IOException {
        Path path = files.exactFile(DIRECTORY, selected);
        if (!path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
            throw new IOException("Personal backups must be JSON files");
        String name = PresetFiles.stem(path);
        PresetJson.name(name);
        return decode(PresetFiles.snapshot(path, MAX_BYTES).bytes, name);
    }

    public ApplyPreview preview(Snapshot snapshot, EnumSet<Group> selected) throws IOException {
        return preview(snapshot, selected, false);
    }

    public ApplyPreview preview(Snapshot snapshot, EnumSet<Group> selected, boolean replaceConflicts)
            throws IOException {
        JsonObject scope = new JsonObject();
        for (Group group : selected) {
            if (snapshot.settings.has(group.key())) scope.add(group.key(), snapshot.settings.get(group.key()));
        }
        PresetService.ApplyPreview preset = scope.size() == 0 ? null
                : presets.previewApply(PresetJson.document(snapshot.name, scope));
        BindingProfilePlan keys = selected.contains(Group.KEYS) ? bindings.previewProfile(snapshot.bindings) : null;
        Map<String, Groups> before = Collections.emptyMap();
        Map<String, Groups> after = before;
        List<TargetConflict> conflicts = new ArrayList<>();
        if (selected.contains(Group.TARGETS)) {
            before = targets.library();
            after = snapshot.legacyTargets == null
                    ? PersonalTargetLibrary.merge(before, snapshot.targets, replaceConflicts, conflicts)
                    : PersonalTargetLibrary.mergeLegacy(before, snapshot.legacyTargets);
        }
        boolean reviewProfiles = selected.contains(Group.PROFILES) && snapshot.portable != null;
        boolean reviewFavorites = selected.contains(Group.FAVORITES) && snapshot.portable != null;
        PersonalPortableGroups beforePortable = portableGroups(reviewProfiles, reviewFavorites);
        List<String> profileConflicts = new ArrayList<>();
        List<String> full = new ArrayList<>();
        PersonalPortableGroups afterPortable = new PersonalPortableGroups(
                reviewProfiles ? PersonalPortableGroups.mergeProfiles(beforePortable.profiles,
                        snapshot.portable.profiles, replaceConflicts, profileConflicts) : beforePortable.profiles,
                reviewFavorites ? PersonalPortableGroups.mergeFavorites(beforePortable.favorites,
                        snapshot.portable.favorites, full) : beforePortable.favorites);
        Map<String, List<String>> missingProfileControls = new LinkedHashMap<>();
        if (reviewProfiles && !snapshot.portable.profiles.isEmpty()) {
            Set<String> installed = bindings.bindingDescriptions();
            snapshot.portable.profiles.forEach((name, profile) -> {
                List<String> missing = new ArrayList<>(profile.bindings().keySet());
                missing.removeAll(installed);
                if (!missing.isEmpty()) missingProfileControls.put(name, Collections.unmodifiableList(missing));
            });
        }
        List<String> missingFavorites = new ArrayList<>();
        if (reviewFavorites) {
            for (String favorite : snapshot.portable.favorites) {
                if (!favoriteKnown.test(favorite)) missingFavorites.add(favorite);
            }
        }
        return new ApplyPreview(this, preset, keys, before, after, conflicts, snapshot.legacyTargets != null,
                beforePortable, afterPortable, profileConflicts, replaceConflicts, missingProfileControls,
                missingFavorites, full, BackupOptions.select(directory, snapshot.options, selected));
    }

    private PersonalPortableGroups portableGroups(boolean readProfiles, boolean readFavorites) throws IOException {
        return new PersonalPortableGroups(readProfiles ? profiles.library() : Collections.emptyMap(),
                readFavorites ? favorites.portableEntries() : Collections.emptyList());
    }

    public void apply(ApplyPreview preview) throws IOException {
        synchronized (RESTORE_LOCK) {
            if (preview.owner != this) throw new StaleBackupException();
            if (preview.changeCount() == 0) return;
            Path file = undoFile();
            execute(preview, null, file, readCheckpoint(file));
        }
    }

    public boolean hasUndo() throws IOException {
        return Files.isRegularFile(undoFile(), LinkOption.NOFOLLOW_LINKS);
    }

    public UndoPreview previewUndo() throws IOException {
        synchronized (RESTORE_LOCK) {
            byte[] original = readCheckpoint(undoFile());
            if (original == null) return null;
            PersonalRestoreCheckpoint checkpoint = PersonalRestoreCheckpoint.decode(original);
            PresetService.ApplyPreview settings = checkpoint.settings == null ? null
                    : presets.previewBackupUndo(checkpoint.settings);
            BindingProfilePlan keys = checkpoint.beforeKeys.bindings().isEmpty() ? null
                    : bindings.previewProfileUndo(checkpoint.beforeKeys, checkpoint.appliedKeys);
            boolean recordedTargets = !checkpoint.appliedTargets.isEmpty() || !checkpoint.beforeTargets.isEmpty();
            Map<String, Groups> before = recordedTargets ? targets.library() : Collections.emptyMap();
            Map<String, Groups> after = PersonalTargetLibrary.undo(before,
                    checkpoint.beforeTargets, checkpoint.appliedTargets, checkpoint.activeOnly);
            boolean recordedProfiles = !checkpoint.beforePortable.profiles.isEmpty()
                    || !checkpoint.appliedPortable.profiles.isEmpty();
            boolean recordedFavorites = !checkpoint.beforePortable.favorites.isEmpty()
                    || !checkpoint.appliedPortable.favorites.isEmpty();
            PersonalPortableGroups live = portableGroups(recordedProfiles, recordedFavorites);
            PersonalPortableGroups undone = PersonalPortableGroups.undo(live,
                    checkpoint.beforePortable, checkpoint.appliedPortable);
            ApplyPreview plan = new ApplyPreview(this, settings, keys, before, after, Collections.emptyList(),
                    checkpoint.activeOnly, live, undone, Collections.emptyList(), false, Collections.emptyMap(),
                    Collections.emptyList(), Collections.emptyList(), BackupOptions.undo(directory, checkpoint.options));
            int recorded = checkpoint.beforeKeys.bindings().size()
                    + PersonalTargetLibrary.changes(checkpoint.beforeTargets, checkpoint.appliedTargets).size()
                    + PersonalPortableGroups.profileChanges(checkpoint.beforePortable, checkpoint.appliedPortable).size()
                    + PersonalPortableGroups.favoriteChanges(checkpoint.beforePortable, checkpoint.appliedPortable).size();
            if (checkpoint.options != null) recorded += checkpoint.options.changes.size();
            if (checkpoint.settings != null) recorded += checkpoint.settings.describe(new PresetSchema()).size();
            return new UndoPreview(plan, recorded - plan.changeCount(), checkpoint, original);
        }
    }

    public void undo(UndoPreview preview) throws IOException {
        synchronized (RESTORE_LOCK) {
            Path file = undoFile();
            if (preview.changes.owner != this || !Arrays.equals(preview.original, readCheckpoint(file))) {
                throw new StaleBackupException();
            }
            if (preview.changes.changeCount() == 0) return;
            execute(preview.changes, preview.checkpoint, file, preview.original);
        }
    }

    private Path undoFile() throws IOException {
        return files.file(UNDO_DIRECTORY, "last");
    }

    private static byte[] readCheckpoint(Path file) throws IOException {
        try {
            return PresetFiles.snapshot(file, PersonalRestoreCheckpoint.MAX_BYTES).bytes;
        } catch (NoSuchFileException absent) {
            return null;
        }
    }

    private void execute(ApplyPreview preview, PersonalRestoreCheckpoint undo, Path file, byte[] original)
            throws IOException {
        byte[] savedCheckpoint = undo == null ? PersonalRestoreCheckpoint.capture(preview).encode() : null;
        boolean appliedKeys = false;
        boolean appliedTargets = false;
        boolean appliedProfiles = false;
        boolean appliedFavorites = false;
        boolean appliedOptions = false;
        boolean checkpointChanged = false;
        try {
            if (preview.bindings != null && (undo != null || !preview.bindings.changes.isEmpty())) {
                if (!bindings.applyProfile(preview.bindings)) throw new StaleBackupException();
                appliedKeys = !preview.bindings.changes.isEmpty();
            }
            if (!preview.targets.isEmpty() || undo != null
                    && (!undo.beforeTargets.isEmpty() || !undo.appliedTargets.isEmpty())) {
                if (!targets.replaceLibrary(preview.beforeTargets, preview.afterTargets)) throw new StaleBackupException();
                appliedTargets = !preview.targets.isEmpty();
            }
            if (!preview.profileChanges.isEmpty() || undo != null
                    && (!undo.beforePortable.profiles.isEmpty() || !undo.appliedPortable.profiles.isEmpty())) {
                if (!profiles.replaceLibrary(preview.beforePortable.profiles, preview.afterPortable.profiles)) {
                    throw new StaleBackupException();
                }
                appliedProfiles = !preview.profileChanges.isEmpty();
            }
            if (!preview.favoriteChanges.isEmpty() || undo != null
                    && (!undo.beforePortable.favorites.isEmpty() || !undo.appliedPortable.favorites.isEmpty())) {
                if (!favorites.replacePortableEntries(preview.beforePortable.favorites, preview.afterPortable.favorites)) {
                    throw new StaleBackupException();
                }
                appliedFavorites = !preview.favoriteChanges.isEmpty();
            }
            if (preview.options != null) {
                preview.options.apply(directory, false);
                appliedOptions = true;
            }
            if (!Arrays.equals(original, readCheckpoint(file))) throw new StaleBackupException();
            if (undo == null) {
                PresetFiles.write(file, savedCheckpoint, true);
            } else {
                Files.delete(file);
            }
            checkpointChanged = true;
            if (preview.settings != null) {
                boolean applied = undo == null ? preview.settings.changes().isEmpty() || presets.applyConfirmed(preview.settings)
                        : presets.undoBackupSettings(undo.settings, preview.settings);
                if (!applied) throw new StaleBackupException();
            }
        } catch (IOException | RuntimeException problem) {
            IOException failure = problem instanceof IOException ? (IOException) problem
                    : new IOException("Could not apply personal backup", problem);
            if (checkpointChanged) {
                try {
                    if (!Arrays.equals(savedCheckpoint, readCheckpoint(file))) {
                        throw new IOException("Personal restore checkpoint changed during recovery");
                    }
                    if (original == null) Files.deleteIfExists(file);
                    else PresetFiles.write(file, original, true);
                } catch (IOException | RuntimeException rollback) {
                    failure.addSuppressed(rollback);
                }
            }
            if (appliedOptions) {
                try { preview.options.apply(directory, true); }
                catch (IOException | RuntimeException rollback) { failure.addSuppressed(rollback); }
            }
            if (appliedFavorites) {
                try {
                    if (!favorites.replacePortableEntries(preview.afterPortable.favorites, preview.beforePortable.favorites)) {
                        throw new IOException("Favorites changed during recovery");
                    }
                } catch (IOException | RuntimeException rollback) {
                    failure.addSuppressed(rollback);
                }
            }
            if (appliedProfiles) {
                try {
                    if (!profiles.replaceLibrary(preview.afterPortable.profiles, preview.beforePortable.profiles)) {
                        throw new IOException("Key profiles changed during recovery");
                    }
                } catch (IOException | RuntimeException rollback) {
                    failure.addSuppressed(rollback);
                }
            }
            if (appliedTargets) {
                try {
                    if (!targets.replaceLibrary(preview.afterTargets, preview.beforeTargets)) {
                        throw new IOException("Reforge targets changed during recovery");
                    }
                } catch (IOException | RuntimeException rollback) {
                    failure.addSuppressed(rollback);
                }
            }
            if (appliedKeys) {
                try {
                    if (!bindings.undo()) throw new IOException("Bindings changed during recovery");
                } catch (RuntimeException | IOException rollback) {
                    failure.addSuppressed(rollback);
                }
            }
            throw failure;
        }
    }

    private static Snapshot decode(byte[] bytes, String name) throws IOException {
        JsonObject root = PresetJson.decodeObject(bytes, 6, MAX_BYTES);
        try {
            JsonPrimitive version = root.getAsJsonPrimitive("version");
            if (!root.getAsJsonPrimitive("format").isString()
                    || !FORMAT.equals(root.get("format").getAsString())
                    || !version.isNumber()) {
                throw new IOException("Unsupported personal backup");
            }
            int versionNumber = version.getAsBigDecimal().intValueExact();
            if (versionNumber < 1 || versionNumber > VERSION || root.size() != (versionNumber >= 4 ? 8 : versionNumber == 3 ? 7 : 5)) {
                throw new IOException("Unsupported personal backup");
            }
            JsonObject settings = root.getAsJsonObject("settings");
            if (settings.size() != PresetSchema.GROUPS.size()) throw new IOException("Incomplete personal backup");
            new PresetSchema().validate(settings);
            BindingProfile profile = BindingProfileStore.decode(PresetJson.encode(root.getAsJsonObject("keys")));
            JsonObject savedTargets = root.getAsJsonObject("targets");
            if (versionNumber == 1) return new Snapshot(name, settings, profile, null, decodeTargets(savedTargets), null, null);
            PersonalPortableGroups portable = versionNumber < 3 ? null : PersonalPortableGroups.decode(
                    root.getAsJsonObject("profiles"), root.getAsJsonObject("favorites"));
            return new Snapshot(name, settings, profile, PersonalTargetLibrary.decode(savedTargets), null, portable,
                    versionNumber >= 4 ? BackupOptions.decode(root.getAsJsonObject("options"),versionNumber == 4) : null);
        } catch (RuntimeException malformed) {
            throw new IOException("Invalid personal backup", malformed);
        }
    }

    static Map<String, List<String>> decodeTargets(JsonObject targets) throws IOException {
        if (targets.size() > 256) throw new IOException("Too many reforge pools");
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : targets.entrySet()) {
            requireIdentifier(entry.getKey());
            result.put(entry.getKey(), decodeTargetIds(entry.getValue().getAsJsonObject()));
        }
        return Collections.unmodifiableMap(result);
    }

    static List<String> decodeTargetIds(JsonObject values) throws IOException {
        if (values.size() > 1024) throw new IOException("Too many reforge targets");
        List<String> result = new ArrayList<>();
        for (Map.Entry<String, JsonElement> target : values.entrySet()) {
            requireIdentifier(target.getKey());
            JsonPrimitive flag = target.getValue().getAsJsonPrimitive();
            if (!flag.isBoolean() || !flag.getAsBoolean()) throw new IOException("Invalid reforge target");
            result.add(target.getKey());
        }
        return Collections.unmodifiableList(result);
    }

    static void requireIdentifier(String id) throws IOException {
        if (id.isEmpty() || id.length() > 256 || !id.equals(id.trim())
                || id.codePoints().anyMatch(c -> Character.isISOControl(c)
                        || c >= Character.MIN_SURROGATE && c <= Character.MAX_SURROGATE)) {
            throw new IOException("Invalid reforge identifier");
        }
    }

    public static final class Snapshot {
        public final String name;
        private final JsonObject settings;
        private final BindingProfile bindings;
        private final Map<String, Groups> targets;
        private final Map<String, List<String>> legacyTargets;
        private final PersonalPortableGroups portable;
        private final BackupOptions options;

        private Snapshot(String name, JsonObject settings, BindingProfile bindings, Map<String, Groups> targets,
                Map<String, List<String>> legacyTargets, PersonalPortableGroups portable, BackupOptions options) {
            this.options = options;
            this.name = name;
            this.settings = settings;
            this.bindings = bindings;
            this.targets = targets;
            this.legacyTargets = legacyTargets;
            this.portable = portable;
        }

        public EnumSet<Group> groups() {
            EnumSet<Group> present = EnumSet.allOf(Group.class);
            if (options == null) present.removeAll(EnumSet.range(Group.FEATURES, Group.PINS));
            if (portable == null) present.removeAll(EnumSet.of(Group.PROFILES, Group.FAVORITES));
            return present;
        }
    }

    public static final class ApplyPreview {
        public final BackupOptions.Plan options;
        public final PresetService.ApplyPreview settings;
        public final BindingProfilePlan bindings;
        public final List<TargetChange> targets;
        public final List<TargetConflict> targetConflicts;
        public final List<ProfileChange> profileChanges;
        public final List<FavoriteChange> favoriteChanges;
        public final List<String> profileConflicts, missingFavorites, fullFavorites;
        public final Map<String, List<String>> missingProfileControls;
        public final boolean replaceConflicts;
        private final PersonalBackupService owner;
        final Map<String, Groups> beforeTargets, afterTargets;
        final boolean legacyTargets;
        final PersonalPortableGroups beforePortable, afterPortable;

        private ApplyPreview(PersonalBackupService owner, PresetService.ApplyPreview settings, BindingProfilePlan bindings,
                Map<String, Groups> beforeTargets, Map<String, Groups> afterTargets, List<TargetConflict> conflicts,
                boolean legacyTargets, PersonalPortableGroups beforePortable, PersonalPortableGroups afterPortable,
                List<String> profileConflicts, boolean replaceConflicts, Map<String, List<String>> missingProfileControls,
                List<String> missingFavorites, List<String> fullFavorites, BackupOptions.Plan options) {
            this.options = options;
            this.owner = owner;
            this.settings = settings;
            this.bindings = bindings;
            this.targets = Collections.unmodifiableList(PersonalTargetLibrary.changes(beforeTargets, afterTargets));
            this.targetConflicts = Collections.unmodifiableList(conflicts);
            this.beforeTargets = beforeTargets;
            this.afterTargets = afterTargets;
            this.legacyTargets = legacyTargets;
            this.beforePortable = beforePortable;
            this.afterPortable = afterPortable;
            this.profileChanges = Collections.unmodifiableList(PersonalPortableGroups.profileChanges(beforePortable, afterPortable));
            this.favoriteChanges = Collections.unmodifiableList(PersonalPortableGroups.favoriteChanges(beforePortable, afterPortable));
            this.profileConflicts = Collections.unmodifiableList(profileConflicts);
            this.replaceConflicts = replaceConflicts;
            this.missingProfileControls = Collections.unmodifiableMap(missingProfileControls);
            this.missingFavorites = Collections.unmodifiableList(missingFavorites);
            this.fullFavorites = Collections.unmodifiableList(fullFavorites);
        }

        public int changeCount() {
            return (settings == null ? 0 : settings.changes().size())
                    + (bindings == null ? 0 : bindings.changes.size()) + targets.size()
                    + profileChanges.size() + favoriteChanges.size() + (options == null ? 0 : options.changes.size());
        }
    }

    public static final class UndoPreview {
        public final ApplyPreview changes;
        public final int skippedCount;
        private final PersonalRestoreCheckpoint checkpoint;
        private final byte[] original;

        private UndoPreview(ApplyPreview changes, int skippedCount, PersonalRestoreCheckpoint checkpoint, byte[] original) {
            this.changes = changes;
            this.skippedCount = skippedCount;
            this.checkpoint = checkpoint;
            this.original = original;
        }
    }

    public static final class TargetChange {
        public final String pool, name, beforeActive, afterActive;
        public final List<String> before, after;
        public final boolean beforeArchived, afterArchived;

        static TargetChange group(String pool, String name, Groups before, Groups after) {
            return new TargetChange(pool, name, before.entries.get(name), after.entries.get(name),
                    before.archived.contains(name), after.archived.contains(name), null, null);
        }

        static TargetChange active(String pool, String before, String after) {
            return new TargetChange(pool, null, null, null, false, false, before, after);
        }

        private TargetChange(String pool, String name, List<String> before, List<String> after,
                boolean beforeArchived, boolean afterArchived, String beforeActive, String afterActive) {
            this.pool = pool;
            this.name = name;
            this.before = before;
            this.after = after;
            this.beforeArchived = beforeArchived;
            this.afterArchived = afterArchived;
            this.beforeActive = beforeActive;
            this.afterActive = afterActive;
        }
    }

    public static final class TargetConflict {
        public final String pool, name;
        public final boolean replaced;

        TargetConflict(String pool, String name, boolean replaced) {
            this.pool = pool;
            this.name = name;
            this.replaced = replaced;
        }
    }

    public static final class ProfileChange {
        public final String name;
        public final BindingProfile before, after;

        ProfileChange(String name, BindingProfile before, BindingProfile after) {
            this.name = name;
            this.before = before;
            this.after = after;
        }
    }

    public static final class FavoriteChange {
        public final String identifier;
        public final boolean added;

        FavoriteChange(String identifier, boolean added) {
            this.identifier = identifier;
            this.added = added;
        }
    }

    public static final class StaleBackupException extends IOException {
        public StaleBackupException() { super("Settings changed after the backup was reviewed"); }
    }
}
