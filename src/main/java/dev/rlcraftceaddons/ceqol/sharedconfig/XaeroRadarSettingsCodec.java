package dev.rlcraftceaddons.ceqol.sharedconfig;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import dev.rlcraftceaddons.ceqol.sharedconfig.XaeroSettingsFormat.Text;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static dev.rlcraftceaddons.ceqol.sharedconfig.XaeroSettingsFormat.finiteNumber;
import static dev.rlcraftceaddons.ceqol.sharedconfig.XaeroSettingsFormat.keys;
import static dev.rlcraftceaddons.ceqol.sharedconfig.XaeroSettingsFormat.object;
import static dev.rlcraftceaddons.ceqol.sharedconfig.XaeroSettingsFormat.string;

/** Captures, merges and reverses changes to Xaero's entity radar category tree. */
final class XaeroRadarSettingsCodec implements SettingsCodec {
    private static final Gson RADAR_JSON = new GsonBuilder().setPrettyPrinting()
            .disableHtmlEscaping().serializeNulls().create();
    private static final String CHILDREN = "subCategories";
    private static final String OVERRIDES = "settingOverrides";
    private static final String PROTECTED = "protection";
    private static final Set<String> BOOLEAN_OVERRIDES = keys("alwaysDisplayNametags displayNameWhenIconFails "
            + "displayed heightBasedFade");
    private static final Set<String> NUMERIC_OVERRIDES = keys("color displayHeight dotSize entityNumber heightLimit "
            + "iconScale icons names renderOrder renderOverMinimapFrame startFadingAt");
    private static final Set<String> RULES = keys("hardInclude includeList includeListInSuperCategory excludeMode excludeList");
    private static final Set<String> HARD_RULES = keys("anything nothing living players tracked same-team hostile tamed items");
    private static final Set<String> EXCLUDE_MODES = keys("ONLY ALL_BUT");
    private static final Pattern FILTER = Pattern.compile("[A-Za-z0-9_:.@~/#*+-]+(?:;[A-Za-z0-9_:.@~/#*+-]+)*");

    @Override
    public JsonObject capture(byte[] bytes) throws IOException {
        JsonObject captured = captureCategory(parse(new Text(bytes).body), 0);
        if (captured == null) {
            throw new IOException("Invalid Xaero radar root category");
        }
        return captured;
    }

    @Override
    public Merge merge(byte[] target, JsonObject saved) throws IOException {
        Text text = new Text(target);
        JsonObject current = parse(text.body);
        JsonObject portable = captureCategory(saved, 0);
        if (portable == null || !name(portable).equals(name(current))) {
            return new Merge(target, new ArrayList<>(), 1);
        }
        RadarChanges changes = new RadarChanges();
        applyCategory(current, portable, name(current), changes);
        return serialize(target, text, current, changes);
    }

    @Override
    public JsonObject undoReview(byte[] bytes) throws IOException {
        return parse(new Text(bytes).body);
    }

    @Override
    public Merge undo(byte[] target, JsonObject original, JsonObject applied, JsonObject reviewed) throws IOException {
        Text text = new Text(target);
        JsonObject current = parse(text.body);
        JsonObject before = captureCategory(original, 0);
        JsonObject after = captureCategory(applied, 0);
        String name = name(current);
        if (name == null || !name.equals(name(before)) || !name.equals(name(after)) || !name.equals(name(reviewed))) {
            return new Merge(target, new ArrayList<>(), 1);
        }
        RadarChanges changes = new RadarChanges();
        undoCategory(current, before, after, reviewed, name, changes);
        return serialize(target, text, current, changes);
    }

    private static Merge serialize(byte[] target, Text text, JsonObject current, RadarChanges changes) {
        if (changes.keys.isEmpty()) {
            return new Merge(target, changes.keys, changes.skipped);
        }
        String output = RADAR_JSON.toJson(current);
        String newline = text.body.contains("\r\n") ? "\r\n" : "\n";
        if ("\r\n".equals(newline)) {
            output = output.replace("\n", newline);
        }
        if (text.body.endsWith("\n")) {
            output += newline;
        }
        return new Merge(text.encode(output), changes.keys, changes.skipped);
    }

    private static void undoCategory(JsonObject current, JsonObject original, JsonObject applied,
            JsonObject reviewed, String path, RadarChanges changes) {
        if (SettingsUndo.same(original, applied)) return;
        JsonObject previousOverrides = original.getAsJsonObject(OVERRIDES);
        JsonObject appliedOverrides = applied.getAsJsonObject(OVERRIDES);
        JsonObject liveOverrides = object(current.get(OVERRIDES));
        JsonObject reviewedOverrides = object(reviewed.get(OVERRIDES));
        Set<String> options = new LinkedHashSet<>();
        previousOverrides.entrySet().forEach(entry -> options.add(entry.getKey()));
        appliedOverrides.entrySet().forEach(entry -> options.add(entry.getKey()));
        for (String option : options) {
            reverseField(liveOverrides, reviewedOverrides, option, previousOverrides.get(option),
                    appliedOverrides.get(option), path, changes);
        }

        boolean allowRules = editable(current) && editable(reviewed) && validRules(current) && validRules(reviewed);
        for (String rule : RULES) {
            reverseField(allowRules ? current : null, reviewed, rule, original.get(rule),
                    applied.get(rule), path, changes);
        }

        JsonArray liveChildren = children(current);
        Map<String, JsonObject> previousChildren = index(children(original));
        Map<String, JsonObject> byName = index(liveChildren);
        Map<String, JsonObject> reviewedChildren = index(children(reviewed));
        for (Map.Entry<String, JsonObject> entry : index(children(applied)).entrySet()) {
            String childName = entry.getKey();
            JsonObject previously = previousChildren.get(childName);
            JsonObject introduced = entry.getValue();
            if (introduced == null || SettingsUndo.same(previously, introduced)) continue;
            JsonObject live = byName.get(childName);
            JsonObject approved = reviewedChildren.get(childName);
            String childPath = path + " / " + childName;
            if (live == null || approved == null) {
                changes.skipped++;
            } else if (previously != null) {
                undoCategory(live, previously, introduced, approved, childPath, changes);
            } else if (!previousChildren.containsKey(childName) && creatable(introduced)
                    && SettingsUndo.unchanged(introduced, live, approved)) {
                liveChildren.remove(live);
                changes.keys.add(childPath);
            } else {
                changes.skipped++;
            }
        }
    }

    private static void reverseField(JsonObject current, JsonObject reviewed, String key,
            JsonElement before, JsonElement after, String path, RadarChanges changes) {
        if (SettingsUndo.same(before, after)) return;
        if (after == null || current == null || reviewed == null
                || !SettingsUndo.unchanged(after, current.get(key), reviewed.get(key))) {
            changes.skipped++;
            return;
        }
        if (before == null) current.remove(key);
        else current.add(key, before);
        changes.keys.add(path + " / " + key);
    }

    /**
     * A protected category contributes visual overrides only. Its membership and policy
     * are supplied by the target pack. Unprotected categories may carry validated rules.
     */
    private static JsonObject captureCategory(JsonObject source, int depth) throws IOException {
        if (depth > 20) {
            throw new IOException("Xaero radar categories are too deep");
        }
        String name = name(source);
        if (name == null) {
            return null;
        }
        JsonObject result = new JsonObject();
        result.addProperty("name", name);
        boolean editable = editable(source);
        result.addProperty(PROTECTED, !editable);
        if (editable && validRules(source)) {
            for (String key : RULES) {
                result.add(key, source.get(key));
            }
        }
        JsonObject settings = new JsonObject();
        JsonObject values = object(source.get(OVERRIDES));
        if (values != null) {
            for (Map.Entry<String, JsonElement> entry : values.entrySet()) {
                if (visualValue(entry.getKey(), entry.getValue())) {
                    settings.add(entry.getKey(), entry.getValue());
                }
            }
        }
        result.add(OVERRIDES, settings);
        JsonArray children = new JsonArray();
        for (JsonElement child : children(source)) {
            JsonObject category = captureCategory(object(child), depth + 1);
            if (category != null) {
                children.add(category);
            }
        }
        result.add(CHILDREN, children);
        return result;
    }

    private static void applyCategory(JsonObject target, JsonObject saved, String path, RadarChanges changes) {
        JsonObject targetSettings = object(target.get(OVERRIDES));
        if (targetSettings != null) {
            for (Map.Entry<String, JsonElement> entry : saved.getAsJsonObject(OVERRIDES).entrySet()) {
                String key = entry.getKey();
                JsonElement current = targetSettings.get(key);
                if (current == null || visualValue(key, current)) {
                    replace(targetSettings, key, entry.getValue(), path, changes.keys);
                } else {
                    changes.skipped++;
                }
            }
        } else if (saved.getAsJsonObject(OVERRIDES).entrySet().size() > 0) {
            changes.skipped++;
        }
        if (editable(target) && editable(saved) && validRules(target) && validRules(saved)) {
            for (String key : RULES) {
                replace(target, key, saved.get(key), path, changes.keys);
            }
        }
        JsonArray targetChildren = children(target);
        Map<String, JsonObject> byName = index(targetChildren);
        Map<String, JsonObject> savedChildren = index(children(saved));
        for (Map.Entry<String, JsonObject> entry : savedChildren.entrySet()) {
            String name = entry.getKey();
            JsonObject incoming = entry.getValue();
            JsonObject current = byName.get(name);
            String childPath = path + " / " + name;
            if (incoming == null) {
                changes.skipped++;
            } else if (current != null) {
                applyCategory(current, incoming, childPath, changes);
            } else if (!byName.containsKey(name) && target.get(CHILDREN) == targetChildren
                    && creatable(incoming)) {
                targetChildren.add(incoming);
                changes.keys.add(childPath);
            } else {
                changes.skipped++;
            }
        }
    }

    private static void replace(JsonObject target, String key, JsonElement value,
            String path, List<String> changes) {
        if (!value.equals(target.get(key))) {
            target.add(key, value);
            changes.add(path + " / " + key);
        }
    }

    private static boolean creatable(JsonObject category) {
        if (!editable(category) || !validRules(category)) {
            return false;
        }
        for (JsonObject child : index(children(category)).values()) {
            if (child == null || !creatable(child)) {
                return false;
            }
        }
        return true;
    }

    private static Map<String, JsonObject> index(JsonArray children) {
        Map<String, JsonObject> result = new LinkedHashMap<>();
        for (JsonElement value : children) {
            JsonObject child = object(value);
            String name = name(child);
            if (name != null) {
                // A null entry marks an ambiguous name. Keep both target categories in place.
                result.put(name, result.containsKey(name) ? null : child);
            }
        }
        return result;
    }

    private static String name(JsonObject object) {
        String name = object == null ? null : string(object.get("name"));
        return name != null && !name.trim().isEmpty() && name.length() <= 128
                && !name.chars().anyMatch(Character::isISOControl) ? name : null;
    }

    private static boolean editable(JsonObject category) {
        JsonElement value = category.get(PROTECTED);
        return booleanValue(value) && !value.getAsBoolean();
    }

    private static boolean validRules(JsonObject category) {
        return HARD_RULES.contains(string(category.get("hardInclude")))
                && EXCLUDE_MODES.contains(string(category.get("excludeMode")))
                && booleanValue(category.get("includeListInSuperCategory"))
                && filterList(category.get("includeList")) && filterList(category.get("excludeList"));
    }

    private static boolean filterList(JsonElement filters) {
        if (filters == null || !filters.isJsonArray()) {
            return false;
        }
        for (JsonElement filter : filters.getAsJsonArray()) {
            String text = string(filter);
            if (text == null || text.length() > 256 || !FILTER.matcher(text).matches()) {
                return false;
            }
        }
        return true;
    }

    private static boolean visualValue(String key, JsonElement value) {
        if (value == null || !value.isJsonPrimitive()) {
            return false;
        }
        JsonPrimitive primitive = value.getAsJsonPrimitive();
        return BOOLEAN_OVERRIDES.contains(key) && primitive.isBoolean()
                || NUMERIC_OVERRIDES.contains(key) && primitive.isNumber() && finiteNumber(value.getAsString());
    }

    private static boolean booleanValue(JsonElement element) {
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean();
    }

    private static JsonArray children(JsonObject category) {
        JsonElement children = category.get(CHILDREN);
        return children != null && children.isJsonArray() ? children.getAsJsonArray() : new JsonArray();
    }

    private static JsonObject parse(String text) throws IOException {
        try (JsonReader reader = new JsonReader(new StringReader(text))) {
            JsonObject root = object(read(reader, 0));
            if (root == null || reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IOException("Invalid Xaero radar JSON");
            }
            return root;
        } catch (NumberFormatException invalid) {
            throw new IOException("Invalid Xaero radar number", invalid);
        }
    }

    private static JsonElement read(JsonReader reader, int depth) throws IOException {
        if (depth > 48) {
            throw new IOException("Xaero radar JSON is too deep");
        }
        switch (reader.peek()) {
            case BEGIN_OBJECT:
                reader.beginObject();
                JsonObject object = new JsonObject();
                while (reader.hasNext()) {
                    String key = reader.nextName();
                    if (object.has(key)) {
                        throw new IOException("Duplicate Xaero radar JSON key: " + key);
                    }
                    object.add(key, read(reader, depth + 1));
                }
                reader.endObject();
                return object;
            case BEGIN_ARRAY:
                reader.beginArray();
                JsonArray list = new JsonArray();
                while (reader.hasNext()) {
                    list.add(read(reader, depth + 1));
                }
                reader.endArray();
                return list;
            case BOOLEAN:
                return new JsonPrimitive(reader.nextBoolean());
            case NUMBER:
                return new JsonPrimitive(new BigDecimal(reader.nextString()));
            case STRING:
                return new JsonPrimitive(reader.nextString());
            case NULL:
                reader.nextNull();
                return JsonNull.INSTANCE;
            default:
                throw new IOException("Invalid Xaero radar JSON token");
        }
    }

    private static final class RadarChanges {
        final List<String> keys = new ArrayList<>();
        int skipped;
    }
}
