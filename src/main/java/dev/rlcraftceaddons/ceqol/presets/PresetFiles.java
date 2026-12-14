package dev.rlcraftceaddons.ceqol.presets;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** All user-selected names stay below one of the fixed preset directories. */
final class PresetFiles {
    private final Path config;
    PresetFiles(Path config){this.config=config.toAbsolutePath().normalize();}
    Path directory(String folder)throws IOException {
        if(!Arrays.asList("presets","imports","exports","preset-backups","preset-archive","personal-backups","personal-backup-undo").contains(folder))
            throw new IOException("Unknown preset folder");
        Files.createDirectories(config);
        return realChildDirectory(realChildDirectory(config.toRealPath(), "ceqol"), folder);
    }

    private static Path realChildDirectory(Path parent, String name) throws IOException {
        Path dir = parent.resolve(name);
        if (!Files.exists(dir, LinkOption.NOFOLLOW_LINKS)) {
            try {
                Files.createDirectory(dir);
            } catch (FileAlreadyExistsException concurrentCreation) {
                // The checks below also cover a directory created by another caller.
            }
        }
        if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS) || !dir.toRealPath().equals(dir))
            throw new IOException("Invalid or linked preset directory");
        return dir;
    }

    Path file(String folder,String name)throws IOException {
        PresetJson.name(name);
        return regularTarget(directory(folder).resolve(name + ".json"));
    }

    List<Path> paths(String folder) throws IOException {
        List<Path> result = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory(folder))) {
            for (Path path : stream) {
                String filename = path.getFileName().toString();
                if (!filename.toLowerCase(Locale.ROOT).endsWith(".json")
                        || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) continue;
                try {
                    PresetJson.name(stem(path));
                    result.add(path);
                } catch (IOException ignored) {
                    // Skip files that could not be selected safely.
                }
            }
        }
        result.sort(Comparator.comparing(PresetFiles::stem, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(path -> path.getFileName().toString()));
        return result;
    }

    static String stem(Path file) {
        String filename = file.getFileName().toString();
        return filename.substring(0, filename.length() - 5);
    }

    Path exactFile(String folder, Path selected) throws IOException {
        Path dir = directory(folder);
        if (dir.equals(selected.getParent())) {
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
                for (Path path : stream) {
                    if (sameSpelling(path, selected) && Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                        return path;
                }
            }
        }
        throw new NoSuchFileException(selected.toString());
    }

    Path unusedTarget(String folder, String name, Path except) throws IOException {
        return namedTarget(folder, name, false, except);
    }

    void writeNamed(String folder, String name, byte[] bytes, boolean replace) throws IOException {
        write(namedTarget(folder, name, replace, null), bytes, replace);
    }

    Path replaceTarget(String folder, String name) throws IOException {
        return namedTarget(folder, name, true, null);
    }

    private Path namedTarget(String folder, String name, boolean replace, Path except) throws IOException {
        PresetJson.name(name);
        Path dir = directory(folder);
        String filename = name + ".json";
        Path match = null;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path path : stream) {
                if (!path.getFileName().toString().equalsIgnoreCase(filename)
                        || except != null && sameSpelling(path, except)) continue;
                if (!replace || match != null) throw new FileAlreadyExistsException(name);
                match = path;
            }
        }
        return match == null ? dir.resolve(filename) : regularTarget(match);
    }

    private static boolean sameSpelling(Path left, Path right) {
        return left.getFileName().toString().equals(right.getFileName().toString());
    }

    private static Path regularTarget(Path file) throws IOException {
        if (Files.exists(file, LinkOption.NOFOLLOW_LINKS) && !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Invalid preset file");
        return file;
    }

    byte[] read(String folder,String name)throws IOException {
        return read(file(folder, name));
    }

    private static byte[] read(Path file) throws IOException {
        return read(file, PresetJson.MAX_BYTES);
    }

    private static byte[] read(Path file, int maxBytes) throws IOException {
        try (InputStream input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS);
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (output.size() + count > maxBytes) throw new IOException("Settings file is too large");
                output.write(buffer, 0, count);
            }
            return output.toByteArray();
        }
    }

    static Snapshot snapshot(Path file) throws IOException {
        return snapshot(file, PresetJson.MAX_BYTES);
    }

    static Snapshot snapshot(Path file, int maxBytes) throws IOException {
        BasicFileAttributes before = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!before.isRegularFile() || before.size() > maxBytes)
            throw new IOException("Invalid or too large preset file");
        byte[] bytes = read(file, maxBytes);
        BasicFileAttributes after = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!after.isRegularFile() || !sameAttributes(before, after) || bytes.length != after.size())
            throw new IOException("Preset file changed while reading");
        return new Snapshot(after, bytes);
    }

    private static boolean sameAttributes(BasicFileAttributes left, BasicFileAttributes right) {
        return left.size() == right.size() && left.creationTime().equals(right.creationTime())
                && left.lastModifiedTime().equals(right.lastModifiedTime())
                && Objects.equals(left.fileKey(), right.fileKey());
    }

    static final class Snapshot {
        final BasicFileAttributes attributes;
        final byte[] bytes;

        Snapshot(BasicFileAttributes attributes, byte[] bytes) {
            this.attributes = attributes;
            this.bytes = bytes;
        }

        byte[] digest() {
            try {
                return MessageDigest.getInstance("SHA-256").digest(bytes);
            } catch (NoSuchAlgorithmException impossible) {
                throw new AssertionError(impossible);
            }
        }

        boolean matches(BasicFileAttributes expected, byte[] digest) {
            return sameAttributes(attributes, expected) && Arrays.equals(digest(), digest);
        }
    }

    static void write(Path file,byte[] bytes,boolean replace)throws IOException {
        Files.createDirectories(file.getParent());
        if(Files.isSymbolicLink(file))throw new IOException("Refusing symbolic preset target");
        Path stage=Files.createTempFile(file.getParent(),"ceqol-preset-",".tmp");
        try {
            Files.write(stage,bytes);
            if(!replace) {Files.move(stage,file);return;}
            try {Files.move(stage,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException e){Files.move(stage,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(stage);}
    }
}
