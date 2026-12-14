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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Migrates known client JSON categories onto the destination's existing keys. */
public final class JsonSettingsCodec implements SettingsCodec {
    private static final int MAX_BYTES = 1024 * 1024;
    private static final int MAX_DEPTH = 48;
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().serializeNulls().create();
    private static final Set<String> HORIZONTAL = names("LEFT", "MIDDLE", "RIGHT");
    private static final Set<String> VERTICAL = names("TOP", "CENTER", "BOTTOM");
    private static final SettingsCodec BLUES = new JsonSettingsCodec(
            names("功能开关", "列表", "快捷键设置", "杂项", "调试"), true, false);
    private static final SettingsCodec DEBRIS = new JsonSettingsCodec(
            names("值", "联动", "列表", "热键", "禁用", "高亮"), false, false);
    private static final SettingsCodec DEBRIS_INVENTORY = new JsonSettingsCodec(
            names("值", "列表", "热键"), false, false);
    private static final SettingsCodec BAUBLES = new JsonSettingsCodec(
            names("AMULET", "RING_1", "RING_2", "BELT", "HEAD", "BODY", "CHARM"), false, true);

    private final Set<String> roots;
    private final boolean excludeLockSeed;
    private final boolean baubles;

    private JsonSettingsCodec(Set<String> roots, boolean excludeLockSeed, boolean baubles) {
        this.roots = roots;
        this.excludeLockSeed = excludeLockSeed;
        this.baubles = baubles;
    }

    public static SettingsCodec bluesClient() {
        return BLUES;
    }

    public static SettingsCodec debrisClient() {
        return DEBRIS;
    }

    public static SettingsCodec debrisInventory() {
        return DEBRIS_INVENTORY;
    }

    public static SettingsCodec inventoryBaubles() {
        return BAUBLES;
    }

    @Override
    public JsonObject capture(byte[] bytes) throws IOException {
        return capture(readObject(bytes), 0);
    }

    private JsonObject capture(JsonObject source, int depth) {
        JsonObject result = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : source.entrySet()) {
            String key = entry.getKey();
            JsonElement value = entry.getValue();
            if (!allowed(key, value, depth)) continue;
            if (value.isJsonObject()) {
                JsonObject options = capture(value.getAsJsonObject(), depth + 1);
                if (!options.entrySet().isEmpty()) result.add(key, options);
            } else {
                result.add(key, value);
            }
        }
        return result;
    }

    @Override
    public Merge merge(byte[] bytes, JsonObject saved) throws IOException {
        return merge(bytes, saved, false);
    }

    @Override
    public Merge undo(byte[] target, JsonObject original, JsonObject applied, JsonObject reviewed) throws IOException {
        return SettingsUndo.undo(this, target, original, applied, reviewed, (bytes, patch) -> merge(bytes, patch, true));
    }

    private Merge merge(byte[] bytes, JsonObject saved, boolean restoring) throws IOException {
        JsonObject target = readObject(bytes);
        List<String> changes = new ArrayList<>();
        int skipped = merge(target, saved, changes, "", 0, restoring);
        if (changes.isEmpty()) return new Merge(bytes, changes, skipped);
        byte[] merged = (JSON.toJson(target) + "\n").getBytes(StandardCharsets.UTF_8);
        checkSize(merged);
        return new Merge(merged, changes, skipped);
    }

    private int merge(JsonObject target, JsonObject saved, List<String> changes, String parent, int depth,
            boolean restoring) {
        int skipped = 0;
        for (Map.Entry<String, JsonElement> entry : saved.entrySet()) {
            String key = entry.getKey();
            JsonElement value = entry.getValue();
            JsonElement current = target.get(key);
            if (!allowed(key, value, depth) || !allowed(key, current, depth) || !compatible(current, value, restoring)) {
                skipped++;
                continue;
            }
            String path = parent + key;
            if (value.isJsonObject()) {
                skipped += merge(current.getAsJsonObject(), value.getAsJsonObject(), changes,
                        path + " / ", depth + 1, restoring);
            } else if (!sameValue(current, value)) {
                target.add(key, value);
                changes.add(path);
            }
        }
        return skipped;
    }

    private boolean allowed(String key, JsonElement value, int depth) {
        if (value == null || value.isJsonNull()) return false;
        if (depth == 0) return value.isJsonObject() && roots.contains(key);
        if (baubles) return depth == 1 && validBaubleField(key, value);
        if (excludeLockSeed && ("开锁世界种子".equals(key) || "lockworldseed".equalsIgnoreCase(key))) return false;
        if (value.isJsonObject()) return true;
        if (value.isJsonArray()) {
            for (JsonElement item : value.getAsJsonArray()) if (!isString(item)) return false;
            return true;
        }
        return !isNumber(value) || Double.isFinite(value.getAsDouble());
    }

    private static boolean validBaubleField(String key, JsonElement value) {
        switch (key) {
            case "x":
            case "y":
                return isNumber(value) && fitsInt(value.getAsBigDecimal());
            case "halign":
                return isString(value) && HORIZONTAL.contains(value.getAsString());
            case "valign":
                return isString(value) && VERTICAL.contains(value.getAsString());
            case "enabled":
                return value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean();
            default:
                return false;
        }
    }

    private static boolean compatible(JsonElement current, JsonElement saved, boolean restoring) {
        if (current.isJsonObject() || saved.isJsonObject()) return current.isJsonObject() && saved.isJsonObject();
        if (current.isJsonArray() || saved.isJsonArray()) return current.isJsonArray() && saved.isJsonArray();
        JsonPrimitive before = current.getAsJsonPrimitive();
        JsonPrimitive after = saved.getAsJsonPrimitive();
        if (!before.isNumber() || !after.isNumber()) {
            return before.isBoolean() && after.isBoolean() || before.isString() && after.isString();
        }
        BigDecimal number = before.getAsBigDecimal();
        return restoring || number.scale() > 0 || !fitsInt(number) || fitsInt(after.getAsBigDecimal());
    }

    private static boolean sameValue(JsonElement current, JsonElement saved) {
        if (isNumber(current)) return current.getAsBigDecimal().compareTo(saved.getAsBigDecimal()) == 0;
        return current.equals(saved);
    }

    private static boolean fitsInt(BigDecimal value) {
        try {
            value.intValueExact();
            return true;
        } catch (ArithmeticException incompatible) {
            return false;
        }
    }

    private static boolean isNumber(JsonElement value) {
        return value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber();
    }

    private static boolean isString(JsonElement value) {
        return value.isJsonPrimitive() && value.getAsJsonPrimitive().isString();
    }

    private static Set<String> names(String... values) {
        return new HashSet<>(Arrays.asList(values));
    }

    /** Reads a bounded UTF-8 object, including nested option arrays, before any config is modified. */
    public static JsonObject readObject(byte[] bytes) throws IOException {
        checkSize(bytes);
        checkLexicalBytes(bytes);
        try (JsonReader reader = new JsonReader(new InputStreamReader(
                new ByteArrayInputStream(bytes), StandardCharsets.UTF_8.newDecoder()))) {
            reader.setLenient(false);
            JsonElement document = read(reader, 0);
            if (!document.isJsonObject() || reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IOException("Expected a single JSON object");
            }
            return document.getAsJsonObject();
        } catch (IllegalStateException | NumberFormatException invalid) {
            throw new IOException("Invalid settings JSON", invalid);
        }
    }

    private static void checkSize(byte[] bytes) throws IOException {
        if (bytes.length > MAX_BYTES) throw new IOException("Settings JSON exceeds 1 MiB");
    }

    // Gson 2.8.0's strict mode still accepts raw string controls and case-insensitive literals.
    private static void checkLexicalBytes(byte[] bytes) throws IOException {
        boolean quoted = false;
        for (int index = 0; index < bytes.length; index++) {
            int current = bytes[index] & 0xff;
            if (current == '"') {
                quoted = !quoted;
            } else if (quoted && current == '\\') {
                if (++index == bytes.length || "\"\\/bfnrtu".indexOf(bytes[index]) < 0) {
                    throw new IOException("Invalid settings JSON escape");
                }
            } else if (current < 0x20 && (quoted || current != '\t' && current != '\n' && current != '\r')) {
                throw new IOException("Invalid settings JSON control character");
            } else if (!quoted) {
                String literal = literalFor(current);
                if (literal == null) continue;
                for (int offset = 0; offset < literal.length(); offset++) {
                    if (index + offset >= bytes.length || bytes[index + offset] != literal.charAt(offset)) {
                        throw new IOException("Invalid settings JSON literal");
                    }
                }
                index += literal.length() - 1;
            }
        }
    }

    private static String literalFor(int character) {
        switch (character) {
            case 'T': case 't': return "true";
            case 'F': case 'f': return "false";
            case 'N': case 'n': return "null";
            default: return null;
        }
    }

    private static JsonElement read(JsonReader reader, int depth) throws IOException {
        if (depth > MAX_DEPTH) throw new IOException("Settings JSON is nested too deeply");
        switch (reader.peek()) {
            case BEGIN_OBJECT:
                JsonObject object = new JsonObject();
                reader.beginObject();
                while (reader.hasNext()) {
                    String name = reader.nextName();
                    if (object.has(name)) throw new IOException("Duplicate settings JSON key");
                    object.add(name, read(reader, depth + 1));
                }
                reader.endObject();
                return object;
            case BEGIN_ARRAY:
                JsonArray array = new JsonArray();
                reader.beginArray();
                while (reader.hasNext()) array.add(read(reader, depth + 1));
                reader.endArray();
                return array;
            case STRING:
                return new JsonPrimitive(reader.nextString());
            case NUMBER:
                String raw = reader.nextString();
                if (raw.length() > 128) throw new IOException("Settings JSON number is too long");
                return new JsonPrimitive(new BigDecimal(raw));
            case BOOLEAN:
                return new JsonPrimitive(reader.nextBoolean());
            case NULL:
                reader.nextNull();
                return JsonNull.INSTANCE;
            default:
                throw new IOException("Unexpected settings JSON token");
        }
    }
}
