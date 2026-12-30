package dev.rlcraftceaddons.ceqol.presets;

import com.google.gson.JsonObject;
import dev.rlcraftceaddons.ceqol.compat.drops.MobDropFavoritesStore;
import dev.rlcraftceaddons.reforgingquality.SavedReforgeTargets;
import dev.rlcraftceaddons.thirstpreview.ThirstPreviewConfig;
import dev.rlcraftceaddons.visualcontrols.binding.BindingEditor;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfile;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfileStore;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import org.junit.Before;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

import static dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.Group.*;
import static org.junit.Assert.*;

public final class PersonalBackupServiceTest {
    @Rule public final TemporaryFolder folder = new TemporaryFolder();
    private boolean oldTooltip;
    private boolean oldHud;
    private Path config;
    private KeyBinding key;
    private KeyBinding otherKey;
    private SavedReforgeTargets targets;
    private PersonalBackupService service;
    private Field minecraftHome;
    private Object oldHome;

    @Before public void start() throws ReflectiveOperationException {
        minecraftHome = FMLInjectionData.class.getDeclaredField("minecraftHome");
        minecraftHome.setAccessible(true);
        oldHome = minecraftHome.get(null);
        minecraftHome.set(null, folder.getRoot());
        oldTooltip = ThirstPreviewConfig.showTooltip;
        oldHud = ThirstPreviewConfig.showHud;
        config = folder.getRoot().toPath();
        key = new KeyBinding("backup-test.jump", 32, "test");
        otherKey = new KeyBinding("backup-test.inventory", 18, "test");
        targets = new SavedReforgeTargets(config.resolve("targets.cfg").toFile());
        service = newService();
    }

    @After public void restore() throws IllegalAccessException {
        ThirstPreviewConfig.showTooltip = oldTooltip;
        ThirstPreviewConfig.showHud = oldHud;
        minecraftHome.set(null, oldHome);
    }

    private PersonalBackupService newService() {
        return new PersonalBackupService(config, new PresetService(config, () -> {}),
                new BindingEditor(new KeyBinding[]{key, otherKey}, () -> {}), targets,
                id -> id.startsWith("minecraft:"));
    }

    @Test public void restoresFavoriteVariantsAndNamedProfilesWithoutApplyingTheirBindings() throws IOException {
        BindingProfileStore profiles = new BindingProfileStore(config);
        Map<String, BindingProfile.Value> saved = new LinkedHashMap<>();
        saved.put(key.getKeyDescription(), new BindingProfile.Value(52, KeyModifier.NONE));
        saved.put(otherKey.getKeyDescription(), new BindingProfile.Value(55, KeyModifier.CONTROL));
        saved.put("backup-test.absent", new BindingProfile.Value(31, KeyModifier.NONE));
        profiles.save(new BindingProfile("Evening", saved), false);
        profiles.save(new BindingProfile("Portable", saved), false);
        String scarlet = "lycanitesmobs:dawon 0 1", azure = "lycanitesmobs:dawon 0 2";
        writeFavorites(scarlet, azure);
        Path file = service.exportCurrent();
        assertTrue(new String(Files.readAllBytes(file), StandardCharsets.UTF_8).contains("Portable"));
        assertTrue(new String(Files.readAllBytes(file), StandardCharsets.UTF_8).contains(azure));
        Map<String, BindingProfile.Value> local = new LinkedHashMap<>();
        local.put(key.getKeyDescription(), new BindingProfile.Value(61, KeyModifier.NONE));
        local.put(otherKey.getKeyDescription(), new BindingProfile.Value(64, KeyModifier.NONE));
        Files.delete(profiles.profilesDirectory().resolve("Evening.json"));
        profiles.save(new BindingProfile("eVeNiNg", local), false);
        Files.delete(profiles.profilesDirectory().resolve("Portable.json"));
        writeFavorites("minecraft:zombie -1 -1");

        EnumSet<PersonalBackupService.Group> scope = EnumSet.of(PROFILES, FAVORITES);
        PersonalBackupService.Snapshot snapshot = service.read(file);
        PersonalBackupService.ApplyPreview review = service.preview(snapshot, scope);
        assertEquals(Collections.singletonList("eVeNiNg"), review.profileConflicts);
        assertEquals(1, review.profileChanges.size());
        assertEquals(2, review.favoriteChanges.size());
        assertTrue(review.missingFavorites.contains(azure));
        assertTrue(review.missingProfileControls.get("Portable").contains("backup-test.absent"));
        service.apply(review);
        assertEquals(local, profiles.load("Evening").bindings());
        assertEquals(saved, profiles.load("Portable").bindings());
        assertTrue(favoritesText().contains(scarlet));
        assertTrue(favoritesText().contains(azure));
        assertTrue(favoritesText().contains("minecraft:zombie -1 -1"));
        assertEquals(32, key.getKeyCode());
        service = newService();
        service.undo(service.previewUndo());
        assertFalse(profiles.names().contains("Portable"));
        assertFalse(favoritesText().contains(azure));

        service.apply(service.preview(snapshot, scope, true));
        Map<String, BindingProfile.Value> later = new LinkedHashMap<>(saved);
        later.put(key.getKeyDescription(), new BindingProfile.Value(99, KeyModifier.NONE));
        profiles.save(new BindingProfile("Evening", later), true);
        profiles.save(new BindingProfile("Portable", later), true);
        writeFavorites("minecraft:zombie -1 -1", scarlet, azure, "minecraft:skeleton -1 -1");
        service = newService();
        service.undo(service.previewUndo());
        assertEquals(99, profiles.load("Evening").bindings().get(key.getKeyDescription()).keyCode());
        assertEquals(64, profiles.load("Evening").bindings().get(otherKey.getKeyDescription()).keyCode());
        assertFalse(profiles.load("Evening").bindings().containsKey("backup-test.absent"));
        assertEquals(later, profiles.load("Portable").bindings());
        assertFalse(favoritesText().contains(azure));
        assertTrue(favoritesText().contains("minecraft:skeleton -1 -1"));
        assertEquals(18, otherKey.getKeyCode());
    }

    private void writeFavorites(String... ids) throws IOException {
        Files.write(config.resolve("ceqol-mob-favorites.cfg"),
                ("favorites {\n    S:entries <\n        " + String.join("\n        ", ids) + "\n     >\n}\n")
                        .getBytes(StandardCharsets.UTF_8));
    }

    private String favoritesText() throws IOException {
        return new String(Files.readAllBytes(config.resolve("ceqol-mob-favorites.cfg")), StandardCharsets.UTF_8);
    }

    @Test public void loadsVersionTwoWithoutOfferingAbsentLibraryGroups() throws IOException {
        Path file = service.exportCurrent();
        JsonObject legacy = PresetJson.decodeObject(Files.readAllBytes(file), 6, 2 * 1024 * 1024);
        legacy.addProperty("version", 2);
        legacy.remove("profiles");
        legacy.remove("favorites");
        legacy.remove("options");
        Files.write(file, PresetJson.encode(legacy));
        PersonalBackupService.Snapshot snapshot = service.read(file);
        assertFalse(snapshot.groups().contains(PROFILES));
        assertFalse(snapshot.groups().contains(FAVORITES));
        assertEquals(0, service.preview(snapshot, EnumSet.of(PROFILES, FAVORITES)).changeCount());
    }

    @Test public void readsVersionTwoUndoAndLeavesNewLibrariesAlone() throws IOException {
        ThirstPreviewConfig.showTooltip = false;
        Path backup = service.exportCurrent();
        ThirstPreviewConfig.showTooltip = true;
        service.apply(service.preview(service.read(backup), EnumSet.of(HYDRATION)));
        Path checkpoint = config.resolve("ceqol/personal-backup-undo/last.json");
        JsonObject legacy = PresetJson.decodeObject(Files.readAllBytes(checkpoint), 6, 4 * 1024 * 1024);
        legacy.addProperty("version", 2);
        for (String field : Arrays.asList("profiles_before", "profiles_after", "favorites_before", "favorites_after")) {
            legacy.remove(field);
        }
        Files.write(checkpoint, PresetJson.encode(legacy));
        BindingProfileStore profiles = new BindingProfileStore(config);
        profiles.save(new BindingProfile("Local", Collections.emptyMap()), false);
        writeFavorites("minecraft:zombie -1 -1");
        service = newService();
        service.undo(service.previewUndo());
        assertTrue(ThirstPreviewConfig.showTooltip);
        assertEquals(Collections.singletonList("Local"), profiles.names());
        assertTrue(favoritesText().contains("minecraft:zombie"));
    }

    @Test public void tooLargePartialProfileUndoDoesNotBlockOtherGroups() throws IOException {
        BindingProfileStore profiles = new BindingProfileStore(config);
        BindingProfile.Value value = new BindingProfile.Value(32, KeyModifier.NONE);
        BindingProfile imported = new BindingProfile("Large", Collections.singletonMap("from-backup", value));
        profiles.save(imported, false);
        writeFavorites("minecraft:zombie -1 -1");
        Path file = service.exportCurrent();
        Map<String, BindingProfile.Value> previous = new LinkedHashMap<>();
        for (int index = 0; index < 4096; index++) previous.put("original." + index, value);
        profiles.save(new BindingProfile("Large", previous), true);
        Files.delete(config.resolve("ceqol-mob-favorites.cfg"));

        service.apply(service.preview(service.read(file), EnumSet.of(PROFILES, FAVORITES), true));
        BindingProfile edited = imported.withBinding("added-later", value);
        profiles.save(edited, true);
        PersonalBackupService.UndoPreview undo = service.previewUndo();
        assertEquals(1, undo.skippedCount);
        assertEquals(1, undo.changes.changeCount());
        service.undo(undo);
        assertEquals(edited, profiles.load("Large"));
        assertFalse(favoritesText().contains("minecraft:zombie"));
    }

    @Test public void restoresFullLibrariesWithReviewedConflictsAndPreservesLaterGroupEdits() throws IOException {
        SavedReforgeTargets.Groups backup = targetGroups("Mining", "quality.fast", "quality.combat", "quality.retired");
        assertTrue(targets.replaceLibrary(targets.library(), Collections.singletonMap("tools", backup)));
        Path file = service.exportCurrent();
        Map<String, List<String>> localEntries = Collections.singletonMap("Mining", Collections.singletonList("quality.local"));
        SavedReforgeTargets.Groups local = new SavedReforgeTargets.Groups("Mining", localEntries, Collections.emptySet());
        assertTrue(targets.replaceLibrary(targets.library(), Collections.singletonMap("tools", local)));

        PersonalBackupService.Snapshot snapshot = service.read(file);
        PersonalBackupService.ApplyPreview keep = service.preview(snapshot, EnumSet.of(TARGETS));
        assertEquals(1, keep.targetConflicts.size());
        assertEquals("Mining", keep.targetConflicts.get(0).name);
        service.apply(keep);
        assertEquals(Collections.singletonList("quality.local"), targets.load("tools"));
        assertTrue(targets.library().get("tools").archived.contains("Retired"));
        service.undo(service.previewUndo());
        assertEquals(local, targets.library().get("tools"));

        service.apply(service.preview(snapshot, EnumSet.of(TARGETS), true));
        assertEquals(backup, targets.library().get("tools"));
        assertTrue(targets.replaceLibrary(targets.library(), Collections.singletonMap("tools",
                targetGroups("Combat", "quality.fast", "quality.edited", "quality.retired"))));
        service = newService();
        service.undo(service.previewUndo());
        SavedReforgeTargets.Groups remaining = targets.library().get("tools");
        assertEquals("Combat", remaining.active);
        assertEquals(Collections.singletonList("quality.local"), remaining.entries.get("Mining"));
        assertEquals(Collections.singletonList("quality.edited"), remaining.entries.get("Combat"));
        assertFalse(remaining.entries.containsKey("Retired"));
    }

    @Test public void undoKeepsAnImportedGroupThatWasSelectedLaterWithoutEditingIt() throws IOException {
        SavedReforgeTargets.Groups backup = targetGroups("Mining", "quality.fast", "quality.combat", "quality.retired");
        assertTrue(targets.replaceLibrary(targets.library(), Collections.singletonMap("tools", backup)));
        Path file = service.exportCurrent();
        assertTrue(targets.replaceLibrary(targets.library(), Collections.emptyMap()));
        service.apply(service.preview(service.read(file), EnumSet.of(TARGETS)));
        SavedReforgeTargets.Groups switched = new SavedReforgeTargets.Groups("Combat", backup.entries, backup.archived);
        assertTrue(targets.replaceLibrary(targets.library(), Collections.singletonMap("tools", switched)));
        service.undo(service.previewUndo());
        SavedReforgeTargets.Groups remaining = targets.library().get("tools");
        assertEquals("Combat", remaining.active);
        assertEquals(Collections.singleton("Combat"), remaining.entries.keySet());
    }

    @Test public void undoReadsMergedLibrariesLargerThanEitherInput() throws IOException {
        SavedReforgeTargets.Groups saved = libraryWithPrefix("Backup ");
        SavedReforgeTargets.Groups local = libraryWithPrefix("Local ");
        assertTrue(targets.replaceLibrary(targets.library(), Collections.singletonMap("tools", saved)));
        Path file = service.exportCurrent();
        assertTrue(targets.replaceLibrary(targets.library(), Collections.singletonMap("tools", local)));
        service.apply(service.preview(service.read(file), EnumSet.of(TARGETS)));
        assertEquals(260, targets.library().get("tools").entries.size());
        service = newService();
        service.undo(service.previewUndo());
        assertEquals(local, targets.library().get("tools"));
    }

    @Test public void readsADurableCheckpointWrittenByThePreviousRelease() throws IOException {
        JsonObject checkpoint = new JsonObject();
        checkpoint.addProperty("format", "ceqol-personal-restore-undo");
        checkpoint.addProperty("version", 1);
        JsonObject keys = BindingProfileStore.document(new BindingProfile("No changes", Collections.emptyMap()));
        checkpoint.add("keys_before", keys);
        checkpoint.add("keys_after", keys);
        checkpoint.add("targets_before", legacyTargets("quality.before"));
        checkpoint.add("targets_after", legacyTargets("quality.applied"));
        JsonObject groups = new JsonObject();
        groups.addProperty("tools", "");
        checkpoint.add("target_groups", groups);
        Path file = config.resolve("ceqol/personal-backup-undo/last.json");
        Files.createDirectories(file.getParent());
        Files.write(file, PresetJson.encode(checkpoint));
        targets.save("tools", Collections.singletonList("quality.applied"));
        service.undo(service.previewUndo());
        assertEquals(Collections.singletonList("quality.before"), targets.load("tools"));
        assertFalse(Files.exists(file));
    }

    private static JsonObject legacyTargets(String id) {
        JsonObject values = new JsonObject();
        values.addProperty(id, true);
        JsonObject data = new JsonObject();
        data.add("tools", values);
        return data;
    }

    private static SavedReforgeTargets.Groups libraryWithPrefix(String prefix) {
        Map<String, List<String>> entries = new LinkedHashMap<>();
        for (int i = 0; i < 130; i++) entries.put(prefix + i, Collections.singletonList("quality.test"));
        return new SavedReforgeTargets.Groups(prefix + "0", entries, Collections.emptySet());
    }

    private static SavedReforgeTargets.Groups targetGroups(String active, String mining, String combat, String retired) {
        Map<String, List<String>> entries = new LinkedHashMap<>();
        entries.put("Mining", Collections.singletonList(mining));
        entries.put("Combat", Collections.singletonList(combat));
        entries.put("Retired", Collections.singletonList(retired));
        return new SavedReforgeTargets.Groups(active, entries, Collections.singleton("Retired"));
    }

    @Test public void restoresOnlyEligibleValuesFromTheLastBackupAcrossNewServiceInstances() throws IOException {
        ThirstPreviewConfig.showTooltip = false;
        ThirstPreviewConfig.showHud = true;
        targets.save("tools", Collections.singletonList("quality.backup"));
        targets.save("bows", Collections.singletonList("quality.backup.bow"));
        Path backup = service.exportCurrent();

        ThirstPreviewConfig.showTooltip = true;
        key.setKeyModifierAndCode(KeyModifier.SHIFT, 37);
        otherKey.setKeyModifierAndCode(KeyModifier.CONTROL, 43);
        assertTrue(targets.replace(targets.snapshot(), Collections.singletonMap("tools",
                Collections.singletonList("quality.before"))));
        service.apply(service.preview(service.read(backup), EnumSet.of(HYDRATION, KEYS, TARGETS), true));

        ThirstPreviewConfig.showHud = false;
        otherKey.setKeyModifierAndCode(KeyModifier.ALT, 44);
        targets.save("tools", Collections.singletonList("quality.later"));
        service = newService();
        PersonalBackupService.UndoPreview undo = service.previewUndo();
        assertNotNull(undo);
        assertEquals(3, undo.changes.changeCount());
        assertEquals(2, undo.skippedCount);
        service.undo(undo);

        assertTrue(ThirstPreviewConfig.showTooltip);
        assertFalse(ThirstPreviewConfig.showHud);
        assertEquals(37, key.getKeyCode());
        assertEquals(KeyModifier.SHIFT, key.getKeyModifier());
        assertEquals(44, otherKey.getKeyCode());
        assertEquals(KeyModifier.ALT, otherKey.getKeyModifier());
        assertEquals(Collections.singletonList("quality.later"), targets.load("tools"));
        assertFalse(targets.snapshot().containsKey("bows"));
        assertNull(newService().previewUndo());
    }

    @Test public void undoRejectsAStaleConfirmationAndKeepsTheCheckpoint() throws IOException {
        ThirstPreviewConfig.showTooltip = false;
        Path backup = service.exportCurrent();
        ThirstPreviewConfig.showTooltip = true;
        key.setKeyModifierAndCode(KeyModifier.SHIFT, 42);
        service.apply(service.preview(service.read(backup), EnumSet.of(HYDRATION, KEYS)));
        PersonalBackupService.UndoPreview review = service.previewUndo();
        ThirstPreviewConfig.showTooltip = true;
        try {
            service.undo(review);
            fail("Expected stale undo confirmation");
        } catch (PersonalBackupService.StaleBackupException expected) {
            assertEquals(0, expected.getSuppressed().length);
        }
        assertEquals(32, key.getKeyCode());
        PersonalBackupService.UndoPreview refreshed = newService().previewUndo();
        assertEquals(1, refreshed.changes.changeCount());
        assertEquals(1, refreshed.skippedCount);
    }

    @Test public void undoPreservesLaterNamedGroupEvenWhenItHasIdenticalTargets() throws Exception {
        List<String> restored = Collections.singletonList("quality.backup");
        List<String> original = Collections.singletonList("quality.before");
        Method saveNamed = SavedReforgeTargets.class.getDeclaredMethod("saveNamed", String.class, String.class, List.class);
        Method activate = SavedReforgeTargets.class.getDeclaredMethod("activate", String.class, String.class);
        saveNamed.setAccessible(true);
        activate.setAccessible(true);
        assertEquals(Boolean.TRUE, saveNamed.invoke(targets, "tools", "Other group", restored));
        Path backup = service.exportCurrent();
        JsonObject legacy = PresetJson.decodeObject(Files.readAllBytes(backup), 6,
                2 * 1024 * 1024);
        legacy.addProperty("version", 1);
        legacy.remove("profiles");
        legacy.remove("favorites");
        legacy.remove("options");
        legacy.add("targets", legacyTargets(restored.get(0)));
        Files.write(backup, PresetJson.encode(legacy));
        assertEquals(Boolean.TRUE, saveNamed.invoke(targets, "tools", "Current group", original));
        service.apply(service.preview(service.read(backup), EnumSet.of(TARGETS)));
        assertEquals("Current group", targets.activeGroupNames().get("tools"));
        assertEquals(restored, targets.load("tools"));

        PersonalBackupService.UndoPreview oldPreview = service.previewUndo();
        assertEquals(1, oldPreview.changes.changeCount());
        assertEquals(Boolean.TRUE, activate.invoke(targets, "tools", "Other group"));
        try {
            service.undo(oldPreview);
            fail("Expected changed active group to invalidate undo");
        } catch (PersonalBackupService.StaleBackupException expected) {
            assertEquals(0, expected.getSuppressed().length);
        }
        PersonalBackupService.UndoPreview freshPreview = newService().previewUndo();
        assertEquals(0, freshPreview.changes.changeCount());
        assertEquals(1, freshPreview.skippedCount);
        assertEquals("Other group", targets.activeGroupNames().get("tools"));
        assertEquals(restored, targets.load("tools"));

        assertEquals(Boolean.TRUE, activate.invoke(targets, "tools", "Current group"));
        service.undo(service.previewUndo());
        assertEquals("Current group", targets.activeGroupNames().get("tools"));
        assertEquals(original, targets.load("tools"));
        assertEquals(Boolean.TRUE, activate.invoke(targets, "tools", "Other group"));
        assertEquals(restored, targets.load("tools"));
    }

    @Test public void noOpAndFailedRestoresKeepPriorSuccessfulUndo() throws IOException {
        ThirstPreviewConfig.showTooltip = false;
        ThirstPreviewConfig.showHud = true;
        Path backup = service.exportCurrent();
        ThirstPreviewConfig.showTooltip = true;
        service.apply(service.preview(service.read(backup), EnumSet.of(HYDRATION)));
        service.apply(service.preview(service.read(backup), EnumSet.of(HYDRATION)));
        assertEquals(1, service.previewUndo().changes.changeCount());

        ThirstPreviewConfig.showHud = false;
        PersonalBackupService.ApplyPreview stale = service.preview(service.read(backup), EnumSet.of(HYDRATION));
        ThirstPreviewConfig.showHud = true;
        try {
            service.apply(stale);
            fail("Expected stale restore confirmation");
        } catch (PersonalBackupService.StaleBackupException expected) {
            assertEquals(0, expected.getSuppressed().length);
        }
        PersonalBackupService.UndoPreview undo = service.previewUndo();
        assertEquals(1, undo.changes.changeCount());
        service.undo(undo);
        assertTrue(ThirstPreviewConfig.showTooltip);
    }

    @Test public void appliesOnlySelectedGroupsAndKeepsOtherPools() throws IOException {
        ThirstPreviewConfig.showTooltip = false;
        targets.save("tools", Arrays.asList("quality.legendary.name", "quality.epic.name"));
        Path backup = service.exportCurrent();
        ThirstPreviewConfig.showTooltip = true;
        key.setKeyModifierAndCode(KeyModifier.SHIFT, 42);
        targets.save("tools", Collections.singletonList("quality.other.name"));
        targets.save("bows", Collections.singletonList("quality.bow.name"));

        PersonalBackupService.ApplyPreview plan = service.preview(service.read(backup), EnumSet.of(KEYS, TARGETS), true);
        assertNull(plan.settings);
        assertEquals(1, plan.bindings.changes.size());
        assertEquals(1, plan.targets.size());
        service.apply(plan);
        assertEquals(32, key.getKeyCode());
        assertEquals(KeyModifier.NONE, key.getKeyModifier());
        assertEquals(Arrays.asList("quality.legendary.name", "quality.epic.name"), targets.load("tools"));
        assertEquals(Collections.singletonList("quality.bow.name"), targets.load("bows"));
        assertTrue(ThirstPreviewConfig.showTooltip);
        PersonalBackupService.ApplyPreview hydration = service.preview(service.read(backup), EnumSet.of(HYDRATION));
        assertEquals(1, hydration.settings.changes().size());
        service.apply(hydration);
        assertFalse(ThirstPreviewConfig.showTooltip);
    }

    @Test public void stalePresetRollsBackEarlierChanges() throws IOException {
        ThirstPreviewConfig.showTooltip = false;
        targets.save("tools", Collections.singletonList("quality.legendary.name"));
        Path backup = service.exportCurrent();
        ThirstPreviewConfig.showTooltip = true;
        key.setKeyModifierAndCode(KeyModifier.SHIFT, 43);
        targets.save("tools", Collections.singletonList("quality.other.name"));
        PersonalBackupService.ApplyPreview plan = service.preview(service.read(backup),
                EnumSet.of(HYDRATION, KEYS, TARGETS), true);
        ThirstPreviewConfig.showTooltip = false;

        try {
            service.apply(plan);
            fail("Expected a stale review");
        } catch (PersonalBackupService.StaleBackupException expected) {
            assertEquals(0, expected.getSuppressed().length);
        }
        assertEquals(43, key.getKeyCode());
        assertEquals(KeyModifier.SHIFT, key.getKeyModifier());
        assertEquals(Collections.singletonList("quality.other.name"), targets.load("tools"));
    }

    @Test public void stalePresetRollsBackBothPortableLibraries() throws IOException {
        BindingProfileStore profiles = new BindingProfileStore(config);
        MobDropFavoritesStore favorites = new MobDropFavoritesStore(config.resolve(MobDropFavoritesStore.FILE_NAME).toFile());
        profiles.save(new BindingProfile("Imported", Collections.emptyMap()), false);
        writeFavorites("minecraft:zombie -1 -1");
        ThirstPreviewConfig.showTooltip = false;
        Path file = service.exportCurrent();
        assertTrue(profiles.replaceLibrary(profiles.library(), Collections.emptyMap()));
        assertTrue(favorites.replacePortableEntries(favorites.portableEntries(), Collections.emptyList()));
        ThirstPreviewConfig.showTooltip = true;
        PersonalBackupService.ApplyPreview review = service.preview(service.read(file), EnumSet.of(HYDRATION, PROFILES, FAVORITES));
        ThirstPreviewConfig.showTooltip = false;
        try {
            service.apply(review);
            fail("Expected stale restore confirmation");
        } catch (PersonalBackupService.StaleBackupException expected) {
            assertEquals(0, expected.getSuppressed().length);
        }
        assertTrue(profiles.names().isEmpty());
        assertTrue(favorites.portableEntries().isEmpty());
        assertFalse(service.hasUndo());
    }

    @Test public void rejectsDuplicateEnvelopeKeys() throws IOException {
        Path backup = service.exportCurrent();
        String valid = new String(Files.readAllBytes(backup), StandardCharsets.UTF_8);
        Files.write(backup, valid.replaceFirst("\\{", "{\"version\": 1,").getBytes(StandardCharsets.UTF_8));
        try {
            service.read(backup);
            fail("Expected duplicate JSON key rejection");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("Duplicate"));
        }
    }

    private JsonObject options(Path file) throws IOException {
        return PresetJson.decodeObject(Files.readAllBytes(file),6,2097152);
    }
    private static void dropLocks(JsonObject fields) {
        fields.remove("features.miningResync");
        for (String key : java.util.Arrays.asList("stalePackets","rsGear","rsHotbar","rsConfirm","lycanitesChampions","rageFix","sensesFix","lycanitesInControl")) fields.remove("features."+key);
        fields.entrySet().removeIf(entry -> entry.getKey().startsWith("itemlock.") || entry.getKey().startsWith("drops."));
    }

    @Test public void lockOptionsSurviveLegacyRestoreAndUndo() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file);
        JsonObject fields=backup.getAsJsonObject("options");
        assertEquals("false",fields.get("itemlock.ENABLED").getAsString());
        fields.addProperty("itemlock.ENABLED","true");
        fields.addProperty("itemlock.TRASH","false");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(TOOLS)));
        assertEquals(fields,options(service.exportCurrent()).get("options"));
        dropLocks(fields);
        backup.addProperty("version",10);
        dropPerformance(fields);
        fields.addProperty("camera.healthThreshold","56");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(TOOLS)));
        assertEquals("true",options(service.exportCurrent()).getAsJsonObject("options").get("itemlock.ENABLED").getAsString());
        service.undo(service.previewUndo());
        assertEquals("false",options(service.exportCurrent()).getAsJsonObject("options").get("itemlock.TRASH").getAsString());
    }

    @Test public void newFixesAreIndependentAndV18PreservesBothOnRestoreAndUndo() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file), fields=backup.getAsJsonObject("options");
        String senses="features.sensesFix", stats="features.lycanitesInControl";
        assertFalse(fields.get(senses).getAsBoolean());
        assertFalse(fields.get(stats).getAsBoolean());
        fields.addProperty(senses,"true");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        JsonObject first=options(service.exportCurrent()).getAsJsonObject("options");
        assertTrue(first.get(senses).getAsBoolean());
        assertFalse(first.get(stats).getAsBoolean());
        fields.addProperty(stats,"true");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        backup.addProperty("version",18);
        dropPerformance(fields);
        fields.remove(senses);
        fields.remove(stats);
        fields.addProperty("features.rageFix","true");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        for (boolean undo : new boolean[]{false,true}) {
            if (undo) service.undo(service.previewUndo());
            JsonObject after=options(service.exportCurrent()).getAsJsonObject("options");
            assertTrue(after.get(senses).getAsBoolean());
            assertTrue(after.get(stats).getAsBoolean());
            assertEquals(!undo,after.get("features.rageFix").getAsBoolean());
        }
    }

    @Test public void v17RestoresChampionSettingWithoutChangingRageFix() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file), fields=backup.getAsJsonObject("options");
        String key="features.rageFix";
        assertFalse(fields.get(key).getAsBoolean());
        fields.addProperty(key,"true");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        backup.addProperty("version",17);
        dropPerformance(fields);
        fields.remove("features.sensesFix");
        fields.remove("features.lycanitesInControl");
        fields.remove(key);
        fields.addProperty("features.lycanitesChampions","true");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        JsonObject after=options(service.exportCurrent()).getAsJsonObject("options");
        assertTrue(after.get(key).getAsBoolean());
        assertTrue(after.get("features.lycanitesChampions").getAsBoolean());
        service.undo(service.previewUndo());
        assertTrue(options(service.exportCurrent()).getAsJsonObject("options").get(key).getAsBoolean());
    }

    @Test public void v16LeavesChampionFixAsConfigured() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file), fields=backup.getAsJsonObject("options");
        dev.rlcraftceaddons.ceqol.client.BackupOptions.decode(fields);
        String key="features.lycanitesChampions";
        assertFalse(fields.get(key).getAsBoolean());
        fields.addProperty(key,"true");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        backup.addProperty("version",16);
        dropPerformance(fields);
        fields.remove("features.sensesFix");
        fields.remove("features.lycanitesInControl");
        fields.remove("features.rageFix");
        fields.remove(key);
        fields.addProperty("features.miningResync","false");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        assertTrue(options(service.exportCurrent()).getAsJsonObject("options").get(key).getAsBoolean());
        service.undo(service.previewUndo());
        assertTrue(options(service.exportCurrent()).getAsJsonObject("options").get(key).getAsBoolean());
    }

    @Test public void v15PreservesLocalTransferAndPacketGuardsOnRestoreAndUndo() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file), fields=backup.getAsJsonObject("options");
        String[] added={"stalePackets","rsGear","rsHotbar","rsConfirm","lycanitesChampions","rageFix","sensesFix","lycanitesInControl"};
        for(String key:added) {
            String name="features."+key;
            fields.addProperty(name,Boolean.toString(!fields.get(name).getAsBoolean()));
        }
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        JsonObject local=options(service.exportCurrent()).getAsJsonObject("options");
        backup.addProperty("version",15);
        dropPerformance(fields);
        for(String key:added) fields.remove("features."+key);
        fields.addProperty("features.miningResync","false");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        JsonObject changed=options(service.exportCurrent()).getAsJsonObject("options");
        assertEquals("false",changed.get("features.miningResync").getAsString());
        for(String key:added) assertEquals(local.get("features."+key),changed.get("features."+key));
        service.undo(service.previewUndo());
        assertEquals(local,options(service.exportCurrent()).getAsJsonObject("options"));
    }

    @Test public void v14KeepsLocalMiningSettingAcrossImportAndUndo() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file), fields=backup.getAsJsonObject("options");
        assertEquals("true",fields.get("features.miningResync").getAsString());
        fields.addProperty("features.miningResync","false");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        backup.addProperty("version",14);
        dropPerformance(fields);
        fields.remove("features.miningResync");
        for (String key : java.util.Arrays.asList("stalePackets","rsGear","rsHotbar","rsConfirm","lycanitesChampions","rageFix","sensesFix","lycanitesInControl")) fields.remove("features."+key);
        fields.addProperty("features.fishingSummary","false");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        JsonObject now=options(service.exportCurrent()).getAsJsonObject("options");
        assertEquals("false",now.get("features.miningResync").getAsString());
        assertEquals("false",now.get("features.fishingSummary").getAsString());
        service.undo(service.previewUndo());
        now=options(service.exportCurrent()).getAsJsonObject("options");
        assertEquals("false",now.get("features.miningResync").getAsString());
        assertEquals("true",now.get("features.fishingSummary").getAsString());
    }

    @Test public void v13PreservesSurvivingFiltersAndUndoRestoresRemovedOnes() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file), fields=backup.getAsJsonObject("options");
        fields.addProperty("drops.SELF","true");
        fields.addProperty("drops.disabledGroups","GEAR,BOOK");
        fields.addProperty("drops.details","ITEMS|minecraft:diamond|ORE|4bc8ff|1||,BOOKS|minecraft:mending|BOOK|c078ff|2||");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(TOOLS)));
        JsonObject saved=options(service.exportCurrent()).getAsJsonObject("options");
        assertEquals(fields,saved);
        backup.addProperty("version",13);
        dropPerformance(fields);
        fields.remove("features.miningResync");
        for (String key : java.util.Arrays.asList("stalePackets","rsGear","rsHotbar","rsConfirm","lycanitesChampions","rageFix","sensesFix","lycanitesInControl")) fields.remove("features."+key);
        for(String key:Arrays.asList("SELF","STAR","ARROWS","disabledGroups","details")) fields.remove("drops."+key);
        fields.addProperty("drops.ITEMS","minecraft:apple");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(TOOLS)));
        JsonObject live=options(service.exportCurrent()).getAsJsonObject("options");
        assertEquals("true",live.get("drops.SELF").getAsString());
        assertEquals("BOOKS|minecraft:mending|BOOK|c078ff|2||",live.get("drops.details").getAsString());
        service.undo(service.previewUndo());
        assertEquals(saved,options(service.exportCurrent()).get("options"));
    }

    @Test public void oldLocksDoNotResetNewProtection() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file), fields=backup.getAsJsonObject("options");
        fields.addProperty("itemlock.limit","22");
        for(String key:Arrays.asList("SMART","WARN","PREVENT","FOLLOW")) fields.addProperty("itemlock."+key,"true");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(TOOLS)));
        assertEquals(fields,options(service.exportCurrent()).get("options"));
        backup.addProperty("version",11);
        dropPerformance(fields);
        fields.remove("features.miningResync");
        for (String key : java.util.Arrays.asList("stalePackets","rsGear","rsHotbar","rsConfirm","lycanitesChampions","rageFix","sensesFix","lycanitesInControl")) fields.remove("features."+key);
        fields.entrySet().removeIf(entry->entry.getKey().startsWith("drops."));
        for(String key:Arrays.asList("SMART","WARN","PREVENT","FOLLOW","limit")) fields.remove("itemlock."+key);
        fields.addProperty("itemlock.TRASH","false");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(TOOLS)));
        JsonObject current=options(service.exportCurrent()).getAsJsonObject("options");
        assertEquals("22",current.get("itemlock.limit").getAsString());
        assertEquals("true",current.get("itemlock.FOLLOW").getAsString());
        assertEquals("false",current.get("itemlock.TRASH").getAsString());
    }

    private static void dropCamera(JsonObject fields) {
        dropLocks(fields);
        for (String field : Arrays.asList("returnOnDamage","returnOnAbsorption","blockLowHealth","guardMessages","healthThreshold"))
            fields.remove("camera."+field);
    }

    @Test public void cameraProtectionBacksUpAndV9PreservesCurrentValues() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file);
        JsonObject fields=backup.getAsJsonObject("options");
        for (String key : Arrays.asList("returnOnDamage","returnOnAbsorption","blockLowHealth","guardMessages")) {
            assertEquals("true",fields.get("camera."+key).getAsString());
            fields.addProperty("camera."+key,"false");
        }
        assertEquals("30",fields.get("camera.healthThreshold").getAsString());
        fields.addProperty("camera.healthThreshold","55");
        Files.write(file,PresetJson.encode(backup));
        PersonalBackupService.ApplyPreview plan=service.preview(service.read(file),EnumSet.of(TOOLS));
        assertEquals(5,plan.changeCount());
        service.apply(plan);
        assertEquals(fields,options(service.exportCurrent()).get("options"));
        service.undo(service.previewUndo());
        assertEquals("30",options(service.exportCurrent()).getAsJsonObject("options").get("camera.healthThreshold").getAsString());
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(TOOLS)));
        backup.addProperty("version",9);
        dropPerformance(fields);
        dropCamera(fields);
        fields.addProperty("actions.CAMERA","true");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(TOOLS)));
        assertEquals("55",options(service.exportCurrent()).getAsJsonObject("options").get("camera.healthThreshold").getAsString());
        service.undo(service.previewUndo());
        assertEquals("false",options(service.exportCurrent()).getAsJsonObject("options").get("camera.guardMessages").getAsString());
    }

    @Test public void v8PreservesSoundVolumeDuringRestoreAndUndo() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file);
        JsonObject fields=backup.getAsJsonObject("options");
        fields.addProperty("sounds.volume","30");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(SOUNDS)));
        backup.addProperty("version",8);
        dropPerformance(fields);
        dropCamera(fields);
        fields.remove("sounds.volume");
        fields.addProperty("sounds.enabled","true");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(SOUNDS)));
        assertEquals("30",options(service.exportCurrent()).getAsJsonObject("options").get("sounds.volume").getAsString());
        service.undo(service.previewUndo());
        assertEquals("30",options(service.exportCurrent()).getAsJsonObject("options").get("sounds.volume").getAsString());
    }

    @Test public void v7KeepsNetherSettingDuringRestoreAndUndo() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file);
        JsonObject fields=backup.getAsJsonObject("options");
        fields.addProperty("features.netherCleanup","false");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        backup.addProperty("version",7);
        dropPerformance(fields);
        dropCamera(fields);
        fields.remove("sounds.volume");
        fields.remove("features.netherCleanup");
        fields.addProperty("features.carpetCleanup","false");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        JsonObject live=options(service.exportCurrent()).getAsJsonObject("options");
        assertEquals("false",live.get("features.netherCleanup").getAsString());
        assertEquals("false",live.get("features.carpetCleanup").getAsString());
        service.undo(service.previewUndo());
        live=options(service.exportCurrent()).getAsJsonObject("options");
        assertEquals("false",live.get("features.netherCleanup").getAsString());
        assertEquals("true",live.get("features.carpetCleanup").getAsString());
    }

    @Test public void v6RestoresFeaturesWithoutOverwritingCleanupSwitches() throws Exception {
        Path file = service.exportCurrent();
        JsonObject backup = options(file);
        JsonObject fields = backup.getAsJsonObject("options");
        fields.addProperty("features.raidsCleanup","false");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        backup.addProperty("version",6);
        dropPerformance(fields);
        fields.remove("features.raidsCleanup");
        fields.remove("features.carpetCleanup");
        dropCamera(fields);
        fields.remove("sounds.volume");
        fields.remove("features.netherCleanup");
        fields.addProperty("features.warnWither","true");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        JsonObject live=options(service.exportCurrent()).getAsJsonObject("options");
        assertEquals("false",live.get("features.raidsCleanup").getAsString());
        assertEquals("true",live.get("features.carpetCleanup").getAsString());
        assertEquals("true",live.get("features.warnWither").getAsString());
    }

    private static void dropDisplay(JsonObject fields) {
        fields.remove("features.raidsCleanup");
        fields.remove("features.carpetCleanup");
        dropCamera(fields);
        fields.remove("sounds.volume");
        fields.remove("features.netherCleanup");
        fields.remove("mobs.labelPriority");
        for (String type : Arrays.asList("rare","champion","blight"))
            for (String part : Arrays.asList("Color","Glow","Label","Box"))
                fields.remove("mobs."+type+part);
    }

    @Test public void legacyHighlightRestorePreservesNewOptions() throws Exception {
        legacyHighlightRestore(4);
    }

    @Test public void v5RestoreAndUndoKeepDisplayOverrides() throws Exception {
        legacyHighlightRestore(5);
    }

    private void legacyHighlightRestore(int schema) throws Exception {
        Path file = service.exportCurrent();
        JsonObject backup = options(file);
        assertEquals(22, backup.get("version").getAsInt());
        JsonObject fields = backup.getAsJsonObject("options");
        fields.addProperty("mobs.rareBox","false");
        fields.addProperty("mobs.championColor","255");
        fields.addProperty("mobs.blightLabel","false");
        fields.addProperty("mobs.labelPriority","STARS");
        fields.addProperty("mobs.glowRange","25");
        fields.addProperty("mobs.glowLimit","7");
        fields.addProperty("mobs.avoidOverlap","false");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(MOBS)));
        assertEquals(7,service.previewUndo().changes.changeCount());
        assertEquals(fields,options(service.exportCurrent()).get("options"));
        dropDisplay(fields);
        if (schema==4) for (String key : Arrays.asList("mobs.glowRange","mobs.glowLimit","mobs.avoidOverlap")) fields.remove(key);
        Files.write(file,PresetJson.encode(backup));
        try { service.read(file); fail("accepted incomplete v7"); } catch (IOException expected) {}
        backup.addProperty("version",schema);
        dropPerformance(fields);
        fields.addProperty("mobs.stars","6");
        Files.write(file,PresetJson.encode(backup));
        PersonalBackupService.ApplyPreview plan = service.preview(service.read(file),EnumSet.of(MOBS));
        assertEquals(1,plan.changeCount());
        service.apply(plan);
        // Simulate upgrading with an older undo file still on disk.
        Path checkpoint = config.resolve("ceqol/personal-backup-undo/last.json");
        JsonObject oldUndo = options(checkpoint);
        oldUndo.addProperty("version",schema);
        dropPerformance(oldUndo.getAsJsonObject("options_before"));
        dropPerformance(oldUndo.getAsJsonObject("options_after"));
        dropDisplay(oldUndo.getAsJsonObject("options_before"));
        dropDisplay(oldUndo.getAsJsonObject("options_after"));
        if (schema==4)
        for (String section : Arrays.asList("options_before","options_after"))
            for (String key : Arrays.asList("mobs.glowRange","mobs.glowLimit","mobs.avoidOverlap"))
                oldUndo.getAsJsonObject(section).remove(key);
        Files.write(checkpoint,PresetJson.encode(oldUndo));
        service = newService();
        service.undo(service.previewUndo());
        JsonObject live = options(service.exportCurrent()).getAsJsonObject("options");
        assertEquals("3",live.get("mobs.stars").getAsString());
        assertEquals("STARS",live.get("mobs.labelPriority").getAsString());
        assertEquals("255",live.get("mobs.championColor").getAsString());
        assertEquals("false",live.get("mobs.rareBox").getAsString());
        assertEquals("false",live.get("mobs.blightLabel").getAsString());
        assertEquals("25",live.get("mobs.glowRange").getAsString());
        assertEquals("7",live.get("mobs.glowLimit").getAsString());
        assertEquals("false",live.get("mobs.avoidOverlap").getAsString());
    }

    @Test public void optionsRoundTripWithSelectiveUndoAndPins() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file);
        JsonObject fields=backup.getAsJsonObject("options");
        fields.addProperty("features.warnWither","true");
        fields.addProperty("actions.POINT","true");
        fields.addProperty("containers.range","84");
        fields.addProperty("mobs.extra","test:goose,test:goat");
        fields.addProperty("mobs.stars","5");
        fields.addProperty("sounds.rules","aegis,minecraft:block.anvil.use");
        fields.addProperty("sounds.presets","THUNDER");
        fields.addProperty("menu.favorites","CHAMPION,QUICK_POINT");
        Files.write(file,PresetJson.encode(backup));
        PersonalBackupService.Snapshot imported=service.read(file);
        assertEquals(12, imported.groups().size());
        assertEquals(2,service.preview(imported,EnumSet.of(MOBS)).changeCount());
        PersonalBackupService.ApplyPreview all=service.preview(imported,EnumSet.range(FEATURES,PINS));
        assertEquals(8, all.changeCount());
        service.apply(all);
        assertEquals(fields,options(service.exportCurrent()).get("options"));
        Path tools=config.resolve("ceqol-tools.cfg");
        Files.write(tools,new String(Files.readAllBytes(tools),StandardCharsets.UTF_8)
                .replace("stars=5","stars=7").getBytes(StandardCharsets.UTF_8));
        service=newService();
        PersonalBackupService.UndoPreview undo=service.previewUndo();
        assertEquals(1,undo.skippedCount);
        assertEquals(7,undo.changes.changeCount());
        service.undo(undo);
        JsonObject restored=options(service.exportCurrent()).getAsJsonObject("options");
        assertEquals("7",restored.get("mobs.stars").getAsString());
        assertEquals("",restored.get("menu.favorites").getAsString());
        assertEquals("false",restored.get("actions.POINT").getAsString());
        assertEquals("",restored.get("sounds.rules").getAsString());
    }
    @Test public void rejectInvalidOptionsAndKeepV3Readable() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file);
        JsonObject fields=backup.getAsJsonObject("options");
        for(String[] bad:new String[][]{{"mobs.stars","500"},{"menu.favorites","UNKNOWN"},
                {"actions.POINT","yes"},{"sounds.presets","WRONG"},{"unknown","true"}}){
            JsonObject changed=optionsFrom(backup);
            changed.getAsJsonObject("options").addProperty(bad[0],bad[1]);
            Files.write(file,PresetJson.encode(changed));
            try { service.read(file); fail(bad[0]); } catch(IOException expected) {}
        }
        assertTrue(fields.size()>50);
        backup.remove("options");backup.addProperty("version",3);
        Files.write(file,PresetJson.encode(backup));
        assertEquals(7,service.read(file).groups().size());
    }
    private static JsonObject optionsFrom(JsonObject obj)throws IOException{
        return PresetJson.decodeObject(PresetJson.encode(obj),6,2097152);
    }

    @Test public void editedValuesRejectStaleReviewBeforeOverwritingOrLosingUndo() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file);
        JsonObject fields=backup.getAsJsonObject("options");
        fields.addProperty("containers.range","90");
        fields.addProperty("features.warnWither","true");
        Files.write(file,PresetJson.encode(backup));
        PersonalBackupService.Snapshot snapshot=service.read(file);
        PersonalBackupService.ApplyPreview first=service.preview(snapshot,EnumSet.of(TOOLS,FEATURES));
        service.apply(service.preview(snapshot,EnumSet.of(TOOLS)));
        try {service.apply(first);fail("stale");}catch(PersonalBackupService.StaleBackupException expected){}
        assertEquals("false",options(service.exportCurrent()).getAsJsonObject("options").get("features.warnWither").getAsString());
        assertEquals(1,service.previewUndo().changes.changeCount());
        service.undo(service.previewUndo());
        assertEquals("64",options(service.exportCurrent()).getAsJsonObject("options").get("containers.range").getAsString());
    }

    @Test public void optionWritesRollBackWhenMenuCannotBeWritten() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file);
        JsonObject fields=backup.getAsJsonObject("options");
        fields.addProperty("containers.range","90");
        fields.addProperty("features.warnWither","true");
        fields.addProperty("menu.favorites","BLIGHT");
        Files.write(file,PresetJson.encode(backup));
        PersonalBackupService.ApplyPreview plan=service.preview(service.read(file),EnumSet.range(FEATURES,PINS));
        Files.createDirectory(config.resolve("ceqol-navigation.cfg.bak"));
        Files.write(config.resolve("ceqol-navigation.cfg"),new byte[0]);
        try {service.apply(plan);fail("blocked backup path");}catch(IOException expected){}
        JsonObject restored=options(service.exportCurrent()).getAsJsonObject("options");
        assertEquals("64",restored.get("containers.range").getAsString());
        assertEquals("false",restored.get("features.warnWither").getAsString());
        assertFalse(service.hasUndo());
    }
    private static final String[] PERFORMANCE={"perfHud","perfLog","tileScan","particleCap","farEffects","farCreatures","filterCheck"};
    private static void dropPierce(JsonObject fields) {
        fields.remove("features.lycanitesPierce");
        for (dev.rlcraftceaddons.ceqol.config.PierceSettings.Option o:
                dev.rlcraftceaddons.ceqol.config.PierceSettings.Option.values()) fields.remove(o.field());
    }

    private static void dropPerformance(JsonObject fields) {
        dropPierce(fields);
        fields.remove("features.lycanitesInfernal");
        for(String id:PERFORMANCE) fields.remove("features."+id);
    }

    @Test public void pierceSettingsRoundTripAndSurviveV21() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file), fields=backup.getAsJsonObject("options");
        assertFalse(fields.get("features.lycanitesPierce").getAsBoolean());
        for(String id:new String[]{"lycanitesPierce","pierceScale","pierceLimit","piercePlayers","pierceEnchant","pierceResist"})
            fields.addProperty("features."+id,Boolean.toString(id.equals("lycanitesPierce")));
        fields.addProperty("features.pierceCap","22");
        fields.addProperty("features.piercePercent","65");
        Files.write(file,PresetJson.encode(backup));
        PersonalBackupService.ApplyPreview plan=service.preview(service.read(file),EnumSet.of(FEATURES));
        assertEquals(8,plan.changeCount());
        service.apply(plan);
        assertEquals(fields,options(service.exportCurrent()).get("options"));
        service.undo(service.previewUndo());
        assertEquals("30",options(service.exportCurrent()).getAsJsonObject("options").get("features.pierceCap").getAsString());
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        JsonObject expected=options(service.exportCurrent()).getAsJsonObject("options");
        backup.addProperty("version",21);
        dropPierce(fields);
        fields.addProperty("features.perfHud","true");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        expected.addProperty("features.perfHud","true");
        assertEquals(expected,options(service.exportCurrent()).get("options"));
        service.undo(service.previewUndo());
        expected.addProperty("features.perfHud","false");
        assertEquals(expected,options(service.exportCurrent()).get("options"));
    }

    @Test public void infernalFeatureRoundTripAndSurviveV20() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file), fields=backup.getAsJsonObject("options");
        String key="features.lycanitesInfernal";
        assertFalse(fields.get(key).getAsBoolean());
        fields.addProperty(key,"true");
        Files.write(file,PresetJson.encode(backup));
        PersonalBackupService.ApplyPreview plan=service.preview(service.read(file),EnumSet.of(FEATURES));
        assertEquals(1,plan.changeCount());
        service.apply(plan);
        assertEquals(fields,options(service.exportCurrent()).get("options"));
        service.undo(service.previewUndo());
        assertFalse(options(service.exportCurrent()).getAsJsonObject("options").get(key).getAsBoolean());
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        backup.addProperty("version",20);
        dropPierce(fields);
        fields.remove(key);
        fields.addProperty("features.perfHud","true");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        for (boolean undo:new boolean[]{false,true}) {
            if(undo) service.undo(service.previewUndo());
            JsonObject now=options(service.exportCurrent()).getAsJsonObject("options");
            assertTrue(now.get(key).getAsBoolean());
            assertEquals(!undo,now.get("features.perfHud").getAsBoolean());
        }
    }

    @Test public void performanceSettingsRoundTripAndSurviveV19() throws Exception {
        Path file=service.exportCurrent();
        JsonObject backup=options(file), fields=backup.getAsJsonObject("options");
        for (String id:PERFORMANCE) {
            assertFalse(fields.get("features."+id).getAsBoolean());
            fields.addProperty("features."+id,"true");
        }
        Files.write(file,PresetJson.encode(backup));
        PersonalBackupService.ApplyPreview plan=service.preview(service.read(file),EnumSet.of(FEATURES));
        assertEquals(7,plan.changeCount());
        service.apply(plan);
        assertEquals(fields,options(service.exportCurrent()).get("options"));
        service.undo(service.previewUndo());
        for (String id:PERFORMANCE)
            assertFalse(options(service.exportCurrent()).getAsJsonObject("options").get("features."+id).getAsBoolean());
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        backup.addProperty("version",19);
        dropPerformance(fields);
        fields.addProperty("features.rageFix","true");
        Files.write(file,PresetJson.encode(backup));
        service.apply(service.preview(service.read(file),EnumSet.of(FEATURES)));
        for (boolean undo:new boolean[]{false,true}) {
            if(undo) service.undo(service.previewUndo());
            JsonObject now=options(service.exportCurrent()).getAsJsonObject("options");
            for(String id:PERFORMANCE) assertTrue(now.get("features."+id).getAsBoolean());
            assertEquals(!undo,now.get("features.rageFix").getAsBoolean());
        }
    }
}
