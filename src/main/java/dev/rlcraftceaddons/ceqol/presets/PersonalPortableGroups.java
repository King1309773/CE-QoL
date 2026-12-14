package dev.rlcraftceaddons.ceqol.presets;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.rlcraftceaddons.ceqol.compat.drops.MobDropFavoritesStore;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.FavoriteChange;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.ProfileChange;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfile;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfileStore;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/** Portable favorites and named controls, independent of the current live bindings. */
final class PersonalPortableGroups {
    static final PersonalPortableGroups EMPTY = new PersonalPortableGroups(Collections.emptyMap(), Collections.emptyList());

    final Map<String, BindingProfile> profiles;
    final List<String> favorites;

    PersonalPortableGroups(Map<String, BindingProfile> profiles, List<String> favorites) {
        this.profiles = Collections.unmodifiableMap(new LinkedHashMap<>(profiles));
        this.favorites = Collections.unmodifiableList(new ArrayList<>(favorites));
    }

    static Map<String, BindingProfile> mergeProfiles(Map<String, BindingProfile> local,
            Map<String, BindingProfile> incoming, boolean replace, List<String> conflicts) {
        Map<String, BindingProfile> result = new LinkedHashMap<>(local);
        Map<String, String> names = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (String name : local.keySet()) names.put(name, name);
        for (BindingProfile profile : incoming.values()) {
            String existing = names.get(profile.name());
            if (existing == null) {
                result.put(profile.name(), profile);
            } else if (!local.get(existing).bindings().equals(profile.bindings())) {
                conflicts.add(existing);
                if (replace) result.put(existing, new BindingProfile(existing, profile.bindings()));
            }
        }
        return result;
    }

    static List<String> mergeFavorites(List<String> local, List<String> incoming, List<String> full) {
        Set<String> result = new LinkedHashSet<>(local);
        for (String favorite : incoming) {
            if (result.contains(favorite)) continue;
            if (result.size() < MobDropFavoritesStore.LIMIT) result.add(favorite);
            else full.add(favorite);
        }
        return new ArrayList<>(result);
    }

    static PersonalPortableGroups undo(PersonalPortableGroups live, PersonalPortableGroups before,
            PersonalPortableGroups applied) {
        Map<String, BindingProfile> profiles = new LinkedHashMap<>(live.profiles);
        for (String name : union(before.profiles.keySet(), applied.profiles.keySet())) {
            BindingProfile old = before.profiles.get(name);
            BindingProfile changed = applied.profiles.get(name);
            BindingProfile current = profiles.get(name);
            if (Objects.equals(old, changed)) continue;
            if (Objects.equals(current, changed)) {
                if (old == null) profiles.remove(name);
                else profiles.put(name, old);
            } else if (current != null && old != null && changed != null) {
                Map<String, BindingProfile.Value> values = new LinkedHashMap<>(current.bindings());
                for (String id : union(old.bindings().keySet(), changed.bindings().keySet())) {
                    BindingProfile.Value original = old.bindings().get(id);
                    BindingProfile.Value updated = changed.bindings().get(id);
                    if (!Objects.equals(original, updated) && Objects.equals(values.get(id), updated)) {
                        if (original == null) values.remove(id);
                        else values.put(id, original);
                    }
                }
                if (values.size() > BindingProfile.MAX_BINDINGS) continue;
                BindingProfile merged = new BindingProfile(name, values);
                if (BindingProfileStore.fits(merged)) profiles.put(name, merged);
            }
        }
        List<String> favorites = new ArrayList<>(live.favorites);
        favorites.removeIf(favorite -> applied.favorites.contains(favorite) && !before.favorites.contains(favorite));
        for (String favorite : before.favorites) {
            if (!applied.favorites.contains(favorite) && !favorites.contains(favorite)
                    && favorites.size() < MobDropFavoritesStore.LIMIT) favorites.add(favorite);
        }
        return new PersonalPortableGroups(profiles, favorites);
    }

    static List<ProfileChange> profileChanges(PersonalPortableGroups before, PersonalPortableGroups after) {
        List<ProfileChange> changes = new ArrayList<>();
        for (String name : union(before.profiles.keySet(), after.profiles.keySet())) {
            BindingProfile original = before.profiles.get(name);
            BindingProfile applied = after.profiles.get(name);
            if (!Objects.equals(original, applied)) changes.add(new ProfileChange(name, original, applied));
        }
        return changes;
    }

    static List<FavoriteChange> favoriteChanges(PersonalPortableGroups before, PersonalPortableGroups after) {
        List<FavoriteChange> changes = new ArrayList<>();
        for (String favorite : before.favorites) {
            if (!after.favorites.contains(favorite)) changes.add(new FavoriteChange(favorite, false));
        }
        for (String favorite : after.favorites) {
            if (!before.favorites.contains(favorite)) changes.add(new FavoriteChange(favorite, true));
        }
        return changes;
    }

    private static Set<String> union(Set<String> first, Set<String> second) {
        Set<String> names = new LinkedHashSet<>(first);
        names.addAll(second);
        return names;
    }

    JsonObject encodeProfiles() {
        JsonObject result = new JsonObject();
        profiles.forEach((name, profile) -> result.add(name, BindingProfileStore.document(profile)));
        return result;
    }

    JsonObject encodeFavorites() {
        JsonObject result = new JsonObject();
        favorites.forEach(favorite -> result.addProperty(favorite, true));
        return result;
    }

    static PersonalPortableGroups decode(JsonObject profiles, JsonObject favorites) throws IOException {
        Map<String, BindingProfile> library = new LinkedHashMap<>();
        Map<String, String> names = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Map.Entry<String, JsonElement> entry : profiles.entrySet()) {
            String name = entry.getKey();
            BindingProfile profile = BindingProfileStore.decode(PresetJson.encode(entry.getValue().getAsJsonObject()));
            if (!name.equals(profile.name()) || names.put(name, name) != null) {
                throw new IOException("Invalid or duplicate named key profile");
            }
            library.put(name, profile);
        }
        if (favorites.size() > MobDropFavoritesStore.LIMIT) throw new IOException("Too many favorites");
        List<String> saved = new ArrayList<>();
        for (Map.Entry<String, JsonElement> item : favorites.entrySet()) {
            if (!item.getValue().getAsJsonPrimitive().isBoolean() || !item.getValue().getAsBoolean()) {
                throw new IOException("Invalid favorite entry");
            }
            MobDropFavoritesStore.validatePortableEntry(item.getKey());
            saved.add(item.getKey());
        }
        return new PersonalPortableGroups(library, saved);
    }
}
