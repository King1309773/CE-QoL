package dev.rlcraftceaddons.ceqol.sharedconfig;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.rlcraftceaddons.ceqol.sharedconfig.XaeroSettingsFormat.Text;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.rlcraftceaddons.ceqol.sharedconfig.XaeroSettingsFormat.finiteNumber;
import static dev.rlcraftceaddons.ceqol.sharedconfig.XaeroSettingsFormat.keys;
import static dev.rlcraftceaddons.ceqol.sharedconfig.XaeroSettingsFormat.object;
import static dev.rlcraftceaddons.ceqol.sharedconfig.XaeroSettingsFormat.string;

/** Client preferences for the profiled config layout used by Xaero on Forge 1.12.2. */
public final class XaeroSettingsCodec {
    private static final Pattern PROPERTY = Pattern.compile("(?m)^[ \t]*([a-z][a-z0-9_]*)[ \t]*=[ \t]*([^\\r\\n]*)");
    private static final Pattern PROFILE_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Pattern DEVICE_NAME = Pattern.compile("(?i)CON|PRN|AUX|NUL|COM[0-9]|LPT[0-9]");
    private static final Pattern INTEGER = Pattern.compile("-?(?:0|[1-9][0-9]{0,9})");
    private static final Pattern ITEM_ID = Pattern.compile("-|[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern MODULE = Pattern.compile("(?m)^module;[^\\r\\n]*");
    private static final Pattern MODULE_FIELD = Pattern.compile("(?<=;)([A-Za-z]+)=([^;]*)(?=;|$)");
    private static final String MINIMAP_MODULE = "xaerominimap:minimap";
    private static final Set<String> HUD_FIELDS = keys("x y centered fromRight fromBottom flippedVer flippedHor");
    private static final Pattern INFO_ID = Pattern.compile("[a-z0-9_.-]{1,100}");
    private static final Pattern INFO_ORDER = Pattern.compile("(?m)^infoDisplayOrder:([^\\r\\n]*)");
    private static final Pattern INFO_ROW = Pattern.compile("(?m)^infoDisplay:([a-z0-9_.-]+):([^\\r\\n]*)");

    private static final Set<String> MINIMAP_PRIMARY = keys(
            "update_notifications debug_entity_icons debug_entity_variant_ids");
    private static final Set<String> WORLD_MAP_PRIMARY = keys(
            "update_notifications png_export_in_multiple_images png_export_night png_export_scale_down_square "
            + "png_export_highlights display_disabled_waypoints close_waypoints_after_hopping "
            + "only_display_current_map_waypoints max_loaded_regions");
    private static final Set<String> MINIMAP_PROFILE = keys(
            "display_minimap minimap_item minimap_ui_scale display_radar radar_dots_style radar_smooth_dots "
            + "radar_name_scale radar_main_entity radar_main_dot_size radar_hide_invisible_entities "
            + "minimap_arrow_scale minimap_arrow_color minimap_arrow_opacity tracked_players_on_minimap "
            + "tracked_players_in_world tracked_player_minimap_icon_scale tracked_player_world_icon_scale "
            + "tracked_player_world_name_scale waypoints_in_world waypoints_on_minimap waypoints_all_sets "
            + "deathpoints old_deathpoints delete_reached_deathpoints switch_auto_waypoints_on_death "
            + "waypoint_icon_scale_in_world waypoint_name_scale_in_world waypoint_close_scale_in_world "
            + "waypoint_distance_scale_in_world multiple_waypoints_info waypoint_distance_in_world "
            + "waypoint_distance_in_menu waypoint_name_in_world waypoint_short_distance_in_world "
            + "waypoint_vertical_pointing_angle waypoint_horizontal_pointing_angle waypoint_max_distance "
            + "waypoint_max_distance_dimension_scale waypoint_min_distance_in_world "
            + "waypoint_convert_distance_to_km_at waypoint_distance_precision waypoint_opacity_in_world "
            + "waypoint_opacity_on_minimap waypoint_icon_scale_on_minimap new_waypoints_to_bottom hide_world_names "
            + "minimap_compass_over_everything hide_waypoint_coordinates minimap_compass_location "
            + "minimap_compass_shadow_color minimap_compass_north_shadow_color minimap_compass_scale "
            + "minimap_block_colors minimap_biomes_in_vanilla_colors minimap_auto_cave_mode "
            + "minimap_cave_mode_depth minimap_legible_cave_maps minimap_cave_mode_toggle_timer "
            + "minimap_biome_blending minimap_display_world_map_chunks minimap_terrain_depth minimap_terrain_slopes "
            + "minimap_display_redstone minimap_display_flowers minimap_block_transparency "
            + "minimap_display_stained_glass minimap_adjust_height_for_short_blocks minimap_anti_aliasing "
            + "minimap_size minimap_shape minimap_north_locked minimap_zoom minimap_further_zoomout "
            + "minimap_cave_mode_extra_zoom minimap_enlarged_zoom minimap_centered_when_enlarged "
            + "keep_enlarged_minimap_unlocked minimap_lighting minimap_opacity minimap_frame minimap_frame_color "
            + "hide_minimap_under_screen hide_minimap_under_f3 boss_health_push_box potion_effect_push_box "
            + "minimap_chunk_grid minimap_chunk_grid_line_width minimap_slime_chunks "
            + "minimap_open_slime_chunks_screen minimap_light_overlay_type minimap_light_overlay_max_light "
            + "minimap_light_overlay_min_light minimap_light_overlay_color minimap_display_opac_claims "
            + "minimap_opac_claim_fill_opacity minimap_opac_claim_border_opacity minimap_display_opac_current_claim "
            + "minimap_info_display_background_opacity minimap_info_display_alignment hud_render_layer "
            + "minimap_undiscovered_opacity discovered_waystone_waypoints other_waystone_waypoints");
    private static final Set<String> WORLD_MAP_PROFILE = keys(
            "lighting block_colors load_new_chunks update_chunks terrain_depth terrain_slopes footsteps "
            + "display_coordinates waypoints render_waypoints waypoint_backgrounds waypoint_scale biome_blending "
            + "biome_colors_in_vanilla minimum_zoom_for_local_waypoints adjust_height_for_short_blocks "
            + "display_flowers display_stained_glass cave_mode_depth legible_cave_maps auto_cave_mode "
            + "cave_mode_toggle_timer default_cave_mode_type display_cave_mode_start map_writing_distance "
            + "display_player_as_arrow opening_animation arrow_color display_zoom display_hovered_biome zoom_buttons "
            + "detect_ambiguous_y display_opac_claims opac_claims_border_opacity opac_claims_fill_opacity map_item "
            + "display_minimap_radar display_tracked_players unlimited_zoom_in unlimited_zoom_out skip_world_render "
            + "display_server_chunk_radius force_fast_map_writing display_map_distances "
            + "convert_map_distances_to_km_at map_distance_precision");

    private XaeroSettingsCodec() {
    }

    public static SettingsCodec minimapClient() {
        return new ScalarCodec(text -> properties(text, MINIMAP_PRIMARY));
    }

    public static SettingsCodec worldMapClient() {
        return new ScalarCodec(text -> properties(text, WORLD_MAP_PRIMARY));
    }

    public static SettingsCodec minimapProfile() {
        return new ScalarCodec(text -> properties(text, MINIMAP_PROFILE));
    }

    public static SettingsCodec worldMapProfile() {
        return new ScalarCodec(text -> properties(text, WORLD_MAP_PROFILE));
    }

    public static SettingsCodec hudLayout() {
        return new ScalarCodec(XaeroSettingsCodec::moduleFields);
    }

    public static SettingsCodec infoDisplay() {
        return new InfoCodec();
    }

    public static SettingsCodec radarCategories() {
        return new XaeroRadarSettingsCodec();
    }

    public static String activeProfile(byte[] clientCfg) throws IOException {
        Field field = properties(new Text(clientCfg).body, keys("current_profile")).get("current_profile");
        if (field == null) {
            return "default";
        }
        if (!validProfileName(field.value)) {
            throw new IOException("Invalid Xaero active profile name");
        }
        return field.value;
    }

    static boolean validProfileName(String name) {
        return PROFILE_ID.matcher(name).matches() && !DEVICE_NAME.matcher(name).matches();
    }

    private static Map<String, Field> properties(String text, Set<String> allowed) throws IOException {
        Map<String, Field> fields = new LinkedHashMap<>();
        Matcher matcher = PROPERTY.matcher(text);
        while (matcher.find()) {
            String key = matcher.group(1);
            if (allowed.contains(key)) {
                putField(fields, key, new Field(matcher.group(2), matcher.start(2)));
            }
        }
        return fields;
    }

    private static Map<String, Field> moduleFields(String text) throws IOException {
        Matcher module = MODULE.matcher(text);
        Map<String, Field> fields = new LinkedHashMap<>();
        boolean found = false;
        while (module.find()) {
            List<String> parts = Arrays.asList(module.group().split(";", -1));
            if (!parts.contains("id=" + MINIMAP_MODULE)) {
                continue;
            }
            if (found || parts.stream().filter(part -> part.startsWith("id=")).count() != 1) {
                throw new IOException("Ambiguous Xaero minimap HUD module");
            }
            found = true;
            Matcher values = MODULE_FIELD.matcher(module.group());
            while (values.find()) {
                String key = values.group(1);
                if (HUD_FIELDS.contains(key)) {
                    putField(fields, key, new Field(values.group(2), module.start() + values.start(2)));
                }
            }
        }
        return fields;
    }

    private static void putField(Map<String, Field> fields, String key, Field field) throws IOException {
        if (fields.put(key, field) != null) {
            throw new IOException("Duplicate Xaero setting: " + key);
        }
    }

    private static JsonPrimitive scalar(String key, String value) {
        if ("true".equals(value) || "false".equals(value)) {
            return "x".equals(key) || "y".equals(key) ? null : new JsonPrimitive(Boolean.valueOf(value));
        }
        if (HUD_FIELDS.contains(key) && !"x".equals(key) && !"y".equals(key)) {
            return null;
        }
        if (integer(value)) {
            return new JsonPrimitive(Integer.valueOf(value));
        }
        if (key.endsWith("_item") && value.length() <= 256 && ITEM_ID.matcher(value).matches()) {
            return new JsonPrimitive(value);
        }
        if (!HUD_FIELDS.contains(key) && finiteNumber(value)) {
            try {
                return new JsonPrimitive(new BigDecimal(value));
            } catch (NumberFormatException invalidScale) {
                return null;
            }
        }
        return null;
    }

    private static boolean integer(String value) {
        if (!INTEGER.matcher(value).matches()) {
            return false;
        }
        long parsed = Long.parseLong(value);
        return parsed >= Integer.MIN_VALUE && parsed <= Integer.MAX_VALUE;
    }

    private static boolean fits(String key, JsonPrimitive current, String currentToken, JsonElement setting,
            boolean restoring) {
        if (current == null || setting == null || !setting.isJsonPrimitive()) {
            return false;
        }
        JsonPrimitive value = setting.getAsJsonPrimitive();
        JsonPrimitive safe = scalar(key, value.getAsString());
        if (safe == null) {
            return false;
        }
        if (current.isBoolean()) {
            return value.isBoolean() && safe.isBoolean();
        }
        if (current.isString()) {
            return value.isString() && safe.isString();
        }
        return value.isNumber() && safe.isNumber()
                && (restoring || !integer(currentToken) || integer(value.getAsString()));
    }

    @FunctionalInterface
    private interface Fields {
        Map<String, Field> read(String text) throws IOException;
    }

    private static final class ScalarCodec implements SettingsCodec {
        private final Fields reader;

        ScalarCodec(Fields reader) {
            this.reader = reader;
        }

        @Override
        public JsonObject capture(byte[] bytes) throws IOException {
            JsonObject result = new JsonObject();
            for (Map.Entry<String, Field> entry : reader.read(new Text(bytes).body).entrySet()) {
                JsonPrimitive value = scalar(entry.getKey(), entry.getValue().value);
                if (value != null) {
                    result.add(entry.getKey(), value);
                }
            }
            return result;
        }

        @Override
        public Merge merge(byte[] target, JsonObject saved) throws IOException {
            return merge(target, saved, false);
        }

        @Override
        public Merge undo(byte[] target, JsonObject original, JsonObject applied, JsonObject reviewed) throws IOException {
            return SettingsUndo.undo(this, target, original, applied, reviewed,
                    (bytes, patch) -> merge(bytes, patch, true));
        }

        private Merge merge(byte[] target, JsonObject saved, boolean restoring) throws IOException {
            Text text = new Text(target);
            Map<String, Field> fields = reader.read(text.body);
            List<Edit> edits = new ArrayList<>();
            int skipped = 0;
            for (Map.Entry<String, JsonElement> entry : saved.entrySet()) {
                String key = entry.getKey();
                Field field = fields.get(key);
                JsonPrimitive current = field == null ? null : scalar(key, field.value);
                if (field == null || !fits(key, current, field.value, entry.getValue(), restoring)) {
                    skipped++;
                } else if (!current.equals(entry.getValue())) {
                    edits.add(new Edit(field, key, entry.getValue().getAsString()));
                }
            }
            return mergeEdits(text, target, edits, skipped);
        }
    }

    private static final class InfoCodec implements SettingsCodec {
        @Override
        public JsonObject capture(byte[] bytes) throws IOException {
            Text text = new Text(bytes);
            JsonObject result = new JsonObject();
            Field order = order(text.body);
            List<String> ids = order == null ? null : infoIds(order.value);
            if (ids != null) {
                JsonArray orderIds = new JsonArray();
                ids.forEach(orderIds::add);
                result.add("order", orderIds);
            }
            JsonObject entries = new JsonObject();
            rows(text.body).forEach((id, row) -> {
                if (validInfoRow(row.value)) {
                    entries.addProperty(id, row.value);
                }
            });
            if (entries.entrySet().size() > 0) {
                result.add("entries", entries);
            }
            return result;
        }

        @Override
        public Merge merge(byte[] target, JsonObject saved) throws IOException {
            Text text = new Text(target);
            Map<String, Field> fields = rows(text.body);
            List<Edit> edits = new ArrayList<>();
            int skipped = 0;
            if (saved.has("order")) {
                Field field = order(text.body);
                List<String> current = field == null ? null : infoIds(field.value);
                List<String> previous = infoIds(saved.get("order"));
                if (current == null || previous == null) {
                    skipped++;
                } else {
                    List<String> shared = new ArrayList<>(previous);
                    shared.retainAll(current);
                    skipped += previous.size() - shared.size();
                    List<String> next = new ArrayList<>(current);
                    int index = 0;
                    for (int slot = 0; slot < current.size(); slot++) {
                        if (shared.contains(current.get(slot))) {
                            next.set(slot, shared.get(index++));
                        }
                    }
                    if (!next.equals(current)) {
                        edits.add(new Edit(field, "infoDisplayOrder", String.join(":", next)));
                    }
                }
            }
            if (saved.has("entries")) {
                JsonObject entries = object(saved.get("entries"));
                if (entries == null) {
                    skipped++;
                } else {
                    for (Map.Entry<String, JsonElement> entry : entries.entrySet()) {
                        Field field = fields.get(entry.getKey());
                        String proposed = string(entry.getValue());
                        if (field == null || !compatibleInfoRow(field.value, proposed)) {
                            skipped++;
                        } else if (!field.value.equals(proposed)) {
                            edits.add(new Edit(field, "infoDisplay:" + entry.getKey(), proposed));
                        }
                    }
                }
            }
            return mergeEdits(text, target, edits, skipped);
        }

        private static Map<String, Field> rows(String text) throws IOException {
            Matcher matcher = INFO_ROW.matcher(text);
            Map<String, Field> result = new LinkedHashMap<>();
            while (matcher.find()) {
                putField(result, matcher.group(1), new Field(matcher.group(2), matcher.start(2)));
            }
            return result;
        }

        private static Field order(String text) throws IOException {
            Matcher matcher = INFO_ORDER.matcher(text);
            if (!matcher.find()) {
                return null;
            }
            Field field = new Field(matcher.group(1), matcher.start(1));
            if (matcher.find()) {
                throw new IOException("Duplicate Xaero information display order");
            }
            return field;
        }

        private static boolean validInfoRow(String row) {
            if (row == null || row.length() > 64) {
                return false;
            }
            String[] parts = row.split(":", -1);
            return parts.length == 3 && (bool(parts[0]) || integer(parts[0]))
                    && integer(parts[1]) && integer(parts[2]);
        }

        private static boolean compatibleInfoRow(String current, String proposed) {
            return validInfoRow(current) && validInfoRow(proposed)
                    && bool(current.substring(0, current.indexOf(':'))) == bool(proposed.substring(0, proposed.indexOf(':')));
        }

        private static boolean bool(String token) {
            return "true".equals(token) || "false".equals(token);
        }

        private static List<String> infoIds(String value) {
            return value.isEmpty() ? new ArrayList<>() : checkedIds(Arrays.asList(value.split(":", -1)));
        }

        private static List<String> infoIds(JsonElement value) {
            if (!value.isJsonArray()) {
                return null;
            }
            List<String> ids = new ArrayList<>();
            value.getAsJsonArray().forEach(entry -> ids.add(string(entry)));
            return checkedIds(ids);
        }

        private static List<String> checkedIds(List<String> ids) {
            Set<String> unique = new LinkedHashSet<>();
            for (String id : ids) {
                if (id == null || !INFO_ID.matcher(id).matches() || !unique.add(id)) {
                    return null;
                }
            }
            return ids;
        }
    }

    private static final class Field {
        final String value;
        final int start;

        Field(String raw, int start) {
            this.value = raw.trim();
            this.start = start + (value.isEmpty() ? raw.length() : raw.indexOf(value));
        }
    }

    private static final class Edit {
        final Field field;
        final String key;
        final String value;

        Edit(Field field, String key, String value) {
            this.field = field;
            this.key = key;
            this.value = value;
        }
    }

    private static SettingsCodec.Merge mergeEdits(Text text, byte[] original, List<Edit> edits, int skipped) {
        List<String> changes = new ArrayList<>();
        if (edits.isEmpty()) {
            return new SettingsCodec.Merge(original, changes, skipped);
        }
        StringBuilder next = new StringBuilder(text.body);
        edits.sort(Comparator.comparingInt((Edit edit) -> edit.field.start).reversed());
        for (Edit edit : edits) {
            next.replace(edit.field.start, edit.field.start + edit.field.value.length(), edit.value);
            changes.add(edit.key);
        }
        changes.sort(String::compareTo);
        return new SettingsCodec.Merge(text.encode(next.toString()), changes, skipped);
    }
}
