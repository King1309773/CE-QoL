package dev.rlcraftceaddons.ceqol.sharedconfig;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.Test;

import static org.junit.Assert.*;

public class XaeroSettingsCodecTest {
    @Test
    public void activeProfileDefaultsOnlyWhenMissing() throws IOException {
        assertEquals("default", XaeroSettingsCodec.activeProfile(bytes("# generated\nupdate_notifications = true\n")));
        assertEquals("map-2_work", XaeroSettingsCodec.activeProfile(bytes("\uFEFFcurrent_profile = map-2_work\r\n")));
        rejectsProfile("current_profile = ../outside");
        rejectsProfile("current_profile = ");
        rejectsProfile("current_profile = NUL");
        rejectsProfile("current_profile = One\ncurrent_profile = Two");
    }

    @Test
    public void minimapProfileOnlyChangesMatchingPersonalValues() throws IOException {
        SettingsCodec codec = XaeroSettingsCodec.minimapProfile();
        JsonObject saved = codec.capture(bytes("display_minimap = false\r\nminimap_size = 165\r\n"
                + "minimap_item = minecraft:compass\r\nminimap_north_locked = true\r\n"
                + "ignore_enforcement_if_edit_permission = true\r\ndefault_waypoint_teleport_format = /say example\r\n"
                + "unrecognized = 1\r\n"));
        assertEquals(4, saved.entrySet().size());
        String target = "# new pack\r\ndisplay_minimap = true\r\nminimap_size = 180\r\nminimap_item = -\r\n"
                + "only_in_new_pack = 42\r\nignore_enforcement_if_edit_permission = false";
        saved.addProperty("default_waypoint_teleport_format", "/say example");
        SettingsCodec.Merge merged = codec.merge(bytes(target), saved);
        assertEquals(target.replace("= true", "= false").replace("= 180", "= 165")
                .replace("minimap_item = -", "minimap_item = minecraft:compass"), text(merged.bytes));
        assertEquals(3, merged.changes.size());
        assertEquals(2, merged.skipped);
    }

    @Test
    public void primaryClientsKeepProfileRoutingAndTransientState() throws IOException {
        String source = "current_profile = home\nupdate_notifications = false\n"
                + "differentiate_by_server_address = false\nreload_viewed = true\nglobal_version = 8\n"
                + "display_disabled_waypoints = true\n";
        JsonObject minimap = XaeroSettingsCodec.minimapClient().capture(bytes(source));
        assertEquals(1, minimap.entrySet().size());
        JsonObject worldMap = XaeroSettingsCodec.worldMapClient().capture(bytes(source));
        assertEquals(2, worldMap.entrySet().size());
        assertFalse(worldMap.has("current_profile"));
        assertFalse(worldMap.has("differentiate_by_server_address"));
        assertFalse(worldMap.has("reload_viewed"));
        JsonObject profile = XaeroSettingsCodec.worldMapProfile().capture(bytes("lighting = false\n"
                + "display_zoom = true\ndefault_map_teleport_command_format = /say example\n"
                + "map_teleport_allowed = true\ncave_mode_allowed_dimensions = []\n"));
        assertEquals(2, profile.entrySet().size());
    }

    @Test
    public void matchingValuesAreNoOpAndIncompatibleValuesAreSkipped() throws IOException {
        SettingsCodec codec = XaeroSettingsCodec.minimapProfile();
        byte[] target = bytes("\uFEFF# line\r\nminimap_size = 165  \r\ndisplay_minimap = true\n");
        JsonObject saved = codec.capture(target);
        saved.addProperty("display_minimap", 1);
        saved.addProperty("minimap_opacity", "bad\nminimap_size=0");
        SettingsCodec.Merge merged = codec.merge(target, saved);
        assertArrayEquals(target, merged.bytes);
        assertTrue(merged.changes.isEmpty());
        assertEquals(2, merged.skipped);
    }

    @Test
    public void hudOnlyChangesCoordinatesAndAnchoringForMinimapModule() throws IOException {
        SettingsCodec codec = XaeroSettingsCodec.hudLayout();
        String target = "module;id=other:widget;x=9;y=5;\n"
                + "module;id=xaerominimap:minimap;x=40;y=50;fromRight=false;newField=true;\n"
                + "serverSlimeSeed:server:22\n";
        JsonObject saved = codec.capture(bytes("module;id=xaerominimap:minimap;x=-4;y=2;fromRight=true;fake=7;\n"));
        assertEquals(3, saved.entrySet().size());
        SettingsCodec.Merge merged = codec.merge(bytes(target), saved);
        assertEquals(target.replace("x=40;y=50;fromRight=false", "x=-4;y=2;fromRight=true"), text(merged.bytes));
        assertEquals(3, merged.changes.size());
    }

    @Test
    public void ambiguousHudModuleIdCannotChangeAnotherModule() throws IOException {
        SettingsCodec codec = XaeroSettingsCodec.hudLayout();
        String target = "module;id=other:widget;id=xaerominimap:minimap;x=40;y=50;\n";
        JsonObject saved = codec.capture(bytes("module;id=xaerominimap:minimap;x=2;y=4;\n"));
        try {
            codec.merge(bytes(target), saved);
            fail("Ambiguous HUD module accepted");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("module"));
        }
    }

    @Test
    public void impossibleNumericValuesAreNotCaptured() throws IOException {
        JsonObject saved = XaeroSettingsCodec.minimapProfile().capture(bytes(
                "minimap_arrow_scale = 1e99\n"
                        + "radar_name_scale = 0e987654321987654321987654321\n"
                        + "minimap_opacity = 80\n"));
        assertEquals(1, saved.entrySet().size());
        assertEquals(80, saved.get("minimap_opacity").getAsInt());
    }

    @Test
    public void infoDisplayKeepsNewRowsAndOrderSlots() throws IOException {
        SettingsCodec codec = XaeroSettingsCodec.infoDisplay();
        String target = "infoDisplayOrder:coords:new_display:weather\r\n"
                + "infoDisplay:coords:false:15:-1\r\ninfoDisplay:new_display:true:15:0\r\n"
                + "infoDisplay:weather:false:15:-1\r\nextension:keep\r\n";
        JsonObject saved = codec.capture(bytes("infoDisplayOrder:weather:coords:removed\n"
                + "infoDisplay:weather:true:5:7\ninfoDisplay:coords:true:3:-1\ninfoDisplay:removed:1:0:0\n"));
        SettingsCodec.Merge merged = codec.merge(bytes(target), saved);
        assertEquals(target.replace("coords:new_display:weather", "weather:new_display:coords")
                .replace("coords:false:15:-1", "coords:true:3:-1")
                .replace("weather:false:15:-1", "weather:true:5:7"), text(merged.bytes));
        assertEquals(3, merged.changes.size());
        assertTrue(merged.skipped > 0);
    }

    @Test
    public void radarKeepsPackRulesAndAddsFullyValidatedPersonalCategory() throws IOException {
        SettingsCodec codec = XaeroSettingsCodec.radarCategories();
        String target = radar("root", true, "anything", "true",
                radar("Pack", true, "players", "true", radar("New", true, "items", "true", "")));
        JsonObject saved = codec.capture(bytes(radar("root", true, "anything", "true",
                radar("Pack", true, "anything", "false", "") + ","
                        + radar("Old Pack", true, "items", "false", "") + ","
                        + radar("Personal", false, "hostile", "true", ""))));
        JsonObject merged = new JsonParser().parse(text(codec.merge(bytes(target), saved).bytes)).getAsJsonObject();
        JsonArray children = merged.getAsJsonArray("subCategories");
        assertEquals(2, children.size());
        JsonObject pack = children.get(0).getAsJsonObject();
        assertEquals("players", pack.get("hardInclude").getAsString());
        assertFalse(pack.getAsJsonObject("settingOverrides").get("displayed").getAsBoolean());
        assertEquals("New", pack.getAsJsonArray("subCategories").get(0).getAsJsonObject().get("name").getAsString());
        assertEquals("Personal", children.get(1).getAsJsonObject().get("name").getAsString());
    }

    @Test
    public void duplicateRadarJsonKeyIsRejected() throws IOException {
        try {
            XaeroSettingsCodec.radarCategories().capture(bytes("{\"name\":\"first\",\"name\":\"second\"}"));
            fail("Duplicate key accepted");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("name"));
        }
    }

    private static String radar(String name, boolean protectedRule, String filter, String visible, String children) {
        return "{\"name\":\"" + name + "\",\"protection\":" + protectedRule + ",\"hardInclude\":\"" + filter
                + "\",\"includeList\":[],\"includeListInSuperCategory\":true,\"excludeMode\":\"ONLY\",\"excludeList\":[],"
                + "\"settingOverrides\":{\"displayed\":" + visible + "},\"subCategories\":[" + children + "]}";
    }

    private static void rejectsProfile(String options) throws IOException {
        try {
            XaeroSettingsCodec.activeProfile(bytes(options));
            fail("Invalid profile accepted");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("profile"));
        }
    }

    private static byte[] bytes(String text) { return text.getBytes(StandardCharsets.UTF_8); }

    private static String text(byte[] bytes) { return new String(bytes, StandardCharsets.UTF_8); }
}
