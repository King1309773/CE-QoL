package dev.rlcraftceaddons.ceqol.config;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.EnumSet;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class FeatureConfigTest {
    @Rule public final TemporaryFolder directory = new TemporaryFolder();
    private Field minecraftHome;
    private Object originalHome;

    @Before public void setHome() throws Exception {
        minecraftHome = FMLInjectionData.class.getDeclaredField("minecraftHome");
        minecraftHome.setAccessible(true);
        originalHome = minecraftHome.get(null);
        minecraftHome.set(null, directory.getRoot());
    }

    @After public void resetFeatures() throws Exception {
        minecraftHome.set(null, originalHome);
        for (Feature feature : Feature.values()) feature.activate(feature.defaultEnabled);
    }

    @Test public void championFixIsIndependentAndOptInOnUpgrade() throws Exception {
        File file=new File(directory.getRoot(),FeatureConfig.FILE_NAME);
        Files.write(file.toPath(),"features {\n    B:lycanitesDrops=false\n}\n".getBytes(StandardCharsets.UTF_8));
        FeatureConfig config=new FeatureConfig(file);
        EnumSet<Feature> initial=config.saved(), on=config.saved();
        assertFalse(Feature.LYCANITES_DROPS.enabled());
        assertTrue(on.add(Feature.LYCANITES_CHAMPIONS));
        config.save(on);
        assertTrue(Feature.LYCANITES_CHAMPIONS.enabled());
        assertFalse(Feature.LYCANITES_DROPS.enabled());
        assertEquals(on,new FeatureConfig(file).saved());
        config.save(initial);
        assertFalse(Feature.LYCANITES_CHAMPIONS.enabled());
        assertEquals(initial,new FeatureConfig(file).saved());
    }

    @Test public void miningResyncCanBeDisabledAndReenabledWithoutRestart() throws Exception {
        File file=new File(directory.getRoot(),FeatureConfig.FILE_NAME);
        FeatureConfig config=new FeatureConfig(file);
        EnumSet<Feature> enabled=config.saved();
        assertTrue(enabled.remove(Feature.MINING_RESYNC));
        config.save(enabled);
        assertFalse(Feature.MINING_RESYNC.enabled());
        config=new FeatureConfig(file);
        assertEquals(enabled,config.saved());
        enabled.add(Feature.MINING_RESYNC);
        config.save(enabled);
        assertTrue(Feature.MINING_RESYNC.enabled());
    }

    @Test public void missingConfigUsesDefaultsAndSavingOnlyActivatesLiveChanges() throws Exception {
        File path = new File(directory.getRoot(), FeatureConfig.FILE_NAME);
        FeatureConfig config = new FeatureConfig(path);
        EnumSet<Feature> edited = config.saved();
        assertEquals(expectedDefaults(), edited);
        assertFalse(Feature.LYCANITES_CHAMPIONS.enabled());
        assertFalse(Feature.QUALITY_TARGET_PROTECTION.enabled());
        assertFalse(Feature.FULLSCREEN_IME.enabled());
        assertFalse(Feature.TEMPERATURE_WARNINGS_ONLY.enabled());
        assertFalse(Feature.FISHING_ROD_ONLY.enabled());
        edited.add(Feature.TEMPERATURE_WARNINGS_ONLY);
        edited.add(Feature.FISHING_ROD_ONLY);
        edited.remove(Feature.CHINESE_TRANSLATIONS);
        edited.remove(Feature.FISHING_SUMMARY);
        edited.add(Feature.FULLSCREEN_IME);
        config.save(edited);
        assertTrue(Feature.CHINESE_TRANSLATIONS.enabled());
        assertFalse(Feature.FISHING_SUMMARY.enabled());
        assertTrue(Feature.FULLSCREEN_IME.enabled());
        assertTrue(Feature.TEMPERATURE_WARNINGS_ONLY.enabled());
        assertTrue(Feature.FISHING_ROD_ONLY.enabled());
        assertEquals(edited, new FeatureConfig(path).saved());
        assertFalse(Feature.CHINESE_TRANSLATIONS.enabled());
    }

    @Test public void extrasRemainIndependentAcrossSaveAndRestart() throws Exception {
        File file=new File(directory.getRoot(),FeatureConfig.FILE_NAME);
        FeatureConfig config=new FeatureConfig(file);
        EnumSet<Feature> extras=EnumSet.of(Feature.HEI_PINYIN, Feature.HEI_COMMENTS,
                Feature.SETTINGS_PINYIN, Feature.SETTINGS_COMMENTS, Feature.HIDE_NAUSEA,
                Feature.HIDE_BLINDNESS, Feature.SHOW_INVISIBLE_MOBS, Feature.XAERO_BIOMES, Feature.EXTRA_TOOLTIPS,
                Feature.BAUBLE_REFILL, Feature.BAUBLE_REROLL, Feature.WARN_WITHER, Feature.WARN_GORGON, Feature.WARN_ELDER, Feature.SCROLL_TOOLTIPS);
        EnumSet<Feature> original=config.saved();
        for (Feature selected:extras) {
            EnumSet<Feature> next=original.clone();
            next.add(selected);
            config.save(next);
            for (Feature other:extras) assertEquals(other==selected && !other.restart,other.enabled());
            config=new FeatureConfig(file);
            assertEquals(next,config.saved());
            for (Feature other:extras) assertEquals(other==selected,other.enabled());
            config.save(original);
            config=new FeatureConfig(file);
        }
    }

    @Test public void staleReviewCannotOverwriteNewlySavedSettings() throws Exception {
        FeatureConfig config = new FeatureConfig(new File(directory.getRoot(), FeatureConfig.FILE_NAME));
        EnumSet<Feature> original = config.saved();
        EnumSet<Feature> reviewed = config.saved();
        reviewed.remove(Feature.CHINESE_TRANSLATIONS);
        EnumSet<Feature> latest = config.saved();
        latest.remove(Feature.QUALITY_PANEL);
        config.save(latest);
        assertFalse(config.saveIfUnchanged(original, reviewed));
        assertEquals(latest, config.saved());
        assertTrue(config.saveIfUnchanged(latest, reviewed));
        assertEquals(reviewed, config.saved());
    }

    @Test public void failedSaveRetainsOriginalAndActiveValues() throws Exception {
        File path = new File(directory.getRoot(), FeatureConfig.FILE_NAME);
        FeatureConfig config = new FeatureConfig(path);
        byte[] broken = "features {\n \"unclosed\n".getBytes(StandardCharsets.UTF_8);
        Files.write(path.toPath(), broken);
        EnumSet<Feature> edited = config.saved();
        edited.remove(Feature.RS_QUALITY_TRANSFER);
        try {
            config.save(edited);
            fail("Malformed file should not be replaced");
        } catch (IOException expected) {
            assertArrayEquals(broken, Files.readAllBytes(path.toPath()));
            assertTrue(Feature.RS_QUALITY_TRANSFER.enabled());
            assertEquals(expectedDefaults(), config.saved());
        }
    }

    @Test public void oldFilesKeepNewProtectionOffUntilEnabled() throws Exception {
        File path = new File(directory.getRoot(), FeatureConfig.FILE_NAME);
        Files.write(path.toPath(), "features {\n B:qualityTargetNotice=false\n}\n".getBytes(StandardCharsets.UTF_8));
        FeatureConfig config = new FeatureConfig(path);
        assertFalse(config.saved().contains(Feature.QUALITY_TARGET_PROTECTION));
        assertFalse(Feature.LYCANITES_CHAMPIONS.enabled());
        assertFalse(Feature.QUALITY_TARGET_PROTECTION.enabled());
        EnumSet<Feature> edited = config.saved();
        edited.add(Feature.QUALITY_TARGET_PROTECTION);
        config.save(edited);
        assertTrue(Feature.QUALITY_TARGET_PROTECTION.enabled());
        assertEquals(edited, new FeatureConfig(path).saved());
    }

    @Test public void cleanupTogglesApplyIndependentlyAndPersist() throws Exception {
        File file = new File(directory.getRoot(), FeatureConfig.FILE_NAME);
        FeatureConfig cfg = new FeatureConfig(file);
        EnumSet<Feature> flags = cfg.saved();
        for (Feature off : new Feature[]{Feature.RAIDS_CLEANUP,Feature.CARPET_CLEANUP}) {
            flags.add(Feature.RAIDS_CLEANUP);
            flags.add(Feature.CARPET_CLEANUP);
            flags.remove(off);
            cfg.save(flags);
            assertEquals(off != Feature.RAIDS_CLEANUP,Feature.RAIDS_CLEANUP.enabled());
            assertEquals(off != Feature.CARPET_CLEANUP,Feature.CARPET_CLEANUP.enabled());
            assertEquals(flags,new FeatureConfig(file).saved());
        }
    }

    @Test public void netherCleanupChangesOnlyAfterRestart() throws Exception {
        File file = new File(directory.getRoot(), FeatureConfig.FILE_NAME);
        FeatureConfig cfg = new FeatureConfig(file);
        EnumSet<Feature> flags = cfg.saved();
        assertTrue(flags.remove(Feature.NETHER_CLEANUP));
        cfg.save(flags);
        assertTrue(Feature.NETHER_CLEANUP.enabled());
        assertEquals(flags,new FeatureConfig(file).saved());
        assertFalse(Feature.NETHER_CLEANUP.enabled());
        assertTrue(Feature.CARPET_CLEANUP.enabled());
        assertTrue(Feature.RAIDS_CLEANUP.enabled());
    }

    private static EnumSet<Feature> expectedDefaults() {
        EnumSet<Feature> result = EnumSet.allOf(Feature.class);
        result.remove(Feature.QUALITY_TARGET_PROTECTION);
        result.remove(Feature.FULLSCREEN_IME);
        result.remove(Feature.TEMPERATURE_WARNINGS_ONLY);
        result.remove(Feature.FISHING_ROD_ONLY);
        result.remove(Feature.HEI_PINYIN);
        result.remove(Feature.HEI_COMMENTS);
        result.remove(Feature.SETTINGS_PINYIN);
        result.remove(Feature.SETTINGS_COMMENTS);
        result.remove(Feature.HIDE_NAUSEA);
        result.remove(Feature.HIDE_BLINDNESS);
        result.remove(Feature.SHOW_INVISIBLE_MOBS);
        result.remove(Feature.XAERO_BIOMES);
        result.remove(Feature.EXTRA_TOOLTIPS);
        result.remove(Feature.BAUBLE_REFILL);
        result.remove(Feature.BAUBLE_REROLL);
        result.remove(Feature.WARN_WITHER);
        result.remove(Feature.WARN_GORGON);
        result.remove(Feature.WARN_ELDER);
        result.remove(Feature.SCROLL_TOOLTIPS);
        result.remove(Feature.RS_HOTBAR);
        result.remove(Feature.RS_CONFIRM);
        result.remove(Feature.LYCANITES_CHAMPIONS);
        result.remove(Feature.RAGE_FIX);
        result.remove(Feature.SENSES_FIX);
        result.remove(Feature.LYCANITES_INCONTROL);
        result.remove(Feature.LYCANITES_INFERNAL);
        result.remove(Feature.LYCANITES_PIERCE);
        result.removeAll(java.util.Arrays.asList(Feature.PERF_HUD, Feature.PERF_LOG, Feature.TILE_SCAN, Feature.PARTICLE_CAP, Feature.FAR_EFFECTS, Feature.FAR_CREATURES, Feature.FILTER_CHECK));
        return result;
    }
}
