package dev.rlcraftceaddons.visualcontrols.binding;

import dev.rlcraftceaddons.ceqol.presets.PresetJson;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.minecraftforge.client.settings.KeyModifier;

/** A portable snapshot keyed by the untranslated Minecraft key descriptions. */
public final class BindingProfile {
    public static final int MAX_BINDINGS = 4096;

    private final String name;
    private final Map<String, Value> bindings;

    public BindingProfile(String name, Map<String, Value> bindings) {
        try {
            validateName(name);
        } catch (IOException invalid) {
            throw new IllegalArgumentException(invalid.getMessage(), invalid);
        }
        Objects.requireNonNull(bindings, "bindings");
        if (bindings.size() > MAX_BINDINGS) throw new IllegalArgumentException("Too many key bindings");
        Map<String, Value> snapshot = new LinkedHashMap<>();
        for (Map.Entry<String, Value> entry : bindings.entrySet()) {
            if (!validId(entry.getKey())) throw new IllegalArgumentException("Invalid key description");
            snapshot.put(entry.getKey(), Objects.requireNonNull(entry.getValue(), "assignment"));
        }
        this.name = name;
        this.bindings = Collections.unmodifiableMap(snapshot);
    }

    public String name() { return name; }

    public Map<String, Value> bindings() { return bindings; }

    @Override public boolean equals(Object other) {
        if (!(other instanceof BindingProfile)) return false;
        BindingProfile profile = (BindingProfile) other;
        return name.equals(profile.name) && bindings.equals(profile.bindings);
    }

    @Override public int hashCode() { return Objects.hash(name, bindings); }

    /** Changes the draft only. A null value leaves this binding out of the application. */
    public BindingProfile withBinding(String id, Value value) {
        Map<String, Value> edited = new LinkedHashMap<>(bindings);
        if (value == null) edited.remove(id);
        else edited.put(id, value);
        return new BindingProfile(name, edited);
    }

    static void validateName(String name) throws IOException {
        PresetJson.name(name);
        if (name.toUpperCase(Locale.ROOT).matches("(?:COM|LPT)[¹²³]")) {
            throw new IOException("Invalid key profile name");
        }
    }

    static boolean validId(String id) {
        return id != null && !id.trim().isEmpty() && id.length() <= 256
                && id.codePoints().noneMatch(c -> Character.isISOControl(c)
                        || c >= Character.MIN_SURROGATE && c <= Character.MAX_SURROGATE);
    }

    public static final class Value {
        public static final int MIN_KEY_CODE = -100;
        // Minecraft encodes character bindings as the UTF-16 code unit plus 256.
        public static final int MAX_KEY_CODE = Character.MAX_VALUE + 256;

        private final int keyCode;
        private final KeyModifier modifier;

        public Value(int keyCode, KeyModifier modifier) {
            if (keyCode < MIN_KEY_CODE || keyCode > MAX_KEY_CODE) {
                throw new IllegalArgumentException("Invalid key code: " + keyCode);
            }
            this.keyCode = keyCode;
            this.modifier = Objects.requireNonNull(modifier, "modifier");
        }

        public int keyCode() { return keyCode; }

        public KeyModifier modifier() { return modifier; }

        @Override public boolean equals(Object other) {
            if (!(other instanceof Value)) return false;
            Value value = (Value) other;
            return keyCode == value.keyCode && modifier == value.modifier;
        }

        @Override public int hashCode() {
            return 31 * keyCode + modifier.hashCode();
        }
    }
}
