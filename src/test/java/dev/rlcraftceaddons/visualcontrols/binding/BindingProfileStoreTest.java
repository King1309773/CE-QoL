package dev.rlcraftceaddons.visualcontrols.binding;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraftforge.client.settings.KeyModifier;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public final class BindingProfileStoreTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void savesExportsAndImportsExactAssignmentsWithoutResolvingTheLocalRegistry() throws IOException {
        Path config = temp.getRoot().toPath();
        BindingProfileStore store = new BindingProfileStore(config);
        Map<String, BindingProfile.Value> assignments = new LinkedHashMap<>();
        assignments.put("key.forward", new BindingProfile.Value(17, KeyModifier.NONE));
        assignments.put("key.otherpack.example", new BindingProfile.Value(-99, KeyModifier.CONTROL));
        assignments.put("key.temp.unbound", new BindingProfile.Value(0, KeyModifier.NONE));
        assignments.put("key.char", new BindingProfile.Value('你' + 256, KeyModifier.ALT));
        BindingProfile profile = new BindingProfile("跨包测试", assignments);
        assignments.clear();
        store.save(profile, false);
        assertEquals(Collections.singletonList("跨包测试"), store.names());
        assertEquals(profile.bindings(), new BindingProfileStore(config).load("跨包测试").bindings());
        Path exported = store.export(profile, false);
        assertEquals("跨包测试.json", exported.getFileName().toString());
        Files.copy(exported, store.importsDirectory().resolve("Downloaded.JSON"));
        assertEquals(Collections.singletonList("Downloaded"), store.importNames());
        BindingProfile imported = store.loadImport("Downloaded");
        assertEquals("跨包测试", imported.name());
        assertEquals(profile.bindings(), imported.bindings());
        assertTrue(imported.bindings().containsKey("key.otherpack.example"));
    }

    @Test public void checksCaseInsensitiveCollisionsWithoutOverwritingUntilExplicitlyRequested() throws IOException {
        BindingProfileStore store = new BindingProfileStore(temp.getRoot().toPath());
        BindingProfile initial = profile("Travel", 17);
        BindingProfile changed = profile("TRAVEL", 18);
        store.save(initial, false);
        store.export(initial, false);
        assertThrows(FileAlreadyExistsException.class, () -> store.save(changed, false));
        assertThrows(FileAlreadyExistsException.class, () -> store.export(changed, false));
        assertEquals(initial.bindings(), store.load("Travel").bindings());
        store.save(changed, true);
        assertEquals(Collections.singletonList("Travel"), store.names());
        assertEquals(changed.bindings(), store.load("Travel").bindings());
    }

    @Test public void rejectsInvalidFilesAndUnsafeNames() throws IOException {
        BindingProfileStore store = new BindingProfileStore(temp.getRoot().toPath());
        Path file = store.importsDirectory().resolve("check.json");
        String valid = "{\"format\":\"ceqol-key-profile\",\"version\":1,\"name\":\"Test\","
                + "\"bindings\":{\"key.forward\":{\"code\":17,\"modifier\":\"NONE\"}}}";
        for (String invalid : new String[]{
                valid.replace("1,\"name", "2,\"name"),
                valid.replace("17", "17.4"),
                valid.replace("17", "-101"),
                valid.replace("17", "65792"),
                valid.replace("NONE", "BAD"),
                valid.replace("\"modifier\"", "\"other\""),
                valid.replace("\"code\":17", "\"code\":17,\"code\":18"),
                valid.replace("{\"key.forward\"", "{\"key.forward\":{\"code\":18,\"modifier\":\"NONE\"},\"key.forward\""),
                valid.replace("\"name\":\"Test\"", "\"name\":\"Test\",\"name\":\"Duplicate\""),
                valid.replace(",\"version\"", ",\"untested\":\"x\",\"version\""),
                valid + " {}"
        }) {
            Files.write(file, invalid.getBytes(StandardCharsets.UTF_8));
            assertThrows(IOException.class, () -> store.loadImport("check"));
        }
        byte[] oversized = new byte[BindingProfileStore.MAX_BYTES + 1];
        Files.write(file, oversized);
        assertThrows(IOException.class, () -> store.loadImport("check"));
        assertThrows(IOException.class, () -> store.loadImport("../escape"));
        assertThrows(IllegalArgumentException.class, () -> profile("CON", 17));
        assertThrows(IllegalArgumentException.class, () -> profile("COM¹", 17));
        assertThrows(IllegalArgumentException.class, () -> profile("folder/file", 17));
        assertTrue(store.names().isEmpty());
    }

    private static BindingProfile profile(String name, int code) {
        return new BindingProfile(name, Collections.singletonMap("key.forward",
                new BindingProfile.Value(code, KeyModifier.NONE)));
    }

    private static void assertThrows(Class<? extends Exception> type, Operation operation) {
        try {
            operation.run();
            fail("Expected " + type.getSimpleName());
        } catch (Exception exception) {
            assertTrue("Unexpected failure: " + exception, type.isInstance(exception));
        }
    }

    @FunctionalInterface
    private interface Operation {
        void run() throws IOException;
    }
}
