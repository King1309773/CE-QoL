package dev.rlcraftceaddons.ceqol.presets;

import com.google.gson.JsonObject;
import dev.rlcraftceaddons.ceqol.client.BackupOptions;
import com.google.gson.JsonPrimitive;
import dev.rlcraftceaddons.reforgingquality.SavedReforgeTargets.Groups;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfile;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfilePlan;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfileStore;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The last successful restore, reduced to the values it actually changed. */
final class PersonalRestoreCheckpoint {
    static final int MAX_BYTES = 4 * 1024 * 1024;
    private static final String FORMAT = "ceqol-personal-restore-undo";

    final BackupOptions.Plan options;
    final PresetUndo settings;
    final BindingProfile beforeKeys, appliedKeys;
    final Map<String, Groups> beforeTargets, appliedTargets;
    final PersonalPortableGroups beforePortable, appliedPortable;
    final boolean activeOnly;

    private PersonalRestoreCheckpoint(PresetUndo settings, BindingProfile beforeKeys, BindingProfile appliedKeys,
            Map<String, Groups> beforeTargets, Map<String, Groups> appliedTargets, boolean activeOnly,
            PersonalPortableGroups beforePortable, PersonalPortableGroups appliedPortable, BackupOptions.Plan options) {
        this.options = options;
        this.settings = settings;
        this.beforeKeys = beforeKeys;
        this.appliedKeys = appliedKeys;
        this.beforeTargets = beforeTargets;
        this.appliedTargets = appliedTargets;
        this.activeOnly = activeOnly;
        this.beforePortable = beforePortable;
        this.appliedPortable = appliedPortable;
    }

    static PersonalRestoreCheckpoint capture(PersonalBackupService.ApplyPreview preview) {
        PresetUndo settings = preview.settings == null || preview.settings.changes().isEmpty()
                ? null : preview.settings.checkpoint();
        Map<String, BindingProfile.Value> beforeKeys = new LinkedHashMap<>();
        Map<String, BindingProfile.Value> appliedKeys = new LinkedHashMap<>();
        if (preview.bindings != null) {
            for (BindingProfilePlan.Change change : preview.bindings.changes) {
                if (change.previousCode < BindingProfile.Value.MIN_KEY_CODE
                        || change.previousCode > BindingProfile.Value.MAX_KEY_CODE || change.previousModifier == null) continue;
                beforeKeys.put(change.id, new BindingProfile.Value(change.previousCode, change.previousModifier));
                appliedKeys.put(change.id, new BindingProfile.Value(change.nextCode, change.nextModifier));
            }
        }
        Set<String> changedPools = new LinkedHashSet<>();
        for (PersonalBackupService.TargetChange change : preview.targets) {
            changedPools.add(change.pool);
        }
        Map<String, Groups> beforeTargets = new LinkedHashMap<>();
        Map<String, Groups> appliedTargets = new LinkedHashMap<>();
        for (String pool : changedPools) {
            if (preview.beforeTargets.containsKey(pool)) beforeTargets.put(pool, preview.beforeTargets.get(pool));
            if (preview.afterTargets.containsKey(pool)) appliedTargets.put(pool, preview.afterTargets.get(pool));
        }
        Map<String, BindingProfile> beforeProfiles = new LinkedHashMap<>();
        Map<String, BindingProfile> appliedProfiles = new LinkedHashMap<>();
        for (PersonalBackupService.ProfileChange change : preview.profileChanges) {
            if (change.before != null) beforeProfiles.put(change.name, change.before);
            if (change.after != null) appliedProfiles.put(change.name, change.after);
        }
        List<String> beforeFavorites = new ArrayList<>();
        List<String> appliedFavorites = new ArrayList<>();
        for (PersonalBackupService.FavoriteChange change : preview.favoriteChanges) {
            (change.added ? appliedFavorites : beforeFavorites).add(change.identifier);
        }
        return new PersonalRestoreCheckpoint(settings, new BindingProfile("Before restore", beforeKeys),
                new BindingProfile("After restore", appliedKeys), beforeTargets, appliedTargets, preview.legacyTargets,
                new PersonalPortableGroups(beforeProfiles, beforeFavorites),
                new PersonalPortableGroups(appliedProfiles, appliedFavorites),
                preview.options == null || preview.options.changes.isEmpty() ? null : preview.options);
    }

    byte[] encode() throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT);
        root.addProperty("version", options == null ? 3 : PersonalBackupService.VERSION);
        if (options != null) {
            root.add("options_before", options.before.encode());
            root.add("options_after", options.after.encode());
        }
        if (settings != null) root.add("settings", settings.document());
        root.add("keys_before", BindingProfileStore.document(beforeKeys));
        root.add("keys_after", BindingProfileStore.document(appliedKeys));
        root.add("targets_before", PersonalTargetLibrary.encode(beforeTargets));
        root.add("targets_after", PersonalTargetLibrary.encode(appliedTargets));
        root.addProperty("active_only", activeOnly);
        root.add("profiles_before", beforePortable.encodeProfiles());
        root.add("profiles_after", appliedPortable.encodeProfiles());
        root.add("favorites_before", beforePortable.encodeFavorites());
        root.add("favorites_after", appliedPortable.encodeFavorites());
        byte[] bytes = PresetJson.encode(root);
        if (bytes.length > MAX_BYTES) throw new IOException("Personal restore undo checkpoint is too large");
        return bytes;
    }

    static PersonalRestoreCheckpoint decode(byte[] bytes) throws IOException {
        JsonObject root = PresetJson.decodeObject(bytes, 6, MAX_BYTES);
        try {
            JsonPrimitive version = root.getAsJsonPrimitive("version");
            if (!new JsonPrimitive(FORMAT).equals(root.get("format"))
                    || !version.isNumber()) {
                throw new IOException("Unsupported personal restore undo checkpoint");
            }
            int versionNumber = version.getAsBigDecimal().intValueExact();
            int fields = (root.has("settings") ? 8 : 7) + (versionNumber >= 4 ? 6 : versionNumber == 3 ? 4 : 0);
            if (versionNumber < 1 || versionNumber > PersonalBackupService.VERSION || root.size() != fields) {
                throw new IOException("Unsupported personal restore undo checkpoint");
            }
            PresetUndo settings = root.has("settings")
                    ? PresetUndo.read(root.getAsJsonObject("settings"), new PresetSchema()) : null;
            BindingProfile beforeKeys = BindingProfileStore.decode(PresetJson.encode(root.getAsJsonObject("keys_before")));
            BindingProfile appliedKeys = BindingProfileStore.decode(PresetJson.encode(root.getAsJsonObject("keys_after")));
            if (settings != null && settings.isHudLayout()
                    || !beforeKeys.bindings().keySet().equals(appliedKeys.bindings().keySet())) {
                throw new IOException("Invalid personal restore undo checkpoint values");
            }
            if (versionNumber == 1) return decodeLegacy(root, settings, beforeKeys, appliedKeys);
            if (!root.getAsJsonPrimitive("active_only").isBoolean()) {
                throw new IOException("Unsupported personal restore undo checkpoint");
            }
            Map<String, Groups> beforeTargets = PersonalTargetLibrary.decode(root.getAsJsonObject("targets_before"));
            Map<String, Groups> appliedTargets = PersonalTargetLibrary.decode(root.getAsJsonObject("targets_after"));
            PersonalPortableGroups beforePortable = versionNumber < 3 ? PersonalPortableGroups.EMPTY
                    : PersonalPortableGroups.decode(root.getAsJsonObject("profiles_before"),
                            root.getAsJsonObject("favorites_before"));
            PersonalPortableGroups appliedPortable = versionNumber < 3 ? PersonalPortableGroups.EMPTY
                    : PersonalPortableGroups.decode(root.getAsJsonObject("profiles_after"),
                            root.getAsJsonObject("favorites_after"));
            return new PersonalRestoreCheckpoint(settings, beforeKeys, appliedKeys, beforeTargets, appliedTargets,
                    root.get("active_only").getAsBoolean(), beforePortable, appliedPortable,
                    versionNumber < 4 ? null : BackupOptions.recorded(root.getAsJsonObject("options_before"),
                            root.getAsJsonObject("options_after"),versionNumber));
        } catch (RuntimeException malformed) {
            throw new IOException("Malformed personal restore undo checkpoint", malformed);
        }
    }

    private static PersonalRestoreCheckpoint decodeLegacy(JsonObject root, PresetUndo settings,
            BindingProfile beforeKeys, BindingProfile appliedKeys) throws IOException {
        Map<String, List<String>> old = PersonalBackupService.decodeTargets(root.getAsJsonObject("targets_before"));
        Map<String, List<String>> next = PersonalBackupService.decodeTargets(root.getAsJsonObject("targets_after"));
        JsonObject names = root.getAsJsonObject("target_groups");
        if (!next.keySet().containsAll(old.keySet()) || names.size() != next.size()) {
            throw new IOException("Invalid personal restore undo checkpoint values");
        }
        Map<String, Groups> before = new LinkedHashMap<>();
        Map<String, Groups> applied = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : next.entrySet()) {
            String pool = entry.getKey();
            JsonPrimitive value = names.getAsJsonPrimitive(pool);
            if (!value.isString()) throw new IOException("Invalid target group in restore checkpoint");
            String name = value.getAsString();
            if (!name.isEmpty()) PersonalBackupService.requireIdentifier(name);
            if (old.containsKey(pool)) before.put(pool, PersonalTargetLibrary.activeOnly(name, old.get(pool)));
            applied.put(pool, PersonalTargetLibrary.activeOnly(name, entry.getValue()));
        }
        return new PersonalRestoreCheckpoint(settings, beforeKeys, appliedKeys, before, applied, true,
                PersonalPortableGroups.EMPTY, PersonalPortableGroups.EMPTY, null);
    }
}
