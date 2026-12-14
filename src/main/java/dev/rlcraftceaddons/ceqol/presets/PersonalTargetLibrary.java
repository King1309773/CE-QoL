package dev.rlcraftceaddons.ceqol.presets;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.TargetChange;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.TargetConflict;
import dev.rlcraftceaddons.reforgingquality.SavedReforgeTargets;
import dev.rlcraftceaddons.reforgingquality.SavedReforgeTargets.Groups;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Portable groups merge by name. Undo considers each changed group independently. */
final class PersonalTargetLibrary {
    private PersonalTargetLibrary() { }

    static JsonObject encode(Map<String, Groups> library) {
        JsonObject result = new JsonObject();
        library.forEach((pool, saved) -> {
            JsonObject document = new JsonObject();
            JsonObject groups = new JsonObject();
            saved.entries.forEach((name, ids) -> {
                JsonObject group = new JsonObject();
                group.addProperty("archived", saved.archived.contains(name));
                JsonObject qualities = new JsonObject();
                for (String id : ids) qualities.addProperty(id, true);
                group.add("targets", qualities);
                groups.add(name, group);
            });
            if (saved.active != null) document.addProperty("active", saved.active);
            document.add("groups", groups);
            result.add(pool, document);
        });
        return result;
    }

    static Map<String, Groups> decode(JsonObject library) throws IOException {
        Map<String, Groups> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> pool : library.entrySet()) {
            PersonalBackupService.requireIdentifier(pool.getKey());
            JsonObject document = pool.getValue().getAsJsonObject();
            String active = null;
            if (document.has("active")) {
                JsonPrimitive value = document.getAsJsonPrimitive("active");
                if (!value.isString()) throw new IOException("Invalid active reforge group");
                active = value.getAsString();
            }
            JsonObject groups = document.getAsJsonObject("groups");
            if (document.size() != (active == null ? 1 : 2)) {
                throw new IOException("Invalid reforge group library");
            }
            Map<String, List<String>> entries = new LinkedHashMap<>();
            Set<String> archived = new LinkedHashSet<>();
            for (Map.Entry<String, JsonElement> group : groups.entrySet()) {
                String name = group.getKey();
                JsonObject value = group.getValue().getAsJsonObject();
                JsonPrimitive flag = value.getAsJsonPrimitive("archived");
                if (!name.isEmpty() && !SavedReforgeTargets.validName(name) || value.size() != 2 || !flag.isBoolean()) {
                    throw new IOException("Invalid reforge target group");
                }
                entries.put(name, PersonalBackupService.decodeTargetIds(value.getAsJsonObject("targets")));
                if (flag.getAsBoolean()) archived.add(name);
            }
            if (!entries.isEmpty() || active != null) result.put(pool.getKey(), new Groups(active, entries, archived));
        }
        return Collections.unmodifiableMap(result);
    }

    static Groups activeOnly(String name, List<String> ids) {
        return new Groups(name, Collections.singletonMap(name, ids), Collections.emptySet());
    }

    static Map<String, Groups> merge(Map<String, Groups> local, Map<String, Groups> backup, boolean replace,
            List<TargetConflict> conflicts) {
        Map<String, Groups> result = new LinkedHashMap<>(local);
        backup.forEach((pool, saved) -> {
            Groups before = local.getOrDefault(pool, Groups.EMPTY);
            Map<String, List<String>> entries = new LinkedHashMap<>(before.entries);
            Set<String> archived = new LinkedHashSet<>(before.archived);
            String active = saved.active;
            for (String name : saved.entries.keySet()) {
                if (before.entries.containsKey(name) && !sameEntry(before, saved, name)) {
                    conflicts.add(new TargetConflict(pool, name, replace));
                    if (!replace) {
                        if (name.equals(active)) active = before.active;
                        continue;
                    }
                }
                copyEntry(entries, archived, saved, name);
            }
            result.put(pool, new Groups(active, entries, archived));
        });
        return result;
    }

    static Map<String, Groups> mergeLegacy(Map<String, Groups> local, Map<String, List<String>> backup) {
        Map<String, Groups> result = new LinkedHashMap<>(local);
        backup.forEach((pool, ids) -> {
            Groups before = local.getOrDefault(pool, Groups.EMPTY);
            String active = before.active;
            if (active == null && before.archived.contains("")) {
                // The old format has no names. Leave an archived default untouched.
                return;
            }
            if (active == null) active = "";
            if (new LinkedHashSet<>(before.entries.getOrDefault(active, Collections.emptyList()))
                    .equals(new LinkedHashSet<>(ids))) return;
            Map<String, List<String>> entries = new LinkedHashMap<>(before.entries);
            entries.put(active, ids);
            result.put(pool, new Groups(active, entries, before.archived));
        });
        return result;
    }

    static Map<String, Groups> undo(Map<String, Groups> live, Map<String, Groups> before, Map<String, Groups> applied,
            boolean activeOnly) {
        Map<String, Groups> result = new LinkedHashMap<>(live);
        for (String pool : names(before.keySet(), applied.keySet())) {
            Groups current = live.getOrDefault(pool, Groups.EMPTY);
            Groups previous = before.getOrDefault(pool, Groups.EMPTY);
            Groups restored = applied.getOrDefault(pool, Groups.EMPTY);
            if (activeOnly && !Objects.equals(current.active, restored.active)) continue;
            Map<String, List<String>> entries = new LinkedHashMap<>(current.entries);
            Set<String> archived = new LinkedHashSet<>(current.archived);
            String active = current.active;
            if (!Objects.equals(previous.active, restored.active) && Objects.equals(active, restored.active)
                    && (active == null || sameEntry(current, restored, active))) {
                String undoActive = previous.active;
                if (undoActive == null || usable(current, undoActive)
                        || usable(previous, undoActive) && sameEntry(current, restored, undoActive)) active = undoActive;
            }
            for (String name : names(previous.entries.keySet(), restored.entries.keySet())) {
                if (sameEntry(previous, restored, name) || !sameEntry(current, restored, name)) continue;
                if (name.equals(active) && !usable(previous, name)) continue;
                copyEntry(entries, archived, previous, name);
            }
            if (entries.isEmpty()) result.remove(pool);
            else result.put(pool, new Groups(active, entries, archived));
        }
        return result;
    }

    static List<TargetChange> changes(Map<String, Groups> before, Map<String, Groups> after) {
        List<TargetChange> changes = new ArrayList<>();
        for (String pool : names(before.keySet(), after.keySet())) {
            Groups old = before.getOrDefault(pool, Groups.EMPTY);
            Groups next = after.getOrDefault(pool, Groups.EMPTY);
            for (String name : names(old.entries.keySet(), next.entries.keySet())) {
                if (!sameEntry(old, next, name)) changes.add(TargetChange.group(pool, name, old, next));
            }
            if (!Objects.equals(old.active, next.active)) changes.add(TargetChange.active(pool, old.active, next.active));
        }
        return changes;
    }

    private static boolean usable(Groups group, String name) {
        return group.entries.containsKey(name) && !group.archived.contains(name);
    }

    private static boolean sameEntry(Groups first, Groups second, String name) {
        return Objects.equals(first.entries.get(name), second.entries.get(name))
                && first.archived.contains(name) == second.archived.contains(name);
    }

    private static void copyEntry(Map<String, List<String>> entries, Set<String> archived, Groups source, String name) {
        if (source.entries.containsKey(name)) entries.put(name, source.entries.get(name));
        else entries.remove(name);
        if (source.archived.contains(name)) archived.add(name);
        else archived.remove(name);
    }

    private static Set<String> names(Set<String> first, Set<String> second) {
        Set<String> result = new LinkedHashSet<>(first);
        result.addAll(second);
        return result;
    }
}
