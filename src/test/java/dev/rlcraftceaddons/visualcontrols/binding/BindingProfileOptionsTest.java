package dev.rlcraftceaddons.visualcontrols.binding;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class BindingProfileOptionsTest {
    @Rule public final TemporaryFolder temporary = new TemporaryFolder();

    @Test public void silentNoWriteRestoresLiveBindingAndKeepsOldFile() throws IOException {
        Path options = temporary.newFile("options.txt").toPath();
        String original = optionsText(19, KeyModifier.NONE);
        write(options, original);
        KeyBinding binding = key(19);
        AtomicInteger saves = new AtomicInteger();
        BindingEditor editor = new BindingEditor(() -> new KeyBinding[]{binding}, saves::incrementAndGet, options);
        BindingProfilePlan plan = editor.previewProfile(profile(20, KeyModifier.ALT));

        mustFail(() -> editor.applyProfile(plan));

        assertEquals(1, saves.get());
        assertEquals(19, binding.getKeyCode());
        assertEquals(KeyModifier.NONE, binding.getKeyModifier());
        assertArrayEquals(original.getBytes(StandardCharsets.UTF_8), Files.readAllBytes(options));
        assertFalse(editor.canUndo());
    }

    @Test public void truncatedWriteAfterChangedRowRestoresExactOriginalBytes() throws IOException {
        Path options = temporary.newFile("options.txt").toPath();
        String original = optionsText(19, KeyModifier.NONE).replace("\n", "\r\n");
        write(options, original);
        KeyBinding binding = key(19);
        BindingEditor editor = new BindingEditor(() -> new KeyBinding[]{binding},
                () -> write(options, "key_profile.options:20:ALT\n"), options);

        mustFail(() -> editor.applyProfile(editor.previewProfile(profile(20, KeyModifier.ALT))));

        assertArrayEquals(original.getBytes(StandardCharsets.UTF_8), Files.readAllBytes(options));
        assertEquals(19, binding.getKeyCode());
    }

    @Test public void failedProfileUndoKeepsCommittedValuesAndIsRetryable() throws IOException {
        Path options = temporary.newFile("options.txt").toPath();
        KeyBinding binding = key(19);
        AtomicInteger saves = new AtomicInteger();
        write(options, optionsText(19, KeyModifier.NONE));
        BindingEditor editor = new BindingEditor(() -> new KeyBinding[]{binding}, () -> {
            if (saves.incrementAndGet() != 2) write(options, optionsText(binding.getKeyCode(), binding.getKeyModifier()));
        }, options);
        assertTrue(editor.applyProfile(editor.previewProfile(profile(20, KeyModifier.SHIFT))));

        mustFail(editor::undo);

        assertEquals(20, binding.getKeyCode());
        assertEquals(KeyModifier.SHIFT, binding.getKeyModifier());
        assertTrue(editor.canUndo());
        assertTrue(editor.undo());
        assertEquals(19, binding.getKeyCode());
        assertEquals(3, saves.get());
    }

    private static BindingProfile profile(int code, KeyModifier modifier) {
        return new BindingProfile("Example", Collections.singletonMap("profile.options", new BindingProfile.Value(code, modifier)));
    }

    private static KeyBinding key(int code) {
        return new KeyBinding("profile.options", KeyConflictContext.IN_GAME, KeyModifier.NONE, code, "test");
    }

    private static String optionsText(int code, KeyModifier modifier) {
        return "key_profile.options:" + code + (modifier == KeyModifier.NONE ? "" : ":" + modifier) + "\nmodelPart_hat:true\n";
    }

    private static void write(Path file, String text) {
        try {
            Files.write(file, text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static void mustFail(Runnable attempt) {
        try {
            attempt.run();
            fail("expected options save failure");
        } catch (UncheckedIOException expected) {
            // Expected for Forge writers that fail without throwing.
        }
    }
}
