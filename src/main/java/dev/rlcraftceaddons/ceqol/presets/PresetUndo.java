package dev.rlcraftceaddons.ceqol.presets;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.rlcraftceaddons.sdtemperaturehud.config.HudConfigNormalizer;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Internal before/after checkpoint for a single settings operation. */
final class PresetUndo {
    private static final String HUD_FORMAT = "ceqol-hud-undo";
    private static final String PRESET_FORMAT = "ceqol-preset-undo";
    private static final String LAYOUT_VERSION = "layout.version";
    private static final List<String> HUD_LAYOUT = Arrays.asList(LAYOUT_VERSION,
            "layout.compactX", "layout.compactY", "layout.compactScale",
            "layout.analysisX", "layout.analysisY", "layout.analysisScale");
    private static final List<String> PRESET_LAYOUT = Arrays.asList(LAYOUT_VERSION,
            "layout.compactX", "layout.compactY", "layout.compactScale",
            "layout.analysisX", "layout.analysisY", "layout.analysisScale", "xOffset", "yOffset", "scale");

    private final boolean hudLayout;
    private final JsonObject before;
    private final JsonObject after;

    private PresetUndo(boolean hudLayout, JsonObject before, JsonObject after) {
        this.hudLayout = hudLayout;
        this.before = before;
        this.after = after;
    }

    static boolean recognizes(JsonObject document) {
        JsonElement format = document.get("format");
        return new JsonPrimitive(HUD_FORMAT).equals(format) || new JsonPrimitive(PRESET_FORMAT).equals(format);
    }

    static PresetUndo read(JsonObject document, PresetSchema schema) throws IOException {
        try {
            JsonPrimitive version = document.getAsJsonPrimitive("version");
            if (!recognizes(document) || document.size() != 4 || !version.isNumber()
                    || version.getAsBigDecimal().intValueExact() != 1) {
                throw new IOException("Unsupported undo checkpoint");
            }
            JsonObject before = document.getAsJsonObject("before");
            JsonObject after = document.getAsJsonObject("after");
            schema.validateFields(before);
            schema.validateFields(after);
            PresetUndo checkpoint = capture(HUD_FORMAT.equals(document.get("format").getAsString()), before, after);
            if (!checkpoint.before.equals(before) || !checkpoint.after.equals(after)) {
                throw new IOException("Invalid undo settings");
            }
            return checkpoint;
        } catch (RuntimeException failure) {
            throw new IOException("Invalid undo checkpoint", failure);
        }
    }

    static PresetUndo capture(boolean hudLayout, JsonObject before, JsonObject after) {
        JsonObject previous = new JsonObject();
        JsonObject next = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : after.entrySet()) {
            String group = entry.getKey();
            JsonObject oldFields = before.getAsJsonObject(group);
            JsonObject newFields = entry.getValue().getAsJsonObject();
            List<String> coupled = migrationFields(hudLayout, group, oldFields, newFields);
            if (!coupled.stream().allMatch(key -> oldFields.has(key) && newFields.has(key))) {
                throw new IllegalArgumentException("Incomplete layout migration checkpoint");
            }
            JsonObject oldGroup = new JsonObject();
            JsonObject newGroup = new JsonObject();
            for (Map.Entry<String, JsonElement> field : newFields.entrySet()) {
                String key = field.getKey();
                if (hudLayout && !isHudField(group, key)) continue;
                JsonElement oldValue = oldFields.get(key);
                if (oldValue == null) throw new IllegalArgumentException("Missing prior value for " + key);
                if (coupled.contains(key) || !field.getValue().equals(oldValue)) {
                    oldGroup.add(key, oldValue);
                    newGroup.add(key, field.getValue());
                }
            }
            addGroup(previous, group, oldGroup);
            addGroup(next, group, newGroup);
        }
        return new PresetUndo(hudLayout, previous, next);
    }

    /** Keep fields that still hold the applied value, plus guards for a layout mode change. */
    PresetUndo eligible(PresetSchema schema, JsonObject protectedFields) {
        JsonObject current = schema.captureFields(after);
        JsonObject previous = new JsonObject();
        JsonObject next = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : after.entrySet()) {
            String group = entry.getKey();
            JsonObject expected = entry.getValue().getAsJsonObject();
            JsonObject oldFields = before.getAsJsonObject(group);
            JsonObject live = current.getAsJsonObject(group);
            List<String> coupled = migrationFields(hudLayout, group, oldFields, expected);
            JsonObject blocked = protectedFields.getAsJsonObject(group);
            boolean migrationMatches = coupled.stream().allMatch(key -> (blocked == null || !blocked.has(key))
                    && matches(key, expected.get(key), live.get(key)));
            JsonObject oldGroup = new JsonObject();
            JsonObject newGroup = new JsonObject();
            for (Map.Entry<String, JsonElement> field : expected.entrySet()) {
                String key = field.getKey();
                if (blocked != null && blocked.has(key)) continue;
                JsonElement oldValue = oldFields.get(key);
                JsonElement currentValue = live.get(key);
                if (coupled.contains(key)) {
                    if (!migrationMatches) continue;
                } else if (!matches(key, field.getValue(), currentValue) || oldValue.equals(currentValue)) {
                    continue;
                }
                // An unchanged migration guard contributes to eligibility, not to the write.
                oldGroup.add(key, oldValue.equals(field.getValue()) ? currentValue : oldValue);
                newGroup.add(key, currentValue);
            }
            addGroup(previous, group, oldGroup);
            addGroup(next, group, newGroup);
        }
        return new PresetUndo(hudLayout, previous, next);
    }

    PresetUndo reverse() {
        return new PresetUndo(hudLayout, after, before);
    }

    List<PresetService.FieldChange> describe(PresetSchema schema) {
        return schema.describeChanges(before, changes());
    }

    /** A skipped manual edit must also survive an older step with a coincidentally matching value. */
    JsonObject skippedBy(PresetUndo eligible) {
        JsonObject skipped = new JsonObject();
        for (Map.Entry<String, JsonElement> group : after.entrySet()) {
            JsonObject keys = new JsonObject();
            JsonObject kept = eligible.after.getAsJsonObject(group.getKey());
            for (Map.Entry<String, JsonElement> field : group.getValue().getAsJsonObject().entrySet()) {
                if (kept == null || !kept.has(field.getKey())) keys.addProperty(field.getKey(), true);
            }
            addGroup(skipped, group.getKey(), keys);
        }
        return skipped;
    }

    JsonObject protectedSubset(JsonObject fields) {
        JsonObject result = new JsonObject();
        for (Map.Entry<String, JsonElement> group : after.entrySet()) {
            JsonObject blocked = fields.getAsJsonObject(group.getKey());
            if (blocked == null) continue;
            JsonObject keys = new JsonObject();
            for (Map.Entry<String, JsonElement> field : group.getValue().getAsJsonObject().entrySet()) {
                if (blocked.has(field.getKey())) keys.addProperty(field.getKey(), true);
            }
            addGroup(result, group.getKey(), keys);
        }
        return result;
    }

    boolean isHudLayout() {
        return hudLayout;
    }

    JsonObject changes() {
        JsonObject result = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : after.entrySet()) {
            JsonObject fields = new JsonObject();
            JsonObject old = before.getAsJsonObject(entry.getKey());
            for (Map.Entry<String, JsonElement> field : entry.getValue().getAsJsonObject().entrySet()) {
                if (!field.getValue().equals(old.get(field.getKey()))) fields.add(field.getKey(), field.getValue());
            }
            addGroup(result, entry.getKey(), fields);
        }
        return result;
    }

    JsonObject document() {
        JsonObject result = new JsonObject();
        result.addProperty("format", hudLayout ? HUD_FORMAT : PRESET_FORMAT);
        result.addProperty("version", 1);
        result.add("before", before);
        result.add("after", after);
        return result;
    }

    private static List<String> migrationFields(boolean hudLayout, String group, JsonObject before, JsonObject after) {
        if ("temperature".equals(group) && before.has(LAYOUT_VERSION) && after.has(LAYOUT_VERSION)
                && !after.get(LAYOUT_VERSION).equals(before.get(LAYOUT_VERSION))) {
            return hudLayout ? HUD_LAYOUT : PRESET_LAYOUT;
        }
        return Collections.emptyList();
    }

    private static boolean isHudField(String group, String key) {
        return "temperature".equals(group) && HUD_LAYOUT.contains(key)
                || "fishing".equals(group) && ("hudX".equals(key) || "hudBottom".equals(key) || "hudScale".equals(key));
    }

    private boolean matches(String key, JsonElement expected, JsonElement actual) {
        if (expected.equals(actual)) return true;
        // Keep the previous HUD checkpoint behavior for scales normalized at startup.
        return hudLayout && ("layout.compactScale".equals(key) || "layout.analysisScale".equals(key))
                && new JsonPrimitive(HudConfigNormalizer.stableScale(expected.getAsDouble())).equals(actual);
    }

    private static void addGroup(JsonObject settings, String group, JsonObject values) {
        if (values.size() != 0) settings.add(group, values);
    }
}
