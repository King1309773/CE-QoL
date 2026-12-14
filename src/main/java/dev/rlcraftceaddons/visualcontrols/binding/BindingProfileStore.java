package dev.rlcraftceaddons.visualcontrols.binding;

import com.google.gson.JsonObject;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import dev.rlcraftceaddons.ceqol.presets.PresetJson;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import net.minecraftforge.client.settings.KeyModifier;

/** Library and transfer files for keyboard profiles. Reads never apply a profile. */
public final class BindingProfileStore {
    static final int MAX_BYTES = 1_048_576;
    private static final String FORMAT = "ceqol-key-profile";
    private static final int VERSION = 1;
    private static final String EXTENSION = ".json";

    private final Path config;

    public BindingProfileStore(Path configDir) {
        config = configDir.toAbsolutePath().normalize();
    }

    public Path profilesDirectory() throws IOException { return directory("profiles"); }

    public Path importsDirectory() throws IOException { return directory("imports"); }

    public Path exportsDirectory() throws IOException { return directory("exports"); }

    public List<String> names() throws IOException { return names(profilesDirectory()); }

    public List<String> importNames() throws IOException { return names(importsDirectory()); }

    public BindingProfile load(String name) throws IOException {
        return read(file(profilesDirectory(), name));
    }

    public BindingProfile loadImport(String name) throws IOException {
        return read(file(importsDirectory(), name));
    }

    public void save(BindingProfile profile, boolean replace) throws IOException {
        write(profilesDirectory(), profile, replace);
    }

    public Path export(BindingProfile profile, boolean replace) throws IOException {
        return write(exportsDirectory(), profile, replace);
    }

    public Map<String, BindingProfile> library() throws IOException {
        synchronized (BindingProfileStore.class) {
            return readLibrary(profilesDirectory());
        }
    }

    /** Replaces only the reviewed files. Normal control bindings are never edited. */
    public boolean replaceLibrary(Map<String, BindingProfile> expected, Map<String, BindingProfile> next)
            throws IOException {
        synchronized (BindingProfileStore.class) {
            Path directory = profilesDirectory();
            if (!readLibrary(directory).equals(expected)) return false;
            Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (Map.Entry<String, BindingProfile> item : next.entrySet()) {
                if (!item.getKey().equals(item.getValue().name()) || !names.add(item.getKey())) {
                    throw new IOException("Invalid key profile library");
                }
            }
            names.addAll(expected.keySet());
            Map<Path, byte[]> before = new LinkedHashMap<>();
            Map<Path, byte[]> applied = new LinkedHashMap<>();
            try {
                for (String name : names) {
                    BindingProfile old = expected.get(name);
                    BindingProfile updated = next.get(name);
                    if (Objects.equals(old, updated)) continue;
                    Path path = file(directory, name);
                    byte[] raw = Files.exists(path, LinkOption.NOFOLLOW_LINKS) ? readBytes(path) : null;
                    if (raw == null ? old != null : old == null || !decode(raw).bindings().equals(old.bindings())) {
                        throw new IOException("Key profile changed during restore");
                    }
                    byte[] replacement = updated == null ? null : PresetJson.encode(document(updated));
                    before.put(path, raw);
                    replaceBytes(path, replacement, raw != null);
                    applied.put(path, replacement);
                }
                if (!readLibrary(directory).equals(next)) throw new IOException("Key profile library changed during restore");
            } catch (IOException | RuntimeException failure) {
                for (Map.Entry<Path, byte[]> entry : applied.entrySet()) {
                    Path path = entry.getKey();
                    try {
                        boolean exists = Files.exists(path, LinkOption.NOFOLLOW_LINKS);
                        if (!Arrays.equals(entry.getValue(), exists ? readBytes(path) : null)) {
                            throw new IOException("Key profile changed during recovery");
                        }
                        replaceBytes(path, before.get(path), exists);
                    } catch (IOException | RuntimeException rollback) {
                        failure.addSuppressed(rollback);
                    }
                }
                throw failure;
            }
            return true;
        }
    }

    private static Map<String, BindingProfile> readLibrary(Path directory) throws IOException {
        Map<String, BindingProfile> result = new LinkedHashMap<>();
        Set<String> seen = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Map.Entry<String, Path> entry : profileFiles(directory).entrySet()) {
            String name = entry.getKey();
            if (!seen.add(name)) throw new IOException("Duplicate key profile name");
            result.put(name, new BindingProfile(name, read(entry.getValue()).bindings()));
        }
        return Collections.unmodifiableMap(result);
    }

    private Path directory(String name) throws IOException {
        Files.createDirectories(config);
        return childDirectory(childDirectory(childDirectory(config.toRealPath(), "ceqol"), "key-profiles"), name);
    }

    private static Path childDirectory(Path parent, String name) throws IOException {
        Path child = parent.resolve(name);
        try {
            Files.createDirectory(child);
        } catch (FileAlreadyExistsException existing) {
            // Confirm the existing entry is a real directory, not a link or file.
        }
        if (!Files.isDirectory(child, LinkOption.NOFOLLOW_LINKS) || !child.equals(child.toRealPath())) {
            throw new IOException("Invalid key profile directory");
        }
        return child;
    }

    private static List<String> names(Path directory) throws IOException {
        List<String> result = new ArrayList<>(profileFiles(directory).keySet());
        result.sort(String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder()));
        return result;
    }

    private static Map<String, Path> profileFiles(Path directory) throws IOException {
        Map<String, Path> result = new LinkedHashMap<>();
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(directory)) {
            for (Path entry : entries) {
                String filename = entry.getFileName().toString();
                if (!filename.toLowerCase(Locale.ROOT).endsWith(EXTENSION)
                        || !Files.isRegularFile(entry, LinkOption.NOFOLLOW_LINKS)) continue;
                String name = filename.substring(0, filename.length() - EXTENSION.length());
                try {
                    BindingProfile.validateName(name);
                    result.put(name, entry);
                } catch (IOException invalidName) {
                    // Keep non-selectable files out of the library.
                }
            }
        }
        return result;
    }

    private static Path file(Path directory, String name) throws IOException {
        BindingProfile.validateName(name);
        String filename = name + EXTENSION;
        Path match = null;
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(directory)) {
            for (Path entry : entries) {
                if (!entry.getFileName().toString().equalsIgnoreCase(filename)) continue;
                if (match != null) throw new FileAlreadyExistsException(name);
                if (!Files.isRegularFile(entry, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException("Invalid key profile file");
                }
                match = entry;
            }
        }
        return match == null ? directory.resolve(filename) : match;
    }

    private static synchronized Path write(Path directory, BindingProfile profile, boolean replace)
            throws IOException {
        Path target = file(directory, profile.name());
        if (!replace && Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new FileAlreadyExistsException(profile.name());
        }
        replaceBytes(target, PresetJson.encode(document(profile)), replace);
        return target;
    }

    private static void replaceBytes(Path target, byte[] bytes, boolean replace) throws IOException {
        if (bytes == null) {
            Files.delete(target);
            return;
        }
        if (bytes.length > MAX_BYTES) throw new IOException("Key profile is too large");
        Path stage = Files.createTempFile(target.getParent(), "ceqol-key-profile-", ".tmp");
        try {
            Files.write(stage, bytes);
            if (replace) {
                try {
                    Files.move(stage, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException unsupported) {
                    Files.move(stage, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } else {
                Files.move(stage, target);
            }
        } finally {
            Files.deleteIfExists(stage);
        }
    }

    public static JsonObject document(BindingProfile profile) {
        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT);
        root.addProperty("version", VERSION);
        root.addProperty("name", profile.name());
        JsonObject keys = new JsonObject();
        for (Map.Entry<String, BindingProfile.Value> entry : profile.bindings().entrySet()) {
            JsonObject assignment = new JsonObject();
            assignment.addProperty("code", entry.getValue().keyCode());
            assignment.addProperty("modifier", entry.getValue().modifier().name());
            keys.add(entry.getKey(), assignment);
        }
        root.add("bindings", keys);
        return root;
    }

    public static boolean fits(BindingProfile profile) {
        return PresetJson.encode(document(profile)).length <= MAX_BYTES;
    }

    private static BindingProfile read(Path path) throws IOException {
        return decode(readBytes(path));
    }

    private static byte[] readBytes(Path path) throws IOException {
        try (InputStream input = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS);
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (output.size() + count > MAX_BYTES) throw new IOException("Key profile is too large");
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        }
    }

    public static BindingProfile decode(byte[] bytes) throws IOException {
        if (bytes.length > MAX_BYTES) throw new IOException("Key profile is too large");
        try (JsonReader reader = new JsonReader(new InputStreamReader(new ByteArrayInputStream(bytes),
                StandardCharsets.UTF_8.newDecoder()))) {
            reader.setLenient(false);
            return readProfile(reader);
        } catch (RuntimeException failure) {
            throw new IOException("Invalid key profile", failure);
        }
    }

    private static BindingProfile readProfile(JsonReader reader) throws IOException {
        String format = null;
        int version = 0;
        String name = null;
        Map<String, BindingProfile.Value> bindings = null;
        Set<String> fields = new HashSet<>();
        reader.beginObject();
        while (reader.hasNext()) {
            String field = uniqueField(reader, fields);
            switch (field) {
                case "format": format = string(reader); break;
                case "version": version = integer(reader); break;
                case "name": name = string(reader); break;
                case "bindings": bindings = readBindings(reader); break;
                default: throw new IOException("Unknown key profile field: " + field);
            }
        }
        reader.endObject();
        if (!FORMAT.equals(format) || version != VERSION || name == null || bindings == null
                || reader.peek() != JsonToken.END_DOCUMENT) {
            throw new IOException("Invalid or unsupported key profile");
        }
        return new BindingProfile(name, bindings);
    }

    private static Map<String, BindingProfile.Value> readBindings(JsonReader reader) throws IOException {
        Map<String, BindingProfile.Value> bindings = new LinkedHashMap<>();
        reader.beginObject();
        while (reader.hasNext()) {
            if (bindings.size() == BindingProfile.MAX_BINDINGS) throw new IOException("Too many key bindings");
            String id = reader.nextName();
            if (bindings.containsKey(id)) throw new IOException("Duplicate key description");
            bindings.put(id, readValue(reader));
        }
        reader.endObject();
        return bindings;
    }

    private static BindingProfile.Value readValue(JsonReader reader) throws IOException {
        Integer code = null;
        KeyModifier modifier = null;
        Set<String> fields = new HashSet<>();
        reader.beginObject();
        while (reader.hasNext()) {
            String field = uniqueField(reader, fields);
            switch (field) {
                case "code": code = integer(reader); break;
                case "modifier": modifier = KeyModifier.valueOf(string(reader)); break;
                default: throw new IOException("Unknown key assignment field: " + field);
            }
        }
        reader.endObject();
        if (code == null || modifier == null) throw new IOException("Incomplete key assignment");
        return new BindingProfile.Value(code, modifier);
    }

    private static String uniqueField(JsonReader reader, Set<String> fields) throws IOException {
        String field = reader.nextName();
        if (!fields.add(field)) throw new IOException("Duplicate key profile field: " + field);
        return field;
    }

    private static String string(JsonReader reader) throws IOException {
        if (reader.peek() != JsonToken.STRING) throw new IOException("Expected a JSON string");
        return reader.nextString();
    }

    private static int integer(JsonReader reader) throws IOException {
        if (reader.peek() != JsonToken.NUMBER) throw new IOException("Expected a JSON number");
        return new BigDecimal(reader.nextString()).intValueExact();
    }
}
