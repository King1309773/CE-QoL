package dev.rlcraftceaddons.reforgingquality;

import java.io.File;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class SavedReforgeTargetsTest {
    @Rule public final TemporaryFolder temporary = new TemporaryFolder();
    private Field minecraftHome;
    private Object originalHome;

    @Before public void setFixtureHome() throws Exception {
        minecraftHome = FMLInjectionData.class.getDeclaredField("minecraftHome");
        minecraftHome.setAccessible(true);
        originalHome = minecraftHome.get(null);
        minecraftHome.set(null, temporary.getRoot());
    }

    @After public void restoreFixtureHome() throws Exception {
        minecraftHome.set(null, originalHome);
    }

    @Test public void aNewStoreLoadsTheSavedIdsForEachPool() throws Exception {
        File file = new File(temporary.getRoot(), "ceqol-reforge-targets.cfg");
        SavedReforgeTargets store = new SavedReforgeTargets(file);
        assertTrue(store.load("tools").isEmpty());
        assertFalse(file.exists());
        store.save("tools", Arrays.asList("quality.legendary", "quality.mythic"));
        store.save("bows", Collections.singletonList("quality.keen"));
        store.save("tools", Collections.singletonList("quality.mythic"));

        SavedReforgeTargets reopened = new SavedReforgeTargets(file);
        assertEquals(Collections.singletonList("quality.mythic"), reopened.load("tools"));
        assertEquals(Collections.singletonList("quality.keen"), reopened.load("bows"));
        assertTrue(reopened.load("helmet").isEmpty());
    }

    @Test public void restoreUsesRawIdsInCurrentOrderEvenWhenHiddenBySearch() {
        CandidateSelection selection = new CandidateSelection();
        List<String> ids = Arrays.asList("quality.mythic", "quality.common", "quality.legendary");
        selection.filter(Arrays.asList("神话", "普通", "传奇"), "普通");
        selection.toggleTarget(1);

        assertEquals(2, selection.restoreTargets(ids, Arrays.asList("quality.legendary", "quality.mythic")));
        assertEquals(1, selection.size());
        assertEquals(Arrays.asList("quality.mythic", "quality.legendary"), selection.targetIds(ids));
        assertEquals(0.4, selection.targetOdds(new double[]{0.1, 0.6, 0.3}), 1e-10);
    }

    @Test public void migratesLegacyTargetsAndSwitchesBetweenNamedGroups() throws Exception {
        File file = new File(temporary.getRoot(), SavedReforgeTargets.FILE_NAME);
        SavedReforgeTargets store = new SavedReforgeTargets(file);
        List<String> legacy = Collections.singletonList("quality.legendary");
        List<String> combat = Collections.singletonList("quality.mythic");
        List<String> mining = Collections.singletonList("quality.fast");
        store.save("heavy tools", legacy);
        assertEquals("", store.groups("heavy tools").active);
        assertTrue(store.saveNamed("heavy tools", " 战斗.伤害 ", combat));
        assertTrue(store.saveNamed("heavy tools", "采集", mining));
        assertFalse(store.saveNamed("heavy tools", "战斗.伤害", legacy));
        assertEquals("采集", store.activeGroupNames().get("heavy tools"));

        SavedReforgeTargets reopened = new SavedReforgeTargets(file);
        assertEquals(3, reopened.groups("heavy tools").entries.size());
        assertEquals(mining, reopened.load("heavy tools"));
        assertTrue(reopened.activate("heavy tools", "战斗.伤害"));
        assertEquals(combat, reopened.load("heavy tools"));
        assertEquals("战斗.伤害", reopened.activeGroupNames().get("heavy tools"));
        assertTrue(reopened.activate("heavy tools", ""));
        assertEquals(legacy, reopened.load("heavy tools"));
        assertFalse(reopened.activate("bow", "战斗.伤害"));
        assertEquals(1, reopened.snapshot().size());
    }

    @Test public void backupUpdatesOnlyActiveIdsAndLeavesOtherNamedGroupsIntact() throws Exception {
        File file = new File(temporary.getRoot(), SavedReforgeTargets.FILE_NAME);
        SavedReforgeTargets store = new SavedReforgeTargets(file);
        List<String> named = Collections.singletonList("quality.named");
        List<String> imported = Collections.singletonList("quality.imported");
        store.save("tools", Collections.singletonList("quality.default"));
        assertTrue(store.saveNamed("tools", "战斗", named));
        assertTrue(store.saveNamed("tools", "采集", Collections.singletonList("quality.mining")));
        assertTrue(store.activate("tools", "战斗"));
        Map<String, List<String>> before = store.snapshot();
        Map<String, List<String>> draft = new LinkedHashMap<>(before);
        draft.put("tools", imported);
        assertTrue(store.replace(before, draft));
        assertEquals("战斗", store.activeGroupNames().get("tools"));
        assertEquals(imported, store.groups("tools").entries.get("战斗"));
        assertEquals(Collections.singletonList("quality.mining"), store.groups("tools").entries.get("采集"));
        assertTrue(store.replace(draft, Collections.emptyMap()));
        assertTrue(store.snapshot().isEmpty());
        assertNull(store.groups("tools").active);
        assertTrue(store.activate("tools", "战斗"));
        assertEquals(imported, store.load("tools"));
    }

    @Test public void missingOrAmbiguousSavedIdsDoNotEraseTargetsUnlessSomeMatch() {
        CandidateSelection selection = new CandidateSelection();
        List<String> ids = Arrays.asList("quality.legendary", "quality.common", "quality.legendary", "quality.mythic");
        selection.toggleTarget(1);
        assertEquals(0, selection.restoreTargets(ids, Arrays.asList("quality.removed", "quality.legendary")));
        assertTrue(selection.isTarget(1));
        assertEquals(1, selection.restoreTargets(ids, Arrays.asList("quality.removed", "quality.mythic")));
        assertTrue(selection.isTarget(3));
        assertFalse(selection.isTarget(1));
    }

    @Test public void renamedAndArchivedProfilesRetainSelectionsAcrossReopen() throws Exception {
        File file = new File(temporary.getRoot(), SavedReforgeTargets.FILE_NAME);
        SavedReforgeTargets store = new SavedReforgeTargets(file);
        List<String> combat = Collections.singletonList("quality.combat");
        List<String> mining = Collections.singletonList("quality.mining");
        assertTrue(store.saveNamed("tools", "采集", mining));
        assertTrue(store.saveNamed("tools", "旧战斗", combat));
        assertTrue(store.rename("tools", "旧战斗", "战斗"));
        assertEquals("战斗", store.groups("tools").active);
        assertFalse(store.rename("tools", "战斗", "采集"));
        assertTrue(store.archive("tools", "战斗", true));

        SavedReforgeTargets reopened = new SavedReforgeTargets(file);
        assertEquals(Collections.singleton("战斗"), reopened.groups("tools").archived);
        assertEquals(mining, reopened.load("tools"));
        assertFalse(reopened.activate("tools", "战斗"));
        assertTrue(reopened.archive("tools", "采集", true));
        assertTrue(reopened.load("tools").isEmpty());
        assertNull(reopened.groups("tools").active);
        assertTrue(reopened.archive("tools", "战斗", false));
        assertEquals(combat, reopened.load("tools"));
        assertEquals("战斗", reopened.groups("tools").active);
    }
}
