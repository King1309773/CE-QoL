package dev.rlcraftceaddons.ceqol.sharedconfig;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ForgeSettingsCodecTest {
    @Test
    public void firstAidKeepsPackRulesCommentsBomAndCrLf() throws IOException {
        SettingsCodec codec = ForgeSettingsCodec.firstAid();
        JsonObject saved = codec.capture(bytes("general {\n"
                + " B:enableSoundSystem=false\n B:hardMode=true\n"
                + " overlay {\n  I:xOffset=-6\n  S:overlayMode=HEARTS\n  B:newPackFlag=true\n"
                + "  displaymode {\n   I:visibleDurationTicks=-1\n  }\n }\n}\n"));
        assertEquals(4, saved.entrySet().size());
        assertEquals("HEARTS", saved.get("general.overlay.overlayMode").getAsString());
        assertFalse(saved.get("general.enableSoundSystem").getAsBoolean());
        saved.addProperty("general.hardMode", true);

        byte[] target = bytes("\uFEFF# 客户端设置\r\n\r\n"
                + "general {\r\n    B:enableSoundSystem=true\r\n    B:hardMode=false\r\n"
                + "    S:example <\r\n        I:xOffset=81\r\n        }\r\n    >\r\n"
                + "    overlay {\r\n        # Keep destination comments\r\n"
                + "        I:xOffset=0\r\n        S:overlayMode=NUMBERS\r\n"
                + "        B:newPackFlag=false\r\n        displaymode {\r\n"
                + "            I:visibleDurationTicks=300\r\n        }\r\n    }\r\n}\r\n");
        SettingsCodec.Merge result = codec.merge(target, saved);
        assertEquals(1, result.skipped);
        assertEquals(Arrays.asList("general.enableSoundSystem", "general.overlay.xOffset",
                "general.overlay.overlayMode", "general.overlay.displaymode.visibleDurationTicks"), result.changes);
        assertArrayEquals(bytes(text(target)
                .replace("enableSoundSystem=true", "enableSoundSystem=false")
                .replace("xOffset=0", "xOffset=-6")
                .replace("overlayMode=NUMBERS", "overlayMode=HEARTS")
                .replace("visibleDurationTicks=300", "visibleDurationTicks=-1")), result.bytes);
    }

    @Test
    public void inventoryHudRecognizesItsQuotedLeadingBlankAndExactPropertyNames() throws IOException {
        SettingsCodec codec = ForgeSettingsCodec.inventoryHud();
        String active = "\"inventory hud config\" {\n"
                + "    B:\"InventoryHUD ertical mode\"=true\n}\n"
                + "\"position settings\" {\n    \" don't touch!\" {\n"
                + "        I:\"Pos X (OffHand)\"=  -24   \n"
                + "        S:\"Vertical alignment (OffHand)\"=CENTER\n"
                + "        S:\"Newest pack setting\"=NEW\n    }\n}\n";
        byte[] target = bytes(active);
        JsonObject saved = codec.capture(target);
        String base = "position settings. don't touch!.";
        assertEquals(3, saved.entrySet().size());
        assertEquals(-24, saved.get(base + "Pos X (OffHand)").getAsInt());
        saved.addProperty(base + "Pos X (OffHand)", 6);
        saved.addProperty(base + "Vertical alignment (OffHand)", "MIDDLE");
        saved.addProperty("inventory hud config.InventoryHUD mini mode", true);
        SettingsCodec.Merge result = codec.merge(target, saved);
        assertEquals(2, result.skipped);
        assertEquals(Collections.singletonList(base + "Pos X (OffHand)"), result.changes);
        assertArrayEquals(bytes(active.replace("=  -24   ", "=  6   ")), result.bytes);
    }

    @Test
    public void spartanHudPreservesVersionHeaderAndSkipsChangedTypesOrRanges() throws IOException {
        SettingsCodec codec = ForgeSettingsCodec.spartanHudBaubles();
        byte[] target = bytes("# Configuration file\n\n~CONFIG_VERSION: 3\n\nclient {\n"
                + "    S:alignment=BOTTOM_RIGHT\n    S:offset_x=2\n    I:offset_y=4\n"
                + "    tooltip_background_colour {\n        I:red=12\n        I:alpha=32\n    }\n}\n"
                + "server {\n    B:disable_hud=false\n}\n");
        JsonObject saved = new JsonObject();
        saved.addProperty("client.alignment", "TOP_CENTER");
        saved.addProperty("client.offset_x", 15);
        saved.addProperty("client.offset_y", 1001);
        saved.addProperty("client.tooltip_background_colour.red", 256);
        saved.addProperty("client.tooltip_background_colour.alpha", 91);
        saved.addProperty("server.disable_hud", true);

        SettingsCodec.Merge result = codec.merge(target, saved);
        assertEquals(4, result.skipped);
        assertEquals(Arrays.asList("client.alignment", "client.tooltip_background_colour.alpha"), result.changes);
        assertArrayEquals(bytes(text(target).replace("BOTTOM_RIGHT", "TOP_CENTER").replace("alpha=32", "alpha=91")),
                result.bytes);
    }

    @Test
    public void keepsScalarsWithTheSameValueVerbatimAndNeverConvertsLists() throws IOException {
        SettingsCodec codec = ForgeSettingsCodec.firstAid();
        byte[] active = bytes("general {\roverlay {\rI:xOffset=+2\rI:yOffset <\r  15\r>\r}\r}");
        JsonObject saved = codec.capture(active);
        assertEquals(2, saved.get("general.overlay.xOffset").getAsInt());
        assertFalse(saved.has("general.overlay.yOffset"));
        saved.addProperty("general.overlay.yOffset", 42);
        SettingsCodec.Merge result = codec.merge(active, saved);
        assertTrue(result.changes.isEmpty());
        assertEquals(1, result.skipped);
        assertArrayEquals(active, result.bytes);
    }

    @Test(expected = IOException.class)
    public void rejectsDuplicateManagedEntriesEvenIfOneIsAList() throws IOException {
        ForgeSettingsCodec.firstAid().capture(bytes("general {\n overlay {\n I:xOffset <\n 1\n >\n I:xOffset=3\n }\n}\n"));
    }

    @Test(expected = IOException.class)
    public void rejectsAnUnclosedListRatherThanSearchingForMisleadingKeys() throws IOException {
        ForgeSettingsCodec.firstAid().merge(bytes("general {\n    I:packRules <\n    I:xOffset=1\n}\n"), new JsonObject());
    }

    @Test(expected = IOException.class)
    public void rejectsInvalidUtf8() throws IOException {
        ForgeSettingsCodec.firstAid().capture(new byte[] {(byte) 0xc0, (byte) 0x80});
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static String text(byte[] bytes) {
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
