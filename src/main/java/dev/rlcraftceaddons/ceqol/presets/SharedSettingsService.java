package dev.rlcraftceaddons.ceqol.presets;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.rlcraftceaddons.ceqol.sharedconfig.JsonSettingsCodec;
import dev.rlcraftceaddons.ceqol.sharedconfig.SettingsCodec;
import dev.rlcraftceaddons.ceqol.sharedconfig.SharedSettingsCatalog;
import dev.rlcraftceaddons.ceqol.sharedconfig.SharedSettingsCatalog.Target;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Portable values are shared. Pending work and originals stay with the destination instance. */
public final class SharedSettingsService {
    private static final String PROFILE = "ceqol-helper-settings";
    private static final String APPLY = "ceqol-helper-apply";
    private static final String UNDO = "ceqol-helper-undo";
    private static final String ORIGINALS = "ceqol-helper-originals";
    private static final String PENDING = "helper-settings-pending.json";
    private static final String JOURNAL = "helper-settings-in-progress.json";
    private static final String RECOVERED = "helper-settings-recovered.json";
    private static final String STATUS = "helper-settings-status.txt";
    private static final int LIMIT = 1024 * 1024;
    private static final Pattern ARCHIVE_NAME = Pattern.compile("helper-settings-originals-([0-9]{1,17})\\.json");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss", Locale.ROOT);
    private final Path config;
    private final Path library;
    private final Predicate<String> installed;

    public SharedSettingsService(Path config, Path library, Predicate<String> installed) {
        this.config = config.toAbsolutePath().normalize();
        this.library = library.toAbsolutePath().normalize();
        this.installed = installed;
    }

    public static Path sharedDirectory(Path config) {
        String override = System.getProperty("ceqol.helperSettingsDirectory");
        if (override != null && !override.trim().isEmpty()) return Paths.get(override);
        Path game = config.toAbsolutePath().normalize().getParent();
        Path versions = game == null ? null : game.getParent();
        if (versions != null && versions.getFileName() != null && versions.getParent() != null
                && "versions".equalsIgnoreCase(versions.getFileName().toString())) {
            return versions.getParent().resolve("ceqol-shared").resolve("helper-settings");
        }
        return Paths.get(System.getProperty("user.home"), ".ceqol", "shared-helper-settings");
    }

    public Path directory() throws IOException {
        Files.createDirectories(library);
        return realDirectory(library);
    }

    public List<Path> profiles() throws IOException {
        if (!Files.exists(library, LinkOption.NOFOLLOW_LINKS)) return Collections.emptyList();
        List<Path> paths = new ArrayList<>();
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(realDirectory(library))) {
            for (Path path : entries) {
                if (path.getFileName().toString().endsWith(".json") && Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                    paths.add(path);
                }
            }
        }
        paths.sort(Comparator.comparing((Path path) -> path.getFileName().toString()).reversed());
        return paths;
    }

    public Path exportCurrent() throws IOException {
        JsonObject files = new JsonObject();
        for (Target target : SharedSettingsCatalog.TARGETS) {
            if (!installed.test(target.mod)) continue;
            byte[] existing = readConfig(target.relative(this::readConfig));
            if (existing == null) continue;
            JsonObject values = target.codec.capture(existing);
            if (values.size() != 0) files.add(target.id, values);
        }
        if (files.size() == 0) throw new IOException("No supported personal settings found");
        JsonObject document = document(PROFILE, files);
        Path game = config.getParent();
        String source = game == null || game.getFileName() == null ? "Minecraft" : game.getFileName().toString();
        document.addProperty("source", source);
        byte[] bytes = encode(document);
        String name = DATE.format(LocalDateTime.now());
        Path root = directory();
        for (int suffix = 0; suffix < 100; suffix++) {
            Path target = root.resolve(name + (suffix == 0 ? "" : " " + suffix) + ".json");
            try {
                PresetFiles.write(target, bytes, false);
                return target;
            } catch (FileAlreadyExistsException collision) {
                // Each source keeps a distinct copy when two clients export in the same second.
            }
        }
        throw new IOException("No available shared profile filename");
    }

    public Preview preview(Path selected) throws IOException {
        if (!realDirectory(library).equals(selected.toAbsolutePath().normalize().getParent())) {
            throw new IOException("Profile is outside the shared library");
        }
        JsonObject document = readDocument(selected, PROFILE);
        JsonObject entries = document.getAsJsonObject("files");
        String source = text(document, "source");
        List<Change> changes = new ArrayList<>();
        JsonObject planned = new JsonObject();
        for (Target target : SharedSettingsCatalog.TARGETS) {
            if (!entries.has(target.id)) continue;
            JsonObject saved = object(entries, target.id);
            if (!installed.test(target.mod)) {
                changes.add(Change.missing(target, ""));
                continue;
            }
            String relative = target.relative(this::readConfig);
            byte[] original = readConfig(relative);
            if (original == null) {
                changes.add(Change.missing(target, relative));
                continue;
            }
            SettingsCodec.Merge patch = target.codec.merge(original, saved);
            changes.add(new Change(target.mod, relative, patch.changes, patch.skipped, false));
            if (patch.changes.isEmpty()) continue;
            JsonObject entry = new JsonObject();
            entry.addProperty("path", relative);
            entry.add("before", target.codec.capture(original));
            entry.add("saved", saved);
            planned.add(target.id, entry);
        }
        return new Preview(this, source, planned, changes, null);
    }

    public boolean hasUndo() throws IOException {
        return !recoveryInProgress() && lastApplication() != null;
    }

    public Preview previewUndo() throws IOException {
        if (recoveryInProgress()) return null;
        Archive archive = lastApplication();
        if (archive == null) return null;
        List<Change> changes = new ArrayList<>();
        JsonObject planned = new JsonObject();
        for (Target target : SharedSettingsCatalog.TARGETS) {
            if (!archive.files.has(target.id)) continue;
            JsonObject original = object(archive.files, target.id);
            String relative = recoveryPath(target, original);
            byte[] current = installed.test(target.mod) ? readConfig(relative) : null;
            if (current == null) {
                changes.add(Change.missing(target, relative));
                continue;
            }
            JsonObject reviewed = target.codec.undoReview(current);
            SettingsCodec.Merge patch = undoPatch(target, current, original, reviewed);
            changes.add(new Change(target.mod, relative, patch.changes, patch.skipped, false));
            if (patch.changes.isEmpty()) continue;
            JsonObject entry = new JsonObject();
            entry.addProperty("path", relative);
            entry.add("reviewed", reviewed);
            planned.add(target.id, entry);
        }
        return new Preview(this, "", planned, changes, archive);
    }

    public void schedule(Preview review) throws IOException {
        if (review.owner != this || !review.hasChanges()) throw new IOException("No reviewed settings to apply");
        withInstanceLock(() -> {
            if (recoveryInProgress()) {
                throw new IOException("Original settings are still being recovered");
            }
            JsonObject queue = document(review.undo == null ? APPLY : UNDO, review.files);
            if (review.undo != null) {
                requireApplication(review.undo.name, review.undo.digest);
                queue.addProperty("application", review.undo.name);
                queue.addProperty("archiveDigest", review.undo.digest);
            }
            PresetFiles.write(control(PENDING, true), encode(queue), false);
            return null;
        });
    }

    public boolean cancel() throws IOException {
        return withInstanceLock(() -> {
            if (recoveryInProgress()) {
                throw new IOException("Original settings are still being recovered");
            }
            return Files.deleteIfExists(control(PENDING, false));
        });
    }

    /** Status is read without creating local files. */
    public String status() throws IOException {
        if (recoveryInProgress()) return "failed";
        if (Files.exists(control(PENDING, false), LinkOption.NOFOLLOW_LINKS)) return "pending";
        Path path = control(STATUS, false);
        if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) return "";
        String value = new String(PresetFiles.snapshot(path, 64).bytes, java.nio.charset.StandardCharsets.US_ASCII);
        return Arrays.asList("applied", "undone", "changed", "failed", "recovered").contains(value) ? value : "";
    }

    /** Runs before mods read client configurations. Without a pending operation it only checks local paths. */
    public static void applyOnStartup(Path config) throws IOException {
        SharedSettingsService service = new SharedSettingsService(config, config, ignored -> true);
        if (Files.exists(service.control(PENDING, false), LinkOption.NOFOLLOW_LINKS)
                || service.recoveryInProgress()) {
            service.withInstanceLock(() -> {
                service.applyPending();
                return null;
            });
        }
    }

    private void applyPending() throws IOException {
        Path queue = control(PENDING, false);
        Path journal = control(JOURNAL, false);
        Path recovered = control(RECOVERED, false);
        if (Files.exists(recovered, LinkOption.NOFOLLOW_LINKS)) {
            finishRecovery(queue, recovered);
            return;
        }
        if (Files.exists(journal, LinkOption.NOFOLLOW_LINKS)) {
            if (Files.exists(queue, LinkOption.NOFOLLOW_LINKS)) {
                recoverTransaction(queue, journal);
            } else {
                boolean undo = readDocument(journal, ORIGINALS).has("undoOf");
                commitJournal(journal, undo);
            }
            return;
        }
        if (!Files.exists(queue, LinkOption.NOFOLLOW_LINKS)) return;
        try {
            JsonObject operation = readDocument(queue, null);
            JsonObject files = object(operation, "files");
            String format = text(operation, "format");
            Archive undo = null;
            List<Write> writes;
            if (UNDO.equals(format)) {
                undo = requireApplication(text(operation, "application"), text(operation, "archiveDigest"));
                writes = prepareUndo(undo, files);
            } else if (APPLY.equals(format)) {
                writes = prepare(files);
            } else {
                throw new IOException("Unsupported pending helper settings operation");
            }
            if (!writes.isEmpty()) {
                applyTransaction(queue, journal, writes, undo);
            } else {
                Files.delete(queue);
                setStatus(undo == null ? "applied" : "changed");
            }
        } catch (ChangedException failure) {
            Files.deleteIfExists(queue);
            setStatus("changed");
        } catch (IOException | RuntimeException failure) {
            if (!recoveryInProgress()) Files.deleteIfExists(queue);
            setStatus("failed");
            if (failure instanceof IOException) throw (IOException) failure;
            throw new IOException("Could not apply shared personal settings", failure);
        }
    }

    private List<Write> prepare(JsonObject files) throws IOException {
        List<Write> writes = new ArrayList<>();
        for (Target target : SharedSettingsCatalog.TARGETS) {
            if (!files.has(target.id)) continue;
            JsonObject entry = object(files, target.id);
            String relative = checkedRelative(target, entry);
            byte[] original = readConfig(relative);
            if (original == null || !target.codec.capture(original).equals(object(entry, "before"))) {
                throw new ChangedException();
            }
            SettingsCodec.Merge patch = target.codec.merge(original, object(entry, "saved"));
            if (!patch.changes.isEmpty()) writes.add(new Write(target, relative, original, patch.bytes));
        }
        return writes;
    }

    private List<Write> prepareUndo(Archive archive, JsonObject files) throws IOException {
        List<Write> writes = new ArrayList<>();
        for (Target target : SharedSettingsCatalog.TARGETS) {
            if (!files.has(target.id)) continue;
            JsonObject original = object(archive.files, target.id);
            String relative = recoveryPath(target, original);
            JsonObject entry = object(files, target.id);
            if (!relative.equals(text(entry, "path"))) throw new ChangedException();
            byte[] current = readConfig(relative);
            if (current == null) continue;
            SettingsCodec.Merge patch = undoPatch(target, current, original, object(entry, "reviewed"));
            if (!patch.changes.isEmpty()) writes.add(new Write(target, relative, current, patch.bytes));
        }
        return writes;
    }

    private SettingsCodec.Merge undoPatch(Target target, byte[] current, JsonObject entry, JsonObject reviewed)
            throws IOException {
        JsonObject applied;
        if (entry.has("after")) {
            applied = object(entry, "after");
        } else {
            // Legacy receipts had only the applied bytes' digest. A changed file cannot be compared by key.
            if (!digest(current).equals(text(entry, "applied"))) {
                return new SettingsCodec.Merge(current, Collections.emptyList(), 1);
            }
            applied = target.codec.capture(current);
        }
        return target.codec.undo(current, target.codec.capture(decodeOriginal(entry)), applied, reviewed);
    }

    private void applyTransaction(Path queue, Path journal, List<Write> writes, Archive undo) throws IOException {
        JsonObject originals = new JsonObject();
        for (Write write : writes) {
            JsonObject entry = new JsonObject();
            entry.addProperty("path", write.relative);
            entry.addProperty("original", Base64.getEncoder().encodeToString(write.original));
            entry.addProperty("applied", digest(write.updated));
            if (undo == null) entry.add("after", write.target.codec.capture(write.updated));
            originals.add(write.target.id, entry);
        }
        JsonObject receipt = document(ORIGINALS, originals);
        if (undo != null) receipt.addProperty("undoOf", undo.name);
        PresetFiles.write(journal, encode(receipt), false);
        try {
            for (Write write : writes) {
                if (!Arrays.equals(write.original, readConfig(write.relative))) throw new ChangedException();
                PresetFiles.write(configPath(write.relative), write.updated, true);
            }
            Files.delete(queue);
        } catch (IOException | RuntimeException problem) {
            IOException failure = problem instanceof IOException ? (IOException) problem
                    : new IOException("Could not write helper mod settings", problem);
            try {
                recoverTransaction(queue, journal);
            } catch (IOException rollback) {
                failure.addSuppressed(rollback);
                throw new IOException("Could not roll back shared settings", failure);
            }
            throw failure;
        }
        commitJournal(journal, undo != null);
    }

    private boolean recoveryInProgress() throws IOException {
        return Files.exists(control(JOURNAL, false), LinkOption.NOFOLLOW_LINKS)
                || Files.exists(control(RECOVERED, false), LinkOption.NOFOLLOW_LINKS);
    }

    private void recoverTransaction(Path queue, Path journal) throws IOException {
        restoreJournal(journal);
        // Once moved, startup must finish rollback cleanup even if the queue has already been deleted.
        Path recovered = control(RECOVERED, false);
        try {
            Files.move(journal, recovered, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException unsupported) {
            Files.move(journal, recovered);
        }
        finishRecovery(queue, recovered);
    }

    private void finishRecovery(Path queue, Path recovered) throws IOException {
        readDocument(recovered, ORIGINALS);
        Files.deleteIfExists(queue);
        setStatus("recovered");
        Files.delete(recovered);
    }

    private void restoreJournal(Path journal) throws IOException {
        JsonObject files = object(readDocument(journal, ORIGINALS), "files");
        IOException failure = null;
        for (Target target : SharedSettingsCatalog.TARGETS) {
            if (!files.has(target.id)) continue;
            try {
                restoreOriginal(target, object(files, target.id));
            } catch (IOException problem) {
                if (failure == null) failure = problem;
                else failure.addSuppressed(problem);
            }
        }
        if (failure != null) throw failure;
    }

    private void restoreOriginal(Target target, JsonObject entry) throws IOException {
        String relative = recoveryPath(target, entry);
        byte[] original = decodeOriginal(entry);
        byte[] current = readConfig(relative);
        if (Arrays.equals(original, current)) return;
        if (current == null || !digest(current).equals(text(entry, "applied"))) {
            throw new IOException("Configuration changed independently: " + relative);
        }
        PresetFiles.write(configPath(relative), original, true);
    }

    private static String recoveryPath(Target target, JsonObject entry) throws IOException {
        String relative = text(entry, "path");
        if (!target.isKnownRelative(relative)) throw new IOException("Unknown settings recovery path");
        return relative;
    }

    private static byte[] decodeOriginal(JsonObject entry) throws IOException {
        try {
            return Base64.getDecoder().decode(text(entry, "original"));
        } catch (IllegalArgumentException malformed) {
            throw new IOException("Invalid settings rollback data", malformed);
        }
    }

    private Archive requireApplication(String name, String digest) throws IOException {
        Archive archived = lastApplication();
        if (archived == null || !name.equals(archived.name) || !digest.equals(archived.digest)) {
            throw new ChangedException();
        }
        return archived;
    }

    private Archive lastApplication() throws IOException {
        Path file = newestArchive();
        if (file == null) return null;
        byte[] bytes = PresetFiles.snapshot(file, LIMIT).bytes;
        JsonObject receipt = decodeDocument(bytes, ORIGINALS);
        if (receipt.has("undoOf")) return null;
        return new Archive(file.getFileName().toString(), digest(bytes), object(receipt, "files"));
    }

    private Path newestArchive() throws IOException {
        Path folder = control(JOURNAL, false).getParent();
        if (!Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) return null;
        Path newest = null;
        long newestTime = -1;
        try (DirectoryStream<Path> paths = Files.newDirectoryStream(folder, "helper-settings-originals-*.json")) {
            for (Path path : paths) {
                Matcher name = ARCHIVE_NAME.matcher(path.getFileName().toString());
                if (!name.matches() || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) continue;
                long timestamp = Long.parseLong(name.group(1));
                if (timestamp <= newestTime) continue;
                newest = path;
                newestTime = timestamp;
            }
        }
        return newest;
    }

    private void commitJournal(Path journal, boolean undo) throws IOException {
        Path newest = newestArchive();
        long timestamp = System.currentTimeMillis();
        if (newest != null) {
            Matcher previous = ARCHIVE_NAME.matcher(newest.getFileName().toString());
            if (previous.matches()) timestamp = Math.max(timestamp, Long.parseLong(previous.group(1)) + 1);
        }
        Path archive = control("helper-settings-originals-" + timestamp + ".json", true);
        setStatus(undo ? "undone" : "applied");
        Files.move(journal, archive);
    }

    private String checkedRelative(Target target, JsonObject entry) throws IOException {
        String relative = target.relative(this::readConfig);
        if (!relative.equals(text(entry, "path"))) throw new ChangedException();
        return relative;
    }

    private void setStatus(String status) throws IOException {
        PresetFiles.write(control(STATUS, true), status.getBytes(java.nio.charset.StandardCharsets.US_ASCII), true);
    }

    private Path control(String file, boolean create) throws IOException {
        if (create) Files.createDirectories(config);
        return configPath("ceqol/" + file);
    }

    private <T> T withInstanceLock(LockedOperation<T> operation) throws IOException {
        Path path = control("helper-settings.lock", true);
        Files.createDirectories(path.getParent());
        try (FileChannel channel = FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                LinkOption.NOFOLLOW_LINKS); FileLock lock = channel.tryLock()) {
            if (lock == null) throw new IOException("Another process is applying helper mod settings");
            return operation.run();
        } catch (OverlappingFileLockException busy) {
            throw new IOException("Helper mod settings are being written", busy);
        }
    }

    @FunctionalInterface
    private interface LockedOperation<T> {
        T run() throws IOException;
    }

    private Path configPath(String relative) throws IOException {
        Path path = config.resolve(relative).normalize();
        if (!path.startsWith(config) || path.equals(config)) throw new IOException("Invalid configuration path");
        for (Path cursor = path.getParent(); cursor != null && cursor.startsWith(config); cursor = cursor.getParent()) {
            if (Files.exists(cursor, LinkOption.NOFOLLOW_LINKS)) realDirectory(cursor);
        }
        return path;
    }

    private byte[] readConfig(String relative) throws IOException {
        Path path = configPath(relative);
        return Files.exists(path, LinkOption.NOFOLLOW_LINKS) ? PresetFiles.snapshot(path, LIMIT).bytes : null;
    }

    private static Path realDirectory(Path path) throws IOException {
        if (!Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) || !path.toRealPath().equals(path)) {
            throw new IOException("Invalid configuration directory");
        }
        return path;
    }

    private static byte[] encode(JsonObject document) throws IOException {
        byte[] bytes = PresetJson.encode(document);
        if (bytes.length > LIMIT) throw new IOException("Settings file exceeds the storage limit");
        return bytes;
    }

    private static JsonObject document(String format, JsonObject files) {
        JsonObject result = new JsonObject();
        result.addProperty("format", format);
        result.addProperty("version", 1);
        result.add("files", files);
        return result;
    }

    private static JsonObject readDocument(Path file, String format) throws IOException {
        return decodeDocument(PresetFiles.snapshot(file, LIMIT).bytes, format);
    }

    private static JsonObject decodeDocument(byte[] bytes, String format) throws IOException {
        JsonObject object = JsonSettingsCodec.readObject(bytes);
        String actual = text(object, "format");
        if ((format != null && !format.equals(actual)) || !new JsonPrimitive(1).equals(object.get("version"))) {
            throw new IOException("Unsupported shared settings format");
        }
        object(object, "files");
        return object;
    }

    private static String text(JsonObject object, String key) throws IOException {
        JsonElement value = object.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IOException("Invalid settings field: " + key);
        }
        return value.getAsString();
    }

    private static JsonObject object(JsonObject object, String key) throws IOException {
        JsonElement value = object.get(key);
        if (value == null || !value.isJsonObject()) throw new IOException("Invalid settings object: " + key);
        return value.getAsJsonObject();
    }

    private static String digest(byte[] bytes) {
        try {
            return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static final class ChangedException extends IOException { }

    private static final class Archive {
        final String name, digest;
        final JsonObject files;

        private Archive(String name, String digest, JsonObject files) {
            this.name = name;
            this.digest = digest;
            this.files = files;
        }
    }

    private static final class Write {
        final Target target;
        final String relative;
        final byte[] original, updated;

        Write(Target target, String relative, byte[] original, byte[] updated) {
            this.target = target;
            this.relative = relative;
            this.original = original;
            this.updated = updated;
        }
    }

    public static final class Preview {
        private final SharedSettingsService owner;
        private final JsonObject files;
        private final Archive undo;
        public final String source;
        public final List<Change> changes;

        private Preview(SharedSettingsService owner, String source, JsonObject files, List<Change> changes, Archive undo) {
            this.owner = owner;
            this.source = source;
            this.files = files;
            this.undo = undo;
            this.changes = Collections.unmodifiableList(changes);
        }

        public boolean hasChanges() { return files.size() > 0; }
    }

    public static final class Change {
        public final String mod, path;
        public final List<String> keys;
        public final int skipped;
        public final boolean missing;

        private Change(String mod, String path, List<String> keys, int skipped, boolean missing) {
            this.mod = mod;
            this.path = path;
            this.keys = keys;
            this.skipped = skipped;
            this.missing = missing;
        }

        private static Change missing(Target target, String path) {
            return new Change(target.mod, path, Collections.emptyList(), 0, true);
        }
    }
}
