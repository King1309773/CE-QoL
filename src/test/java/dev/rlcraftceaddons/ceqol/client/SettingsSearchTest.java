package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.util.List;
import org.junit.Test;
import static dev.rlcraftceaddons.ceqol.client.SettingsSearch.Entry.*;
import static org.junit.Assert.*;

public class SettingsSearchTest {
    private final List<SettingsSearch.Result> index = SettingsSearch.index(key -> key);

    @Test public void clientExtrasResolveToDistinctToggles() {
        assertEquals(Feature.HEI_PINYIN, first("HEI 拼音").entry.feature);
        assertEquals(Feature.HEI_COMMENTS, first("HEI 注释").entry.feature);
        assertEquals(Feature.SETTINGS_COMMENTS, first("malilib 注释").entry.feature);
        assertEquals(Feature.HIDE_NAUSEA, first("反胃").entry.feature);
        assertEquals(Feature.HIDE_BLINDNESS, first("失明").entry.feature);
        assertEquals(Feature.SHOW_INVISIBLE_MOBS, first("隐身").entry.feature);
        assertEquals(Feature.EXTRA_TOOLTIPS, first("经验书").entry.feature);
        assertEquals(Feature.XAERO_BIOMES, first("群系翻译").entry.feature);
    }

    @Test public void sourcesFindTheActualOptionsWithoutChangingKeyNames() {
        assertEquals(CHAMPION, first("Champions").entry);
        assertEquals(BLIGHT, first("Scaling Health").entry);
        assertEquals(QUICK_POINT, first("Waystones").entry);
        assertEquals(QUICK_POINT, first("Xaero 传送石碑").entry);
        assertEquals("ceqol.tools.POINT", QUICK_POINT.titleKey);
        assertEquals(WARN_GORGON, first("Ice and Fire").entry);
        assertEquals(BAUBLE_REROLL, first("Bountiful Baubles 重铸").entry);
        assertEquals(QUALITY_PANEL, first("Quality Tools 词条").entry);
        assertEquals("", RARE.source());
        assertEquals("", CAMERA.source());
    }

    @Test public void cleanupSearchAndCategories() {
        assertEquals(NETHER_CLEANUP,first("下界 内存").entry);
        assertEquals(Category.INPUT,Category.of(NETHER_CLEANUP));
        assertEquals(RAIDS_CLEANUP,first("袭击 内存").entry);
        assertEquals(CARPET_CLEANUP,first("Carpet 清理").entry);
        assertEquals(Category.INPUT,Category.of(RAIDS_CLEANUP));
        assertEquals(Category.INPUT,Category.of(CARPET_CLEANUP));
        assertEquals("Raids Backport",RAIDS_CLEANUP.source());
        assertEquals("Forged Carpet",CARPET_CLEANUP.source());
    }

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

    @Test public void specificToolsRankBeforeBroadPagesAndSourceFiltersExcludeKeywords() {
        assertEquals(CHAMPION,first("冠军").entry);
        assertEquals(BLIGHT,first("紫火").entry);
        assertEquals(45,first("紫火").entry.toolButton());
        assertEquals(MOB_PERFORMANCE,first("标签避让").entry);
        assertEquals(62,first("发光数量").entry.toolButton());
        assertEquals(MOB_PERFORMANCE,first("分类显示").entry);
        assertEquals(MOB_PERFORMANCE,first("标签优先级").entry);
        assertEquals(74,first("Waystones").entry.toolButton());
        assertEquals(QUICK_POINT,first("@Waystones").entry);
        assertEquals(2,SettingsSearch.find(index,"@Xaero").size());
        assertEquals(5,SettingsSearch.find(index,"@Quality Tools").size());
        assertTrue(SettingsSearch.find(index,"@").isEmpty());
        assertEquals(COMPAT_PAGE,first("兼容检查").entry);
    }

    @Test public void miningSymptomsFindTheDedicatedToggle() {
        assertEquals(SENSES_FIX,first("感知增强").entry);
        assertEquals(LYCANITES_INCONTROL,first("额外属性").entry);
        assertEquals(Category.INPUT,Category.of(SENSES_FIX));
        assertEquals(Category.INPUT,Category.of(LYCANITES_INCONTROL));
        assertEquals(RAGE_FIX,first("狂怒").entry);
        assertEquals(Category.INPUT,Category.of(RAGE_FIX));
        assertEquals(LYCANITES_CHAMPIONS,first("冠军属性修复").entry);
        assertEquals(Category.INPUT,Category.of(LYCANITES_CHAMPIONS));
        assertEquals(MINING_RESYNC,first("幽灵方块").entry);
        assertEquals(MINING_RESYNC,first("挖掘回滚").entry);
        assertEquals(MINING_RESYNC,first("高级效率 圆石").entry);
        assertEquals(Category.INPUT,Category.of(MINING_RESYNC));
    }

    @Test public void novicePhrasesOpenTheExpectedEntry() {
        assertEquals(ITEM_LOCK,first("防误丢").entry);
        assertEquals(CONTAINER_GLOW,first("找箱子").entry);
        assertEquals(MOB_DROP_SHORTCUT,first("看掉落").entry);
        assertEquals(DROP_HIGHLIGHT,first("找掉落物").entry);
        assertEquals(HUD_LAYOUT,first("挪位置").entry);
        assertEquals(FULLSCREEN_IME,first("打不了中文").entry);
    }
}
