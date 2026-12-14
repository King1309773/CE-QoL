package dev.rlcraftceaddons.ceqol.presets;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.rlcraftceaddons.ceqol.presets.SharedSettingsService.Preview;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Collections;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class SharedSettingsServiceTest {
    private static final String SHARED_DIRECTORY_OVERRIDE = "ceqol.helperSettingsDirectory";
    private static final String ORIGINALS = "helper-settings-originals-*.json";
    @Rule public final TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void undoesOnlyTheReviewedValuesStillMatchingTheLastApplication() throws Exception {
        Path minecraft = folder.newFolder().toPath().toRealPath();
        Path source = instance(minecraft, "Old instance");
        Path target = instance(minecraft, "New instance");
        Path library = minecraft.resolve("shared");
        Path file = target.resolve("firstaid.cfg");
        Files.write(source.resolve("firstaid.cfg"), firstAidPosition(18, 22));
        Files.write(file, firstAidPosition(0, 0));
        SharedSettingsService destination = service(target, library);
        assertFalse(destination.hasUndo());
        destination.schedule(destination.preview(service(source, library).exportCurrent()));
        SharedSettingsService.applyOnStartup(target);
        assertTrue(destination.hasUndo());

        Files.write(file, firstAidPosition(18, 99));
        Preview undo = destination.previewUndo();
        assertEquals(Collections.singletonList("general.overlay.xOffset"), undo.changes.get(0).keys);
        assertEquals(1, undo.changes.get(0).skipped);
        destination.schedule(undo);
        assertArrayEquals(firstAidPosition(18, 99), Files.readAllBytes(file));
        assertTrue(destination.cancel());
        assertTrue(destination.hasUndo());
        destination.schedule(undo);

        // A value excluded at preview must never enter the queued undo, even if it now matches.
        Files.write(file, firstAidPosition(18, 22));
        SharedSettingsService.applyOnStartup(target);
        assertArrayEquals(firstAidPosition(0, 22), Files.readAllBytes(file));
        assertEquals("undone", destination.status());
        assertFalse(destination.hasUndo());
    }

    @Test
    public void keepsEditsMadeBetweenTheUndoPreviewAndRestart() throws Exception {
        Path minecraft = folder.newFolder().toPath().toRealPath();
        Path source = instance(minecraft, "Old instance");
        Path target = instance(minecraft, "New instance");
        Path library = minecraft.resolve("shared");
        Path file = target.resolve("firstaid.cfg");
        Files.write(source.resolve("firstaid.cfg"), firstAidPosition(18, 22));
        Files.write(file, firstAidPosition(0, 0));
        SharedSettingsService destination = service(target, library);
        destination.schedule(destination.preview(service(source, library).exportCurrent()));
        SharedSettingsService.applyOnStartup(target);
        destination.schedule(destination.previewUndo());

        Files.write(file, firstAidPosition(18, 77));
        SharedSettingsService.applyOnStartup(target);
        assertArrayEquals(firstAidPosition(0, 77), Files.readAllBytes(file));
        assertEquals("undone", destination.status());
        assertFalse(destination.hasUndo());
    }

    @Test
    public void interruptedRollbackCleanupDoesNotConsumeTheUndoHistory() throws Exception {
        Path minecraft = folder.newFolder().toPath().toRealPath();
        Path source = instance(minecraft, "Old instance");
        Path target = instance(minecraft, "New instance");
        Path library = minecraft.resolve("shared");
        Path file = target.resolve("firstaid.cfg");
        byte[] before = firstAidPosition(0, 0);
        byte[] applied = firstAidPosition(18, 22);
        Files.write(source.resolve("firstaid.cfg"), applied);
        Files.write(file, before);
        SharedSettingsService destination = service(target, library);
        destination.schedule(destination.preview(service(source, library).exportCurrent()));
        SharedSettingsService.applyOnStartup(target);
        destination.schedule(destination.previewUndo());

        simulateInterruptedWrite(target, "firstaid", "firstaid.cfg", applied, before);
        Files.write(file, applied);
        Path marker = target.resolve("ceqol/helper-settings-recovered.json");
        Files.move(target.resolve("ceqol/helper-settings-in-progress.json"), marker);
        Files.delete(target.resolve("ceqol/helper-settings-pending.json"));
        assertFalse(destination.hasUndo());

        SharedSettingsService.applyOnStartup(target);
        assertArrayEquals(applied, Files.readAllBytes(file));
        assertEquals("recovered", destination.status());
        assertFalse(Files.exists(marker));
        assertTrue(destination.hasUndo());
    }

    @Test
    public void legacyArchiveUndoesOnlyByteIdenticalFiles() throws Exception {
        Path minecraft = folder.newFolder().toPath().toRealPath();
        Path target = instance(minecraft, "New instance");
        Path file = target.resolve("firstaid.cfg");
        byte[] original = firstAidPosition(0, 0);
        byte[] applied = firstAidPosition(18, 22);
        Files.createDirectories(target.resolve("ceqol"));
        simulateInterruptedWrite(target, "firstaid", "firstaid.cfg", original, applied);
        Files.move(target.resolve("ceqol/helper-settings-in-progress.json"),
                target.resolve("ceqol/helper-settings-originals-1700000000000.json"));
        SharedSettingsService destination = service(target, minecraft.resolve("shared"));
        Files.write(file, addon(applied));
        assertTrue(destination.hasUndo());
        assertFalse(destination.previewUndo().hasChanges());
        Files.write(file, applied);
        destination.schedule(destination.previewUndo());
        SharedSettingsService.applyOnStartup(target);
        assertArrayEquals(original, Files.readAllBytes(file));
        assertEquals("undone", destination.status());
    }

    @Test
    public void usesTheSameLibraryAcrossPclUpdatesAndAppliesOnlyOnStartup() throws IOException {
        Path minecraft = folder.newFolder("pcl").toPath().toRealPath().resolve(".minecraft");
        Path source = instance(minecraft, "CEAddons v涛.4");
        Path target = instance(minecraft, "CEAddons v涛.5");
        String override = System.getProperty(SHARED_DIRECTORY_OVERRIDE);
        Path library;
        try {
            System.clearProperty(SHARED_DIRECTORY_OVERRIDE);
            library = SharedSettingsService.sharedDirectory(source);
            assertEquals(minecraft.resolve("ceqol-shared/helper-settings"), library);
            assertEquals(library, SharedSettingsService.sharedDirectory(target));
        } finally {
            if (override != null) System.setProperty(SHARED_DIRECTORY_OVERRIDE, override);
        }

        byte[] oldSettings = firstAid(18, true);
        byte[] original = withNewerOption(firstAid(0, false));
        Files.write(source.resolve("firstaid.cfg"), oldSettings);
        Files.write(target.resolve("firstaid.cfg"), original);
        SharedSettingsService sourceService = service(source, library);
        SharedSettingsService targetService = service(target, library);

        Path exported = sourceService.exportCurrent();
        assertEquals(library, exported.getParent());
        assertEquals(Collections.singletonList(exported), targetService.profiles());
        Preview preview = targetService.preview(exported);
        assertTrue(preview.hasChanges());
        assertEquals("CEAddons v涛.4", preview.source);
        assertEquals(Collections.singletonList("general.overlay.xOffset"), preview.changes.get(0).keys);
        assertArrayEquals(original, Files.readAllBytes(target.resolve("firstaid.cfg")));
        assertEquals("", targetService.status());
        targetService.schedule(preview);
        assertEquals("pending", targetService.status());
        assertArrayEquals(original, Files.readAllBytes(target.resolve("firstaid.cfg")));

        SharedSettingsService.applyOnStartup(source);
        assertArrayEquals(oldSettings, Files.readAllBytes(source.resolve("firstaid.cfg")));
        assertFalse(Files.exists(source.resolve("ceqol")));
        SharedSettingsService.applyOnStartup(target);
        assertEquals("applied", targetService.status());
        assertArrayEquals(withNewerOption(firstAid(18, false)), Files.readAllBytes(target.resolve("firstaid.cfg")));
        assertArrayEquals(original, originalFirstAid(target));
        assertFalse(targetService.cancel());
    }

    @Test
    public void cancelRemovesOnlyQueuedApplication() throws IOException {
        Path minecraft = folder.newFolder().toPath().toRealPath();
        Path source = instance(minecraft, "Old instance");
        Path target = instance(minecraft, "New instance");
        Path library = minecraft.resolve("shared");
        byte[] original = firstAid(0, false);
        Files.write(source.resolve("firstaid.cfg"), firstAid(18, true));
        Files.write(target.resolve("firstaid.cfg"), original);
        SharedSettingsService destination = service(target, library);
        Path profile = service(source, library).exportCurrent();

        destination.schedule(destination.preview(profile));
        assertTrue(destination.cancel());
        assertFalse(destination.cancel());
        SharedSettingsService.applyOnStartup(target);
        assertArrayEquals(original, Files.readAllBytes(target.resolve("firstaid.cfg")));
        assertEquals("", destination.status());
        assertEquals(Collections.singletonList(profile), destination.profiles());
        assertFalse(hasOriginals(target));
    }

    @Test
    public void refusesAStaleManagedEditBeforeWritingAnyFile() throws IOException {
        Path minecraft = folder.newFolder().toPath().toRealPath();
        Path source = instance(minecraft, "Old instance");
        Path target = instance(minecraft, "New instance");
        Path library = minecraft.resolve("shared");
        Path firstAid = target.resolve("firstaid.cfg");
        Path spartan = target.resolve("spartanhudbaubles.cfg");
        byte[] original = firstAid(0, false);
        Files.write(source.resolve("firstaid.cfg"), firstAid(18, true));
        Files.write(source.resolve("spartanhudbaubles.cfg"), spartan(14));
        Files.write(firstAid, original);
        Files.write(spartan, spartan(0));
        SharedSettingsService destination = service(target, library);
        Preview preview = destination.preview(service(source, library).exportCurrent());
        assertEquals(2, preview.changes.size());
        destination.schedule(preview);
        Files.write(spartan, spartan(99));

        SharedSettingsService.applyOnStartup(target);
        assertEquals("changed", destination.status());
        assertArrayEquals(original, Files.readAllBytes(firstAid));
        assertArrayEquals(spartan(99), Files.readAllBytes(spartan));
        assertFalse(hasOriginals(target));
    }

    @Test
    public void mergesUnrelatedEditsMadeAfterPreviewAndBacksUpTheLatestBytes() throws IOException {
        Path minecraft = folder.newFolder().toPath().toRealPath();
        Path source = instance(minecraft, "Old instance");
        Path target = instance(minecraft, "New instance");
        Path library = minecraft.resolve("shared");
        Path firstAid = target.resolve("firstaid.cfg");
        Files.write(source.resolve("firstaid.cfg"), firstAid(18, false));
        Files.write(firstAid, firstAid(0, false));
        SharedSettingsService destination = service(target, library);
        destination.schedule(destination.preview(service(source, library).exportCurrent()));
        byte[] newer = addon(firstAid(0, true));
        Files.write(firstAid, newer);

        SharedSettingsService.applyOnStartup(target);
        assertEquals("applied", destination.status());
        assertArrayEquals(addon(firstAid(18, true)), Files.readAllBytes(firstAid));
        assertArrayEquals(newer, originalFirstAid(target));
    }

    @Test
    public void previewBelongsToItsReviewedDestination() throws IOException {
        Path minecraft = folder.newFolder().toPath().toRealPath();
        Path source = instance(minecraft, "Old instance");
        Path target = instance(minecraft, "New instance");
        Path other = instance(minecraft, "Another instance");
        Path library = minecraft.resolve("shared");
        Files.write(source.resolve("firstaid.cfg"), firstAid(18, true));
        Files.write(target.resolve("firstaid.cfg"), firstAid(0, false));
        Path profile = service(source, library).exportCurrent();
        Preview reviewed = service(target, library).preview(profile);
        assertTrue(reviewed.hasChanges());
        SharedSettingsService destination = service(other, library);
        try {
            destination.schedule(reviewed);
            fail("A preview must never schedule writes in another instance");
        } catch (IOException expected) {
            assertEquals("", destination.status());
        }
    }

    @Test
    public void anotherProcessCannotConsumeAnInUseApplication() throws IOException {
        Path minecraft = folder.newFolder().toPath().toRealPath();
        Path source = instance(minecraft, "Old instance");
        Path target = instance(minecraft, "New instance");
        Path library = minecraft.resolve("shared");
        Files.write(source.resolve("firstaid.cfg"), firstAid(18, true));
        byte[] original = firstAid(0, false);
        Files.write(target.resolve("firstaid.cfg"), original);
        SharedSettingsService destination = service(target, library);
        destination.schedule(destination.preview(service(source, library).exportCurrent()));
        try (FileChannel channel = FileChannel.open(target.resolve("ceqol/helper-settings.lock"), StandardOpenOption.WRITE);
                FileLock lock = channel.lock()) {
            try {
                SharedSettingsService.applyOnStartup(target);
                fail("The pending operation is owned by another process");
            } catch (IOException expected) {
                assertEquals("pending", destination.status());
                assertArrayEquals(original, Files.readAllBytes(target.resolve("firstaid.cfg")));
            }
        }
        SharedSettingsService.applyOnStartup(target);
        assertEquals("applied", destination.status());
        assertArrayEquals(firstAid(18, false), Files.readAllBytes(target.resolve("firstaid.cfg")));
    }

    @Test
    public void recoversAnInterruptedApplicationBeforeReadingAnotherProfile() throws Exception {
        Path minecraft = folder.newFolder().toPath().toRealPath();
        Path source = instance(minecraft, "Old instance");
        Path target = instance(minecraft, "New instance");
        Path library = minecraft.resolve("shared");
        byte[] original = firstAid(0, false);
        byte[] applied = firstAid(18, false);
        Files.write(source.resolve("firstaid.cfg"), firstAid(18, true));
        Files.write(target.resolve("firstaid.cfg"), original);
        SharedSettingsService destination = service(target, library);
        destination.schedule(destination.preview(service(source, library).exportCurrent()));
        simulateInterruptedWrite(target, "firstaid", "firstaid.cfg", original, applied);

        SharedSettingsService.applyOnStartup(target);
        assertEquals("recovered", destination.status());
        assertArrayEquals(original, Files.readAllBytes(target.resolve("firstaid.cfg")));
        assertFalse(Files.exists(target.resolve("ceqol/helper-settings-in-progress.json")));
        assertFalse(Files.exists(target.resolve("ceqol/helper-settings-pending.json")));
    }

    @Test
    public void recoversTheWrittenXaeroProfileAfterTheActiveProfileChanges() throws Exception {
        Path minecraft = folder.newFolder().toPath().toRealPath();
        Path source = instance(minecraft, "Old instance");
        Path target = instance(minecraft, "New instance");
        Path library = minecraft.resolve("shared");
        Files.createDirectories(source.resolve("xaero/minimap/profiles"));
        Files.createDirectories(target.resolve("xaero/minimap/profiles"));
        Files.write(source.resolve("xaero/minimap/profiles/default.cfg"), bytes("minimap_size = 168\n"));
        Path selector = target.resolve("xaero/minimap/client.cfg");
        String oldRelative = "xaero/minimap/profiles/mining.cfg";
        Path next = target.resolve("xaero/minimap/profiles/travel.cfg");
        byte[] original = bytes("minimap_size = 120\n");
        byte[] applied = bytes("minimap_size = 168\n");
        byte[] nextProfile = bytes("minimap_size = 220\n");
        byte[] nextActive = bytes("current_profile = travel\n");
        Files.write(selector, bytes("current_profile = mining\n"));
        Files.write(target.resolve(oldRelative), original);
        Files.write(next, nextProfile);
        SharedSettingsService destination = service(target, library);
        destination.schedule(destination.preview(service(source, library).exportCurrent()));
        simulateInterruptedWrite(target, "xaerominimap.profile", oldRelative, original, applied);
        Files.write(selector, nextActive);

        SharedSettingsService.applyOnStartup(target);
        assertEquals("recovered", destination.status());
        assertArrayEquals(original, Files.readAllBytes(target.resolve(oldRelative)));
        assertArrayEquals(nextProfile, Files.readAllBytes(next));
        assertArrayEquals(nextActive, Files.readAllBytes(selector));
    }

    private static void simulateInterruptedWrite(Path config, String id, String relative,
            byte[] original, byte[] applied) throws Exception {
        JsonObject entry = new JsonObject();
        entry.addProperty("path", relative);
        entry.addProperty("original", Base64.getEncoder().encodeToString(original));
        entry.addProperty("applied", Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(applied)));
        JsonObject files = new JsonObject();
        files.add(id, entry);
        JsonObject journal = new JsonObject();
        journal.addProperty("format", "ceqol-helper-originals");
        journal.addProperty("version", 1);
        journal.add("files", files);
        Files.write(config.resolve("ceqol/helper-settings-in-progress.json"), PresetJson.encode(journal));
        Files.write(config.resolve(relative), applied);
    }

    private static Path instance(Path minecraft, String name) throws IOException {
        return Files.createDirectories(minecraft.resolve("versions").resolve(name).resolve("config"));
    }

    private static SharedSettingsService service(Path config, Path library) {
        return new SharedSettingsService(config, library, ignored -> true);
    }

    private static byte[] firstAid(int offset, boolean hardMode) {
        return bytes("# Current pack\n"
                + "general {\n    B:hardMode=" + hardMode + "\n    overlay {\n"
                + "        I:xOffset=" + offset + "\n    }\n}\n");
    }

    private static byte[] firstAidPosition(int x, int y) {
        return bytes("general {\n    overlay {\n        I:xOffset=" + x + "\n        I:yOffset=" + y + "\n    }\n}\n");
    }

    private static byte[] spartan(int offset) {
        return bytes("~CONFIG_VERSION: 1\nclient {\n    I:offset_x=" + offset + "\n}\n");
    }

    private static byte[] addon(byte[] existing) {
        return bytes("# Another mod changed a retained option\n" + new String(existing, StandardCharsets.UTF_8));
    }

    private static byte[] withNewerOption(byte[] existing) {
        return bytes(new String(existing, StandardCharsets.UTF_8).replace("    }\n", "        B:newerSetting=true\n    }\n"));
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static boolean hasOriginals(Path config) throws IOException {
        Path journal = config.resolve("ceqol");
        if (!Files.exists(journal)) return false;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(journal, ORIGINALS)) {
            return files.iterator().hasNext();
        }
    }

    private static byte[] originalFirstAid(Path config) throws IOException {
        try (DirectoryStream<Path> files = Files.newDirectoryStream(config.resolve("ceqol"), ORIGINALS)) {
            Path backup = files.iterator().next();
            JsonObject archive = new JsonParser().parse(new String(Files.readAllBytes(backup), StandardCharsets.UTF_8))
                    .getAsJsonObject();
            JsonObject entry = archive.getAsJsonObject("files").getAsJsonObject("firstaid");
            assertEquals("firstaid.cfg", entry.get("path").getAsString());
            return Base64.getDecoder().decode(entry.get("original").getAsString());
        }
    }
}
