package dev.rlcraftceaddons.visualcontrols.binding;

import dev.rlcraftceaddons.visualcontrols.binding.BindingProfilePlan.Change;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraftforge.client.settings.KeyModifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Verifies the existing Forge options writer and restores its previous file on failure. */
final class BindingProfileOptions {
    private static final Logger LOG = LogManager.getLogger();

    private BindingProfileOptions() {}

    static void save(Path file, Runnable writer, List<Change> changes, boolean forward) throws IOException {
        Path target = file.toAbsolutePath().normalize();
        byte[] original = readIfPresent(target);
        if (original != null) target = target.toRealPath();
        if (original == null && Files.isSymbolicLink(target)) {
            throw new IOException("Broken options.txt symlink");
        }

        Path recovery = null;
        boolean keepRecovery = false;
        try {
            if (original != null) {
                // Stage the original before a failed save can exhaust available disk space.
                recovery = Files.createTempFile(target.getParent(), "ceqol-options-", ".bak");
                Files.write(recovery, original);
            }
            try {
                writer.run();
                verify(target, changes, forward);
            } catch (IOException | RuntimeException failure) {
                try {
                    restore(target, recovery, original);
                } catch (IOException | RuntimeException rollback) {
                    keepRecovery = true;
                    String detail = recovery == null ? "" : ", recovery copy: " + recovery;
                    failure.addSuppressed(new IOException("Could not restore options.txt" + detail, rollback));
                }
                throw failure;
            }
        } finally {
            if (recovery != null && !keepRecovery) {
                try {
                    Files.deleteIfExists(recovery);
                } catch (IOException | SecurityException cleanup) {
                    LOG.warn("Could not remove the temporary CE QoL options copy {}", recovery, cleanup);
                }
            }
        }
    }

    private static void verify(Path target, List<Change> changes, boolean forward) throws IOException {
        Map<String, String> expected = new HashMap<>();
        for (Change change : changes) {
            int code = forward ? change.nextCode : change.previousCode;
            KeyModifier modifier = forward ? change.nextModifier : change.previousModifier;
            // options.txt still uses the live description, including legacy translated keys.
            String option = "key_" + change.binding.getKeyDescription();
            expected.put(option, code + (modifier == KeyModifier.NONE ? "" : ":" + modifier));
        }

        byte[] saved = Files.readAllBytes(target);
        if (saved.length == 0 || saved[saved.length - 1] != '\n') throw new IOException("Incomplete options.txt");
        String content = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(saved)).toString();
        boolean hasTrailer = false;
        Set<String> seen = new HashSet<>();
        try (BufferedReader lines = new BufferedReader(new StringReader(content))) {
            String line;
            while ((line = lines.readLine()) != null) {
                // Forge writes the player model flags after all the key and sound options.
                if ("modelPart_hat:true".equals(line) || "modelPart_hat:false".equals(line)) hasTrailer = true;
                int separator = line.indexOf(':');
                if (separator < 0) continue;
                String key = line.substring(0, separator);
                String value = expected.get(key);
                if (value == null) continue;
                if (!value.equals(line.substring(separator + 1))) {
                    throw new IOException("Saved key option did not match: " + key);
                }
                seen.add(key);
            }
        }
        if (!hasTrailer || seen.size() != expected.size()) {
            throw new IOException("Could not verify the saved key bindings in options.txt");
        }
    }

    private static byte[] readIfPresent(Path file) throws IOException {
        try {
            return Files.readAllBytes(file);
        } catch (NoSuchFileException absent) {
            return null;
        }
    }

    private static void restore(Path target, Path recovery, byte[] original) throws IOException {
        if (original == null) {
            Files.deleteIfExists(target);
            return;
        }
        try {
            if (Arrays.equals(original, readIfPresent(target))) return;
        } catch (IOException unreadable) {
            // The recovery copy is complete even if the current file cannot be read.
        }
        try {
            Files.move(recovery, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException unsupported) {
            Files.move(recovery, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
