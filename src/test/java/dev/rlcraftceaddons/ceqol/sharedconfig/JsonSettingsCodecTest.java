package dev.rlcraftceaddons.ceqol.sharedconfig;

import com.google.gson.JsonObject;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class JsonSettingsCodecTest {
    @Test
    public void bluesProfileNeverExportsOrRestoresTheLockSeed() throws Exception {
        SettingsCodec codec = JsonSettingsCodec.bluesClient();
        byte[] source = bytes("{\"功能开关\":{\"开锁世界种子\":\"private\",\"常驻潜行专精\":true},"
                + "\"调试\":{\"伤害调试:受击\":true},\"账户\":{\"token\":\"private\"}}");
        JsonObject captured = codec.capture(source);
        assertFalse(captured.getAsJsonObject("功能开关").has("开锁世界种子"));
        assertFalse(captured.has("账户"));
        assertTrue(captured.getAsJsonObject("调试").get("伤害调试:受击").getAsBoolean());

        JsonObject exported = JsonSettingsCodec.readObject(source);
        SettingsCodec.Merge result = codec.merge(bytes("{\"功能开关\":{\"开锁世界种子\":\"local\","
                + "\"常驻潜行专精\":false,\"新版设置\":true},\"账户\":{\"token\":\"local\"}}"), exported);
        JsonObject changed = JsonSettingsCodec.readObject(result.bytes);
        JsonObject options = changed.getAsJsonObject("功能开关");
        assertEquals("local", options.get("开锁世界种子").getAsString());
        assertEquals("local", changed.getAsJsonObject("账户").get("token").getAsString());
        assertTrue(options.get("常驻潜行专精").getAsBoolean());
        assertTrue(options.get("新版设置").getAsBoolean());
        assertEquals(1, result.changes.size());
        assertEquals(3, result.skipped);
    }

    @Test
    public void restoresHotkeyAndListsWithoutOverwritingUnrecognizedValuesOrTypes() throws Exception {
        SettingsCodec codec = JsonSettingsCodec.debrisClient();
        JsonObject saved = codec.capture(bytes("{\"热键\":{\"打开配置屏幕\":{\"keys\":\"F6\","
                + "\"settings\":{\"activate_on\":\"release\",\"allow_empty\":false,\"旧选项\":true}}},"
                + "\"列表\":{\"静音音效列表\":[\"minecraft:entity.cow.ambient\"],\"剔除粒子列表\":[]},"
                + "\"联动\":{\"调试X\":1.5,\"快速路径点\":\"true\"}}"));
        SettingsCodec.Merge result = codec.merge(bytes("{\"热键\":{\"打开配置屏幕\":{\"keys\":\"F7\","
                + "\"settings\":{\"activate_on\":\"press\",\"allow_empty\":true,\"新版选项\":false}}},"
                + "\"列表\":{\"静音音效列表\":[],\"剔除粒子列表\":[\"smoke\"]},"
                + "\"联动\":{\"调试X\":7,\"快速路径点\":false}}"), saved);
        JsonObject changes = JsonSettingsCodec.readObject(result.bytes);
        JsonObject hotkey = changes.getAsJsonObject("热键").getAsJsonObject("打开配置屏幕");
        assertEquals("F6", hotkey.get("keys").getAsString());
        JsonObject settings = hotkey.getAsJsonObject("settings");
        assertEquals("release", settings.get("activate_on").getAsString());
        assertFalse(settings.get("allow_empty").getAsBoolean());
        assertFalse(settings.get("新版选项").getAsBoolean());
        assertFalse(settings.has("旧选项"));
        assertEquals(1, changes.getAsJsonObject("列表").getAsJsonArray("静音音效列表").size());
        assertEquals(0, changes.getAsJsonObject("列表").getAsJsonArray("剔除粒子列表").size());
        assertEquals(7, changes.getAsJsonObject("联动").get("调试X").getAsInt());
        assertFalse(changes.getAsJsonObject("联动").get("快速路径点").getAsBoolean());
        assertEquals(3, result.skipped);
    }

    @Test
    public void keepsDebrisInventoryIndependentFromMainSettings() throws Exception {
        JsonObject source = JsonSettingsCodec.debrisInventory().capture(bytes("{\"值\":{\"切换预设\":true},"
                + "\"列表\":{\"白名单\":[\"minecraft:apple\"]},\"热键\":{\"移动\":{\"keys\":\"R\"}},"
                + "\"联动\":{\"附魔预览\":true}}"));
        assertEquals(3, source.entrySet().size());
        assertFalse(source.has("联动"));
    }

    @Test
    public void inventoryBaublesValidatesSlotsAlignmentsCoordinatesAndFlags() throws Exception {
        SettingsCodec codec = JsonSettingsCodec.inventoryBaubles();
        byte[] source = bytes("{\"AMULET\":{\"x\":2147483648,\"y\":19,\"halign\":\"MIDDLE\","
                + "\"valign\":\"LEFT\",\"enabled\":\"yes\",\"ignored\":42},\"FEET\":{\"x\":2}}");
        JsonObject saved = codec.capture(source);
        assertEquals(1, saved.entrySet().size());
        assertEquals(2, saved.getAsJsonObject("AMULET").entrySet().size());
        byte[] target = bytes("{\"AMULET\":{\"x\":1,\"y\":2,\"halign\":\"LEFT\","
                + "\"valign\":\"TOP\",\"enabled\":true,\"future\":null},\"HEAD\":{\"x\":0}}");
        SettingsCodec.Merge result = codec.merge(target, JsonSettingsCodec.readObject(source));
        JsonObject changed = JsonSettingsCodec.readObject(result.bytes);
        JsonObject amulet = changed.getAsJsonObject("AMULET");
        assertEquals(1, amulet.get("x").getAsInt());
        assertEquals(19, amulet.get("y").getAsInt());
        assertEquals("MIDDLE", amulet.get("halign").getAsString());
        assertEquals("TOP", amulet.get("valign").getAsString());
        assertTrue(amulet.get("enabled").getAsBoolean());
        assertTrue(amulet.get("future").isJsonNull());
        assertTrue(changed.has("HEAD"));
        assertFalse(changed.has("FEET"));
        assertEquals(2, result.changes.size());
        assertEquals(5, result.skipped);
    }

    @Test
    public void unchangedDocumentKeepsItsExactBytes() throws Exception {
        SettingsCodec codec = JsonSettingsCodec.debrisClient();
        byte[] bytes = bytes("{\r\n \"值\" : { \"铁砧等级显示\" : true }, \"metadata\": null\r\n}");
        SettingsCodec.Merge result = codec.merge(bytes, codec.capture(bytes));
        assertArrayEquals(bytes, result.bytes);
        assertTrue(result.changes.isEmpty());
        assertEquals(0, result.skipped);
    }

    @Test
    public void rejectsDuplicateKeysTrailingDataMalformedUtf8AndExcessiveNesting() throws Exception {
        for (byte[] input : Arrays.asList(bytes("{\"a\":{\"b\":1,\"b\":2}}"), bytes("{}{}"),
                bytes("[{}]"), bytes("{a: 1}"), new byte[]{'{', '"', 'a', '"', ':', '"', (byte) 0xC3, '"', '}'})) {
            reject(input);
        }
        String nested = "{}";
        for (int level = 0; level < 32; level++) nested = "{\"next\":" + nested + "}";
        assertTrue(JsonSettingsCodec.readObject(bytes(nested)).has("next"));
        for (int level = 0; level < 48; level++) nested = "{\"next\":" + nested + "}";
        reject(bytes(nested));
    }

    @Test
    public void rejectsNonstandardLiteralsAndUnescapedStringControls() throws Exception {
        for (String malformed : Arrays.asList("{\"a\":truE}", "{\"a\":FALSE}", "{\"a\":NULL}",
                "{\"a\":\"raw\nline\"}", "{\"a\":\"zero" + ((char) 0) + "byte\"}", "{\"a\":\"\\'\"}")) {
            reject(bytes(malformed));
        }
        JsonObject valid = JsonSettingsCodec.readObject(bytes("{\"name\":\"a\\\"b\\nc\",\"float\":1E2,\"flag\":true}"));
        assertEquals("a\"b\nc", valid.get("name").getAsString());
        assertEquals(100, valid.get("float").getAsInt());
        assertTrue(valid.get("flag").getAsBoolean());
    }

    private static void reject(byte[] input) throws Exception {
        try {
            JsonSettingsCodec.readObject(input);
            fail("Expected invalid JSON to be rejected");
        } catch (IOException expected) {
            // Disk data is rejected before a merge can write it.
        }
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
