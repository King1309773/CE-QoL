package dev.rlcraftceaddons.ceqol.presets;

import com.google.gson.JsonObject;
import dev.rlcraftceaddons.ceqol.presets.PresetService.Library;
import dev.rlcraftceaddons.ceqol.presets.PresetService.LibraryEntry;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public final class PresetLibraryTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private Path config;
    private PresetService service;

    @Before public void setup() {
        config = temp.getRoot().toPath();
        service = new PresetService(config, () -> fail("Library operations must not apply settings"));
    }

    @Test public void listingReportsActualGroupsInSchemaOrder() throws IOException {
        JsonObject fishing = service.defaults("fishing");
        JsonObject groups = new JsonObject();
        groups.add("fishing", fishing.getAsJsonObject("settings").get("fishing"));
        groups.add("hydration", service.defaults("hydration").getAsJsonObject("settings").get("hydration"));
        JsonObject shared = PresetJson.document("Shared setup", groups);
        Files.write(service.directory("imports").resolve("Downloaded.json"), PresetJson.encode(shared));
        LibraryEntry imported = entry(Library.IMPORTS, "Downloaded");
        assertEquals("Shared setup", imported.documentName());
        assertEquals(Arrays.asList("hydration", "fishing"), imported.groups());
        assertTrue(service.entries(Library.PRESETS).isEmpty());
    }

    @Test public void renameUpdatesFileAndDocumentNameAndKeepsSettings() throws IOException {
        JsonObject original = save("Evening", "fishing");
        service.rename(entry(Library.PRESETS, "Evening"), "夜钓");
        assertEquals(Collections.singletonList("夜钓"), service.list("presets"));
        JsonObject renamed = service.read("夜钓");
        assertEquals("夜钓", renamed.get("name").getAsString());
        assertEquals(original.get("settings"), renamed.get("settings"));
        service.export(entry(Library.PRESETS, "夜钓"), false);
        Files.copy(service.directory("exports").resolve("夜钓.json"),
                service.directory("imports").resolve("Shared.json"));
        assertEquals(renamed, service.inspectImport("Shared"));
    }

    @Test public void renameSupportsCaseChangesAndNeverReplacesAnotherPreset() throws IOException {
        JsonObject source = save("Quiet", "hydration");
        JsonObject existing = save("Night", "fishing");
        service.rename(entry(Library.PRESETS, "Quiet"), "quiet");
        assertEquals(Arrays.asList("Night", "quiet"), service.list("presets"));
        LibraryEntry row = entry(Library.PRESETS, "quiet");
        try {
            service.rename(row, "NIGHT");
            fail("Case-insensitive collision must not overwrite a preset");
        } catch (FileAlreadyExistsException expected) { }
        try {
            service.rename(row, "../escape");
            fail("Unsafe name accepted");
        } catch (IOException expected) { }
        assertEquals(existing, service.read("Night"));
        assertEquals(source.get("settings"), service.read("quiet").get("settings"));
    }

    @Test public void archiveSurvivesReopeningAndRestoreRejectsCaseInsensitiveActiveCollision() throws IOException {
        JsonObject original = save("Quiet", "hydration");
        service.archive(entry(Library.PRESETS, "Quiet"));
        assertTrue(service.entries(Library.PRESETS).isEmpty());
        assertFalse(Files.exists(config.resolve("thirstpreview.cfg")));

        service = new PresetService(config, () -> fail("Restoring a file must not apply settings"));
        LibraryEntry archived = entry(Library.ARCHIVE, "Quiet");
        JsonObject newer = save("QUIET", "fishing");
        try {
            service.archive(entry(Library.PRESETS, "QUIET"));
            fail("Archive collision overwrote the older snapshot");
        } catch (FileAlreadyExistsException expected) { }
        try {
            service.restore(archived);
            fail("Restore collision overwrote the active file");
        } catch (FileAlreadyExistsException expected) { }
        assertEquals(newer, service.read("QUIET"));
        service.rename(entry(Library.PRESETS, "QUIET"), "Fishing");
        service.restore(archived);
        assertEquals(original, service.read("Quiet"));
        assertTrue(service.entries(Library.ARCHIVE).isEmpty());
    }

    @Test public void changedSelectionIsRejectedBeforeMovingOrExportingTheFile() throws IOException {
        save("Quiet", "hydration");
        LibraryEntry stale = entry(Library.PRESETS, "Quiet");
        JsonObject replacement = service.defaults("fishing");
        replacement.addProperty("name", "Quiet");
        service.save(replacement, true);
        try {
            service.archive(stale);
            fail("Archive moved another version of the selected file");
        } catch (PresetService.StaleFileException expected) { }
        try {
            service.export(stale, false);
            fail("Export read another version of the selected file");
        } catch (PresetService.StaleFileException expected) { }
        assertEquals(replacement, service.read("Quiet"));
        assertTrue(service.entries(Library.ARCHIVE).isEmpty());
        assertTrue(service.list("exports").isEmpty());
    }

    private JsonObject save(String name, String scope) throws IOException {
        JsonObject document = service.defaults(scope);
        document.addProperty("name", name);
        service.save(document, false);
        return document;
    }

    private LibraryEntry entry(Library library, String filename) throws IOException {
        return service.entries(library).stream().filter(row -> row.fileName().equals(filename)).findFirst()
                .orElseThrow(() -> new AssertionError("Missing preset " + filename));
    }
}
