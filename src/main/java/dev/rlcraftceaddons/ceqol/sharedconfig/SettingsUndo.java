package dev.rlcraftceaddons.ceqol.sharedconfig;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Selects inverse patches with separate approval-time and restart-time guards. */
final class SettingsUndo {
    private SettingsUndo() { }

    static SettingsCodec.Merge undo(SettingsCodec codec, byte[] target, JsonObject original,
            JsonObject applied, JsonObject reviewed, Merger merge) throws IOException {
        JsonObject patch = new JsonObject();
        int skipped = collect(patch, original, applied, codec.capture(target), reviewed);
        SettingsCodec.Merge merged = merge.write(target, patch);
        return new SettingsCodec.Merge(merged.bytes, merged.changes, skipped + merged.skipped);
    }

    @FunctionalInterface
    interface Merger {
        SettingsCodec.Merge write(byte[] target, JsonObject patch) throws IOException;
    }

    private static int collect(JsonObject patch, JsonObject original, JsonObject applied,
            JsonObject current, JsonObject reviewed) {
        int skipped = 0;
        Set<String> keys = new LinkedHashSet<>();
        original.entrySet().forEach(entry -> keys.add(entry.getKey()));
        applied.entrySet().forEach(entry -> keys.add(entry.getKey()));
        for (String key : keys) {
            JsonElement before = original.get(key);
            JsonElement after = applied.get(key);
            if (same(before, after)) continue;
            JsonElement live = current == null ? null : current.get(key);
            JsonElement approved = reviewed == null ? null : reviewed.get(key);
            if (asObject(before) != null && asObject(after) != null) {
                JsonObject fields = new JsonObject();
                skipped += collect(fields, before.getAsJsonObject(), after.getAsJsonObject(),
                        asObject(live), asObject(approved));
                if (fields.size() != 0) patch.add(key, fields);
            } else if (before != null && after != null && unchanged(after, live, approved)) {
                patch.add(key, before);
            } else {
                skipped++;
            }
        }
        return skipped;
    }

    static boolean unchanged(JsonElement after, JsonElement current, JsonElement reviewed) {
        return same(after, current) && same(after, reviewed);
    }

    static boolean same(JsonElement left, JsonElement right) {
        if (left == right) return true;
        if (left == null || right == null) return false;
        if (left.isJsonObject() && right.isJsonObject()) {
            JsonObject first = left.getAsJsonObject();
            JsonObject second = right.getAsJsonObject();
            if (first.size() != second.size()) return false;
            for (Map.Entry<String, JsonElement> entry : first.entrySet()) {
                if (!same(entry.getValue(), second.get(entry.getKey()))) return false;
            }
            return true;
        }
        if (left.isJsonArray() && right.isJsonArray()) {
            JsonArray first = left.getAsJsonArray();
            JsonArray second = right.getAsJsonArray();
            if (first.size() != second.size()) return false;
            for (int index = 0; index < first.size(); index++) {
                if (!same(first.get(index), second.get(index))) return false;
            }
            return true;
        }
        if (isNumber(left) && isNumber(right)) {
            return left.getAsBigDecimal().compareTo(right.getAsBigDecimal()) == 0;
        }
        return left.equals(right);
    }

    private static JsonObject asObject(JsonElement value) {
        return value != null && value.isJsonObject() ? value.getAsJsonObject() : null;
    }

    private static boolean isNumber(JsonElement value) {
        return value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber();
    }
}
