package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.util.List;
import org.junit.Test;
import static dev.rlcraftceaddons.ceqol.client.SettingsSearch.Entry.*;
import static org.junit.Assert.*;

public class SettingsSearchTest {
    private final List<SettingsSearch.Result> index = SettingsSearch.index(key -> key);

    @Test public void commonQueriesResolveToTheSpecificControl() {
        assertEquals(ROD_RESERVE, first("耐久").entry);
        assertEquals(30, first("鱼竿 阈值").entry.control);
        assertEquals(WATER_DROPS, first("水滴").entry);
        assertEquals(Feature.QUALITY_PREVIEW, first("重铸 概率").entry.feature);
    }

    @Test public void searchNormalizesCaseAndWidthAndRequiresAllWords() {
        assertEquals(ROD_RESERVE, first("  ＲＯＤ   RESERVE ").entry);
        assertEquals(WATER_DROPS, first("water DROPS").entry);
        assertTrue(SettingsSearch.find(index, "耐久 水滴").isEmpty());
        assertTrue(SettingsSearch.find(index, "　 ").isEmpty());
    }

    @Test public void translatedLabelsAreSearchable() {
        List<SettingsSearch.Result> translated = SettingsSearch.index(
                key -> key.equals(ROD_RESERVE.titleKey) ? "Seuil spécial" : key);
        assertEquals(ROD_RESERVE, SettingsSearch.find(translated, "seuil").get(0).entry);
    }

    @Test public void noiseSearchDoesNotDependOnActiveLanguage() {
        assertEquals(SOUND_ENV,first("打雷").entry);
        assertEquals(SOUND_BASE,first("村民").entry);
        assertEquals(SOUND_MOBS,first("龙吼").entry);
        assertEquals(SOUND_PLAYER,first("耳鸣").entry);
        assertEquals(SOUND_MOBS,first("dragon roar").entry);
        assertEquals(MUTE_SOUNDS,first("指定音效静音").entry);
    }

    private SettingsSearch.Result first(String query) {
        return SettingsSearch.find(index, query).get(0);
    }
}
