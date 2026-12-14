package dev.rlcraftceaddons.ceqol.sharedconfig;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads known personal scalars without reserializing the surrounding Forge configuration. */
public final class ForgeSettingsCodec implements SettingsCodec {
    private static final String NAME = "(?:\"([^\"]+)\"|([^\\s=<>#{}\":]+))";
    private static final Pattern CATEGORY = Pattern.compile("\\s*" + NAME + "\\s*\\{\\s*(?:#.*)?");
    private static final Pattern PROPERTY = Pattern.compile("\\s*(?:([A-Z]):\\s*)?" + NAME + "\\s*([=<])(.*)");
    private static final Pattern CATEGORY_END = Pattern.compile("\\}\\s*(?:#.*)?");
    private static final Pattern LIST_END = Pattern.compile(">\\s*(?:#.*)?");
    private static final Rule BOOLEAN = new Rule('B', 0, 0);
    private static final Rule INTEGER = integer(Integer.MIN_VALUE, Integer.MAX_VALUE);
    private static final Rule HORIZONTAL = enumeration("LEFT", "MIDDLE", "RIGHT");
    private static final Rule VERTICAL = enumeration("TOP", "CENTER", "BOTTOM");
    private static final SettingsCodec FIRST_AID = new ForgeSettingsCodec(firstAidRules());
    private static final SettingsCodec INVENTORY_HUD = new ForgeSettingsCodec(inventoryHudRules());
    private static final SettingsCodec SPARTAN_HUD_BAUBLES = new ForgeSettingsCodec(spartanHudBaublesRules());

    private final Map<String, Rule> rules;

    private ForgeSettingsCodec(Map<String, Rule> rules) {
        this.rules = rules;
    }

    public static SettingsCodec firstAid() { return FIRST_AID; }

    public static SettingsCodec inventoryHud() { return INVENTORY_HUD; }

    public static SettingsCodec spartanHudBaubles() { return SPARTAN_HUD_BAUBLES; }

    @Override
    public JsonObject capture(byte[] bytes) throws IOException {
        JsonObject saved = new JsonObject();
        for (Map.Entry<String, Property> entry : parse(decode(bytes)).entrySet()) {
            if (entry.getValue().value != null) saved.add(entry.getKey(), entry.getValue().value);
        }
        return saved;
    }

    @Override
    public Merge merge(byte[] target, JsonObject saved) throws IOException {
        String source = decode(target);
        Map<String, Property> properties = parse(source);
        List<String> changes = new ArrayList<>();
        List<Edit> edits = new ArrayList<>();
        int skipped = 0;
        for (Map.Entry<String, JsonElement> entry : saved.entrySet()) {
            String path = entry.getKey();
            Rule rule = rules.get(path);
            Property property = properties.get(path);
            JsonPrimitive value = rule == null ? null : rule.archiveValue(entry.getValue());
            if (value == null || property == null || property.value == null) {
                skipped++;
            } else if (!value.equals(property.value)) {
                edits.add(new Edit(property, value.getAsString()));
                changes.add(path);
            }
        }
        if (edits.isEmpty()) return new Merge(target, changes, skipped);

        edits.sort(Comparator.comparingInt((Edit edit) -> edit.property.start).reversed());
        StringBuilder merged = new StringBuilder(source);
        for (Edit edit : edits) merged.replace(edit.property.start, edit.property.end, edit.value);
        return new Merge(merged.toString().getBytes(StandardCharsets.UTF_8), changes, skipped);
    }

    private Map<String, Property> parse(String source) throws IOException {
        Map<String, Property> entries = new LinkedHashMap<>();
        Deque<String> categories = new ArrayDeque<>();
        boolean list = false;
        int offset = source.startsWith("\uFEFF") ? 1 : 0;
        int lineNumber = 0;
        while (offset < source.length()) {
            int start = offset;
            while (offset < source.length() && source.charAt(offset) != '\r' && source.charAt(offset) != '\n') offset++;
            String line = source.substring(start, offset);
            if (offset < source.length() && source.charAt(offset) == '\r') offset++;
            if (offset < source.length() && source.charAt(offset) == '\n') offset++;
            lineNumber++;
            String trimmed = line.trim();
            if (list) {
                if (LIST_END.matcher(trimmed).matches()) list = false;
                continue;
            }
            if (trimmed.isEmpty() || trimmed.startsWith("#")
                    || categories.isEmpty() && trimmed.startsWith("~CONFIG_VERSION:")) continue;

            Matcher category = CATEGORY.matcher(line);
            if (category.matches()) {
                categories.addLast(name(category, 1));
                continue;
            }
            if (CATEGORY_END.matcher(trimmed).matches()) {
                if (categories.isEmpty()) throw malformed(lineNumber);
                categories.removeLast();
                continue;
            }

            Matcher property = PROPERTY.matcher(line);
            if (!property.matches()) throw malformed(lineNumber);
            list = "<".equals(property.group(4));
            if (list && !property.group(5).trim().isEmpty() && !property.group(5).trim().startsWith("#")) {
                throw malformed(lineNumber);
            }
            String path = String.join(".", categories) + "." + name(property, 2);
            Rule rule = rules.get(path);
            if (rule == null) continue;
            int valueStart = property.start(5);
            int valueEnd = property.end(5);
            while (valueStart < valueEnd && line.charAt(valueStart) <= ' ') valueStart++;
            while (valueEnd > valueStart && line.charAt(valueEnd - 1) <= ' ') valueEnd--;
            JsonPrimitive value = !list && String.valueOf(rule.type).equals(property.group(1))
                    ? rule.scalar(line.substring(valueStart, valueEnd)) : null;
            if (entries.put(path, new Property(start + valueStart, start + valueEnd, value)) != null) {
                throw new IOException("Duplicate managed Forge property on line " + lineNumber);
            }
        }
        if (list || !categories.isEmpty()) throw malformed(lineNumber);
        return entries;
    }

    private static String name(Matcher match, int firstGroup) {
        return match.group(firstGroup) != null ? match.group(firstGroup) : match.group(firstGroup + 1);
    }

    private static IOException malformed(int line) {
        return new IOException("Malformed Forge configuration near line " + line);
    }

    private static String decode(byte[] bytes) throws IOException {
        return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
    }

    private static Map<String, Rule> firstAidRules() {
        Map<String, Rule> rules = new LinkedHashMap<>();
        String overlay = "general.overlay";
        String display = overlay + ".displaymode";
        allow(rules, "general", BOOLEAN, "enableSoundSystem");
        allow(rules, overlay, BOOLEAN, "enableEasterEggs");
        allow(rules, overlay, integer(0, 200), "alpha");
        allow(rules, overlay, INTEGER, "xOffset", "yOffset");
        allow(rules, overlay, enumeration("REPLACE", "APPEND", "NONE"), "armorTooltipMode");
        allow(rules, overlay, enumeration("OFF", "NUMBERS", "HEARTS", "PLAYER_MODEL", "PLAYER_MODEL_4_COLORS",
                "PLAYER_MODEL_OLD_COLORS", "PLAYER_MODEL_OLD_4_COLORS"), "overlayMode");
        allow(rules, overlay, enumeration("TOP_LEFT", "TOP_RIGHT", "BOTTOM_RIGHT", "BOTTOM_LEFT"), "pos");
        allow(rules, overlay, enumeration("NORMAL", "HIGHLIGHT_CRITICAL_PATH", "HIDE"), "vanillaHealthBarMode");
        allow(rules, display, BOOLEAN, "flash");
        allow(rules, display, integer(-1, 600), "visibleDurationTicks");
        return rules;
    }

    private static Map<String, Rule> inventoryHudRules() {
        Map<String, Rule> rules = new LinkedHashMap<>();
        String armor = "armorstatus hud config";
        String inventory = "inventory hud config";
        String potion = "potion hud config";
        String positions = "position settings. don't touch!";
        allow(rules, armor, integer(50, 150), "Armor HUD scale");
        allow(rules, armor, integer(0, 100), "Hide ArmorStatusHUD above");
        allow(rules, armor, enumeration("PERCENTAGE", "DAMAGE", "DAMAGE_LEFT", "OFF"), "ArmorStatusHUD durability view");
        allow(rules, armor, BOOLEAN, "ArmorStatusHUD ON/OFF", "Move all", "Show armor", "Show arrows",
                "Show empty armor icons", "Show inventory count", "Show item durability bar", "Show items count",
                "Show mainHand", "Show offHand");
        allow(rules, inventory, BOOLEAN, "InventoryHUD animated", "InventoryHUD ertical mode",
                "InventoryHUD hide bg", "InventoryHUD mini mode", "InventoryHUD toggle on by default");
        allow(rules, inventory, INTEGER, "InventotyHUD background alpha");
        allow(rules, potion, BOOLEAN, "Potion HUD horizontal mode", "Potion HUD mini mode", "PotionsHUD ON/OFF");
        allow(rules, potion, integer(-5, 5), "PotionHUD gap");
        allow(rules, potion, integer(1, Integer.MAX_VALUE), "PotionMiniHUD bar duration");
        allow(rules, potion, integer(0, 100), "Potions Background transparency");
        for (String hud : new String[]{"ArmorStatusHUD", "InventoryHUD", "PotionHUD"}) {
            allow(rules, positions, HORIZONTAL, hud + " Horizontal alignment");
            allow(rules, positions, VERTICAL, hud + " Vertical alignment");
        }
        for (String hud : new String[]{"ArmorStatusHUD", "InventoryHUD", "PotionsHUD"}) {
            allow(rules, positions, INTEGER, hud + " X position", hud + " Y position");
        }
        for (String slot : new String[]{"Arrows", "Boots", "Chestplate", "Helmet", "InventoryIcon",
                "Leggings", "MainHand", "OffHand"}) {
            String suffix = " (" + slot + ")";
            allow(rules, positions, HORIZONTAL, "Horizontal alignment" + suffix);
            allow(rules, positions, VERTICAL, "Vertical alignment" + suffix);
            allow(rules, positions, INTEGER, "Pos X" + suffix, "Pos Y" + suffix);
        }
        return rules;
    }

    private static Map<String, Rule> spartanHudBaublesRules() {
        Map<String, Rule> rules = new LinkedHashMap<>();
        allow(rules, "client", BOOLEAN, "disable_hud", "rotate_vertical", "show_baubles_icon");
        allow(rules, "client", integer(-1000, 1000), "offset_x", "offset_y");
        allow(rules, "client", enumeration("NONE", "HOTBAR_STYLE", "TOOLTIP_STYLE", "MINIMAL"), "skin_type");
        allow(rules, "client", enumeration("TOP_LEFT", "TOP_CENTER", "TOP_RIGHT", "CENTER_LEFT", "CENTER",
                "CENTER_RIGHT", "BOTTOM_LEFT", "BOTTOM_CENTER", "BOTTOM_RIGHT"), "alignment");
        Rule channel = integer(0, 255);
        for (String color : new String[]{"tooltip_background_colour", "tooltip_frame_top_colour",
                "tooltip_frame_bottom_colour", "minimal_top_colour", "minimal_bottom_colour"}) {
            allow(rules, "client." + color, channel, "red", "green", "blue", "alpha");
        }
        return rules;
    }

    private static void allow(Map<String, Rule> rules, String category, Rule rule, String... names) {
        for (String name : names) rules.put(category + "." + name, rule);
    }

    private static Rule integer(int min, int max) { return new Rule('I', min, max); }

    private static Rule enumeration(String... values) { return new Rule('S', 0, 0, values); }

    private static final class Rule {
        private final char type;
        private final int min;
        private final int max;
        private final List<String> values;

        private Rule(char type, int min, int max, String... values) {
            this.type = type;
            this.min = min;
            this.max = max;
            this.values = Arrays.asList(values);
        }

        private JsonPrimitive scalar(String value) {
            switch (type) {
                case 'B':
                    if ("true".equalsIgnoreCase(value)) return new JsonPrimitive(true);
                    if ("false".equalsIgnoreCase(value)) return new JsonPrimitive(false);
                    return null;
                case 'I':
                    try {
                        return checkedInteger(Integer.parseInt(value));
                    } catch (NumberFormatException invalid) {
                        return null;
                    }
                default:
                    return values.contains(value) ? new JsonPrimitive(value) : null;
            }
        }

        private JsonPrimitive archiveValue(JsonElement element) {
            if (!element.isJsonPrimitive()) return null;
            JsonPrimitive value = element.getAsJsonPrimitive();
            switch (type) {
                case 'B':
                    return value.isBoolean() ? value : null;
                case 'I':
                    if (!value.isNumber()) return null;
                    try {
                        return checkedInteger(value.getAsBigDecimal().intValueExact());
                    } catch (ArithmeticException | NumberFormatException invalid) {
                        return null;
                    }
                default:
                    return value.isString() ? scalar(value.getAsString()) : null;
            }
        }

        private JsonPrimitive checkedInteger(int value) {
            return value >= min && value <= max ? new JsonPrimitive(value) : null;
        }
    }

    private static final class Property {
        private final int start;
        private final int end;
        private final JsonPrimitive value;

        private Property(int start, int end, JsonPrimitive value) {
            this.start = start;
            this.end = end;
            this.value = value;
        }
    }

    private static final class Edit {
        private final Property property;
        private final String value;

        private Edit(Property property, String value) {
            this.property = property;
            this.value = value;
        }
    }
}
