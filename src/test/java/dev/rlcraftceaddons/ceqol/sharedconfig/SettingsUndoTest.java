package dev.rlcraftceaddons.ceqol.sharedconfig;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

import static org.junit.Assert.*;

public class SettingsUndoTest {
    @Test
    public void reversesOnlyTheForgeValuesApprovedAndStillUnchanged() throws Exception {
        SettingsCodec codec = ForgeSettingsCodec.firstAid();
        byte[] original = bytes("general {\r\n    B:hardMode=false\r\n    overlay {\r\n"
                + "        I:xOffset=1\r\n        I:yOffset=2\r\n    }\r\n}\r\n");
        JsonObject saved = new JsonObject();
        saved.addProperty("general.overlay.xOffset", 10);
        saved.addProperty("general.overlay.yOffset", 20);
        byte[] applied = codec.merge(original, saved).bytes;
        byte[] reviewed = bytes(text(applied).replace("yOffset=20", "yOffset=21"));
        byte[] latest = bytes("# target comments\r\n" + text(applied).replace("hardMode=false", "hardMode=true"));

        SettingsCodec.Merge result = undo(codec, original, applied, reviewed, latest);
        assertEquals(Collections.singletonList("general.overlay.xOffset"), result.changes);
        assertEquals(1, result.skipped);
        assertArrayEquals(bytes(text(latest).replace("xOffset=10", "xOffset=1")), result.bytes);
    }

    @Test
    public void nestedJsonReversesListsAndUneditedSettingsWithoutReplacingTheirSection() throws Exception {
        SettingsCodec codec = JsonSettingsCodec.debrisClient();
        byte[] original = bytes("{\"热键\":{\"binding\":{\"main\":\"F1\",\"extra\":true}},"
                + "\"列表\":{\"filtered\":[\"a\"]},\"untouched\":\"keep\"}");
        byte[] applied = codec.merge(original, codec.capture(bytes("{\"热键\":{\"binding\":{"
                + "\"main\":\"F2\",\"extra\":false}},\"列表\":{\"filtered\":[\"b\"]}}"))).bytes;
        byte[] latest = bytes(text(applied).replace("\"F2\"", "\"F3\"").replace("\"keep\"", "\"new\""));
        SettingsCodec.Merge result = undo(codec, original, applied, applied, latest);
        JsonObject root = JsonSettingsCodec.readObject(result.bytes);
        JsonObject binding = root.getAsJsonObject("热键").getAsJsonObject("binding");
        assertEquals("F3", binding.get("main").getAsString());
        assertTrue(binding.get("extra").getAsBoolean());
        assertEquals("a", root.getAsJsonObject("列表").getAsJsonArray("filtered").get(0).getAsString());
        assertEquals("new", root.get("untouched").getAsString());
        assertEquals(2, result.changes.size());
        assertEquals(1, result.skipped);
    }

    @Test
    public void decimalGuardsDistinguishNumbersThatRoundToTheSameDouble() throws Exception {
        SettingsCodec codec = JsonSettingsCodec.debrisClient();
        byte[] original = bytes("{\"值\":{\"precision\":9007199254740990}}");
        byte[] applied = bytes("{\"值\":{\"precision\":9007199254740992}}");
        byte[] current = bytes("{\"值\":{\"precision\":9007199254740993}}");
        SettingsCodec.Merge result = undo(codec, original, applied, applied, current);
        assertTrue(result.changes.isEmpty());
        assertEquals(1, result.skipped);
        assertArrayEquals(current, result.bytes);
    }

    @Test
    public void jsonUndoRestoresAFractionReplacedByAnInteger() throws Exception {
        SettingsCodec codec = JsonSettingsCodec.debrisClient();
        byte[] original = bytes("{\"值\":{\"opacity\":0.5}}");
        byte[] desired = bytes("{\"值\":{\"opacity\":1}}");
        SettingsCodec.Merge applied = codec.merge(original, codec.capture(desired));
        assertEquals(Collections.singletonList("值 / opacity"), applied.changes);
        assertTrue(codec.merge(applied.bytes, codec.capture(original)).changes.isEmpty());

        SettingsCodec.Merge restored = undo(codec, original, applied.bytes, applied.bytes, applied.bytes);
        assertEquals(applied.changes, restored.changes);
        assertEquals(codec.capture(original), codec.capture(restored.bytes));
    }

    @Test
    public void minimapUndoRestoresAFractionReplacedByAnInteger() throws Exception {
        SettingsCodec codec = XaeroSettingsCodec.minimapProfile();
        byte[] original = bytes("minimap_opacity = 0.5\r\n");
        byte[] desired = bytes("minimap_opacity = 1\r\n");
        SettingsCodec.Merge applied = codec.merge(original, codec.capture(desired));
        assertEquals(Collections.singletonList("minimap_opacity"), applied.changes);
        assertTrue(codec.merge(applied.bytes, codec.capture(original)).changes.isEmpty());

        SettingsCodec.Merge restored = undo(codec, original, applied.bytes, applied.bytes, applied.bytes);
        assertEquals(applied.changes, restored.changes);
        assertArrayEquals(original, restored.bytes);
    }

    @Test
    public void minimapTextKeepsAnEditedPositionAndReversesItsUntouchedAnchor() throws Exception {
        SettingsCodec codec = XaeroSettingsCodec.hudLayout();
        byte[] original = bytes("module;id=xaerominimap:minimap;x=4;fromRight=false;\n");
        byte[] applied = bytes("module;id=xaerominimap:minimap;x=14;fromRight=true;\n");
        byte[] current = bytes("module;id=xaerominimap:minimap;x=50;fromRight=true;\n");
        SettingsCodec.Merge result = undo(codec, original, applied, applied, current);
        assertEquals(Collections.singletonList("fromRight"), result.changes);
        assertEquals(1, result.skipped);
        assertEquals("module;id=xaerominimap:minimap;x=50;fromRight=false;\n", text(result.bytes));
    }

    @Test
    public void infoDisplaySkipsAMissingRowAndAnEditedOrderButRestoresAnIndependentRow() throws Exception {
        SettingsCodec codec = XaeroSettingsCodec.infoDisplay();
        byte[] original = bytes("infoDisplayOrder:a:b\ninfoDisplay:a:false:15:0\ninfoDisplay:b:false:1:1\n");
        byte[] applied = bytes("infoDisplayOrder:b:a\ninfoDisplay:a:true:0:0\ninfoDisplay:b:true:5:7\n");
        byte[] current = bytes("infoDisplayOrder:b:new:a\ninfoDisplay:b:true:5:7\ninfoDisplay:new:true:2:2\n");
        SettingsCodec.Merge result = undo(codec, original, applied, applied, current);
        assertEquals(Collections.singletonList("infoDisplay:b"), result.changes);
        assertEquals(2, result.skipped);
        assertEquals(text(current).replace("b:true:5:7", "b:false:1:1"), text(result.bytes));
    }

    @Test
    public void radarRestoresExistingOptionsAndRemovesOnlyATrulyUntouchedAddition() throws Exception {
        SettingsCodec codec = XaeroSettingsCodec.radarCategories();
        String base = radar("Pack", true, "\"displayed\":true,\"names\":1", "");
        byte[] original = bytes(radar("root", true, "", base));
        byte[] desired = bytes(radar("root", true, "\"iconScale\":2",
                radar("Pack", true, "\"displayed\":false,\"names\":2", "") + ","
                        + radar("Untouched", false, "\"displayed\":true", "") + ","
                        + radar("Edited", false, "\"displayed\":true", "")));
        byte[] applied = codec.merge(original, codec.capture(desired)).bytes;
        JsonObject current = JsonSettingsCodec.readObject(applied);
        JsonArray children = current.getAsJsonArray("subCategories");
        children.get(0).getAsJsonObject().getAsJsonObject("settingOverrides").addProperty("names", 3);
        children.get(2).getAsJsonObject().addProperty("futureData", 42);
        children.add(JsonSettingsCodec.readObject(bytes(radar("Later", false, "", ""))));
        byte[] live = bytes(current.toString());
        SettingsCodec.Merge result = undo(codec, original, applied, live, live);
        JsonObject restored = JsonSettingsCodec.readObject(result.bytes);
        assertFalse(restored.getAsJsonObject("settingOverrides").has("iconScale"));
        JsonArray retained = restored.getAsJsonArray("subCategories");
        assertEquals(3, retained.size());
        JsonObject pack = retained.get(0).getAsJsonObject().getAsJsonObject("settingOverrides");
        assertTrue(pack.get("displayed").getAsBoolean());
        assertEquals(3, pack.get("names").getAsInt());
        assertEquals(42, retained.get(1).getAsJsonObject().get("futureData").getAsInt());
        assertEquals("Later", retained.get(2).getAsJsonObject().get("name").getAsString());
        assertEquals(Arrays.asList("root / iconScale", "root / Pack / displayed", "root / Untouched"), result.changes);
        assertEquals(2, result.skipped);
    }

    @Test
    public void radarAdditionCannotBecomeEligibleAfterItsReview() throws Exception {
        SettingsCodec codec = XaeroSettingsCodec.radarCategories();
        byte[] original = bytes(radar("root", true, "", ""));
        byte[] desired = bytes(radar("root", true, "", radar("Personal", false, "", "")));
        byte[] applied = codec.merge(original, codec.capture(desired)).bytes;
        JsonObject reviewed = JsonSettingsCodec.readObject(applied);
        reviewed.getAsJsonArray("subCategories").get(0).getAsJsonObject().addProperty("newerExtension", true);
        SettingsCodec.Merge result = undo(codec, original, applied, bytes(reviewed.toString()), applied);
        assertEquals(1, result.skipped);
        assertTrue(result.changes.isEmpty());
        assertArrayEquals(applied, result.bytes);
    }

    private static SettingsCodec.Merge undo(SettingsCodec codec, byte[] original, byte[] applied, byte[] reviewed,
            byte[] latest) throws Exception {
        return codec.undo(latest, codec.capture(original), codec.capture(applied), codec.undoReview(reviewed));
    }

    private static String radar(String name, boolean protectedRule, String overrides, String children) {
        return "{\"name\":\"" + name + "\",\"protection\":" + protectedRule
                + ",\"hardInclude\":\"anything\",\"includeList\":[],\"includeListInSuperCategory\":true,"
                + "\"excludeMode\":\"ONLY\",\"excludeList\":[],\"settingOverrides\":{" + overrides + "},"
                + "\"subCategories\":[" + children + "]}";
    }

    private static byte[] bytes(String value) { return value.getBytes(StandardCharsets.UTF_8); }
    private static String text(byte[] bytes) { return new String(bytes, StandardCharsets.UTF_8); }
}
