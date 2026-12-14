package dev.rlcraftceaddons.ceqol.presets;

import com.google.gson.*;
import dev.rlcraftceaddons.ceqol.config.ConfigFileStore;
import dev.rlcraftceaddons.sdtemperaturehud.client.HudSettings;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

/** User-triggered operations only. Importing never applies a preset. */
public final class PresetService {
    // Config values are static across service instances, including newly opened screens.
    private static final Object SETTINGS_LOCK = new Object();
    private final Path config;
    private final PresetSchema schema=new PresetSchema();
    private final PresetFiles files;
    private final Runnable refreshTemperature;
    public PresetService(Path config,Runnable refreshTemperature) {
        this.config=config.toAbsolutePath().normalize();files=new PresetFiles(this.config);this.refreshTemperature=refreshTemperature;
    }
    public JsonObject capture(String name,String scope)throws IOException {return PresetJson.document(name,schema.capture(scope,false));}
    public JsonObject defaults(String scope)throws IOException {return PresetJson.document("Defaults",schema.capture(scope,true));}
    public List<String> list(String folder)throws IOException {
        List<String> result = new ArrayList<>();
        for (Path file : files.paths(folder)) result.add(PresetFiles.stem(file));
        return result;
    }
    public Path directory(String folder)throws IOException {return files.directory(folder);}
    public JsonObject read(String name)throws IOException {return PresetJson.decode(files.read("presets",name),schema);}
    public synchronized void save(JsonObject doc,boolean replace)throws IOException {
        PresetJson.validate(doc,schema);
        files.writeNamed("presets", doc.get("name").getAsString(), PresetJson.encode(doc), replace);
    }
    public synchronized void export(String name,boolean replace)throws IOException {
        files.writeNamed("exports", name, PresetJson.encode(read(name)), replace);
    }
    public JsonObject importFile(String filename,boolean replace)throws IOException {
        JsonObject doc=inspectImport(filename);save(doc,replace);return doc;
    }
    public JsonObject inspectImport(String filename)throws IOException {return PresetJson.decode(files.read("imports",filename),schema);}

    public enum Library {
        PRESETS("presets"), IMPORTS("imports"), ARCHIVE("preset-archive");

        private final String folder;

        Library(String folder) { this.folder = folder; }
    }

    public static final class LibraryEntry {
        private final Library library;
        private final Path path;
        private final String documentName;
        private final List<String> groups;
        private final BasicFileAttributes attributes;
        private final byte[] digest;

        private LibraryEntry(Library library, Path path, JsonObject document, PresetFiles.Snapshot snapshot) {
            this.library = library;
            this.path = path;
            documentName = document == null ? fileName() : document.get("name").getAsString();
            List<String> included = new ArrayList<>();
            if (document != null) {
                JsonObject settings = document.getAsJsonObject("settings");
                for (String group : PresetSchema.GROUPS) {
                    if (settings.has(group)) included.add(group);
                }
            }
            groups = Collections.unmodifiableList(included);
            attributes = snapshot == null ? null : snapshot.attributes;
            digest = snapshot == null ? null : snapshot.digest();
        }

        public String fileName() { return PresetFiles.stem(path); }
        public String fileId() { return path.getFileName().toString(); }
        public String documentName() { return documentName; }
        public List<String> groups() { return groups; }
        public boolean valid() { return digest != null; }
    }

    public static final class StaleFileException extends IOException {
        private static final long serialVersionUID = 1L;

        private StaleFileException(Path path, IOException cause) {
            super("Preset changed after it was listed: " + path.getFileName(), cause);
        }
    }

    public synchronized List<LibraryEntry> entries(Library library) throws IOException {
        List<LibraryEntry> result = new ArrayList<>();
        for (Path path : files.paths(library.folder)) {
            try {
                PresetFiles.Snapshot snapshot = PresetFiles.snapshot(path);
                result.add(new LibraryEntry(library, path, PresetJson.decode(snapshot.bytes, schema), snapshot));
            } catch (IOException invalid) {
                result.add(new LibraryEntry(library, path, null, null));
            }
        }
        return result;
    }

    public Path directory(Library library) throws IOException {
        return directory(library.folder);
    }

    public synchronized JsonObject read(LibraryEntry entry) throws IOException {
        return PresetJson.decode(current(entry).bytes, schema);
    }

    public synchronized void export(LibraryEntry entry, boolean replace) throws IOException {
        requireLibrary(entry, Library.PRESETS);
        files.writeNamed("exports", entry.fileName(), PresetJson.encode(read(entry)), replace);
    }

    public static final class Overwrite {
        private final String folder, requestedName;
        private final Path file;
        private final PresetFiles.Snapshot reviewed;

        private Overwrite(String folder, String requestedName, Path file, PresetFiles.Snapshot reviewed) {
            this.folder = folder;
            this.requestedName = requestedName;
            this.file = file;
            this.reviewed = reviewed;
        }

        public String fileName() { return PresetFiles.stem(file); }
        public String fileId() { return file.getFileName().toString(); }
    }

    public synchronized Overwrite previewOverwrite(String folder, String name) throws IOException {
        if (!"presets".equals(folder) && !"exports".equals(folder)) throw new IOException("Invalid overwrite folder");
        Path file = files.replaceTarget(folder, name);
        return new Overwrite(folder, name, file, PresetFiles.snapshot(file));
    }

    public synchronized void save(JsonObject doc, Overwrite overwrite) throws IOException {
        PresetJson.validate(doc, schema);
        replace("presets", doc.get("name").getAsString(), PresetJson.encode(doc), overwrite);
    }

    public synchronized void export(LibraryEntry entry, Overwrite overwrite) throws IOException {
        requireLibrary(entry, Library.PRESETS);
        replace("exports", entry.fileName(), PresetJson.encode(read(entry)), overwrite);
    }

    private void replace(String folder, String name, byte[] bytes, Overwrite overwrite) throws IOException {
        if (!folder.equals(overwrite.folder) || !name.equals(overwrite.requestedName))
            throw new IOException("Overwrite target does not match");
        try {
            Path original = files.exactFile(folder, overwrite.file);
            PresetFiles.Snapshot current = PresetFiles.snapshot(original);
            if (!current.matches(overwrite.reviewed.attributes, overwrite.reviewed.digest()))
                throw new StaleFileException(original, null);
        } catch (StaleFileException stale) {
            throw stale;
        } catch (IOException changed) {
            throw new StaleFileException(overwrite.file, changed);
        }
        PresetFiles.write(overwrite.file, bytes, true);
    }

    public synchronized void rename(LibraryEntry entry, String name) throws IOException {
        requireLibrary(entry, Library.PRESETS);
        PresetJson.name(name);
        JsonObject document = read(entry);
        if (entry.fileName().equals(name) && entry.documentName().equals(name)) return;
        files.unusedTarget(Library.PRESETS.folder, name, entry.path);
        document.addProperty("name", name);

        // Keep the exact original available throughout the rename, including case-only changes.
        Path work = Files.createTempDirectory(files.directory("preset-backups"), "rename-");
        Path original = work.resolve(entry.fileId());
        Path stage = work.resolve("replacement.tmp");
        try {
            Files.write(stage, PresetJson.encode(document), StandardOpenOption.CREATE_NEW);
            moveReviewed(entry, original);
            try {
                Path target = files.unusedTarget(Library.PRESETS.folder, name, null);
                Files.move(stage, target);
            } catch (IOException | RuntimeException failure) {
                restoreMoved(entry, original, failure);
                throw failure;
            }
            cleanUp(original);
        } finally {
            cleanUp(stage);
            cleanUp(work);
        }
    }

    public synchronized void archive(LibraryEntry entry) throws IOException {
        moveBetween(entry, Library.PRESETS, Library.ARCHIVE);
    }

    public synchronized void restore(LibraryEntry entry) throws IOException {
        moveBetween(entry, Library.ARCHIVE, Library.PRESETS);
    }

    private void moveBetween(LibraryEntry entry, Library from, Library to) throws IOException {
        requireLibrary(entry, from);
        Path target = files.unusedTarget(to.folder, entry.fileName(), null);
        moveReviewed(entry, target.resolveSibling(entry.fileId()));
    }

    private void moveReviewed(LibraryEntry entry, Path target) throws IOException {
        current(entry);
        Files.move(entry.path, target);
        try {
            verify(entry, target);
        } catch (IOException | RuntimeException failure) {
            restoreMoved(entry, target, failure);
            throw failure;
        }
    }

    private void restoreMoved(LibraryEntry entry, Path moved, Throwable failure) {
        try {
            files.unusedTarget(entry.library.folder, entry.fileName(), null);
            Files.move(moved, entry.path);
        } catch (IOException | RuntimeException rollback) {
            failure.addSuppressed(rollback);
        }
    }

    private PresetFiles.Snapshot current(LibraryEntry entry) throws IOException {
        if (entry == null || !entry.valid()) throw new IOException("Invalid library selection");
        try {
            return verify(entry, files.exactFile(entry.library.folder, entry.path));
        } catch (StaleFileException stale) {
            throw stale;
        } catch (IOException changed) {
            throw new StaleFileException(entry.path, changed);
        }
    }

    private static PresetFiles.Snapshot verify(LibraryEntry entry, Path path) throws IOException {
        PresetFiles.Snapshot snapshot = PresetFiles.snapshot(path);
        if (!snapshot.matches(entry.attributes, entry.digest)) throw new StaleFileException(entry.path, null);
        return snapshot;
    }

    private static void requireLibrary(LibraryEntry entry, Library library) throws IOException {
        if (entry == null || entry.library != library || !entry.valid()) throw new IOException("Invalid library selection");
    }

    private static void cleanUp(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException | SecurityException ignored) {
            // An original retained after a failed rollback is available in preset-backups.
        }
    }

    public boolean hasUndo()throws IOException {return previewUndo()!=null;}
    public List<HistoryEntry> history() throws IOException {
        synchronized (SETTINGS_LOCK) {
            List<HistoryEntry> entries = new ArrayList<>();
            for (PresetHistory.Entry entry : PresetHistory.load(files, schema).recent)
                entries.add(new HistoryEntry(entry, schema));
            return Collections.unmodifiableList(entries);
        }
    }
    public static final class HistoryEntry {
        private final PresetHistory.Entry entry;
        private final List<FieldChange> changes;
        private HistoryEntry(PresetHistory.Entry entry, PresetSchema schema) {
            this.entry = entry;
            changes = Collections.unmodifiableList(entry.checkpoint.describe(schema));
        }
        public String name() { return entry.name; }
        public boolean isHudLayout() { return entry.checkpoint.isHudLayout(); }
        public List<FieldChange> changes() { return changes; }
    }
    public UndoPreview previewHistoryUndo(HistoryEntry selected) throws IOException {
        synchronized (SETTINGS_LOCK) {
            PresetHistory.Entry latest = PresetHistory.load(files, schema).latest();
            if (selected == null || latest == null || !selected.entry.document().equals(latest.document()))
                throw new IOException("History selection changed");
            return new UndoPreview(latest, schema, true);
        }
    }
    public UndoPreview previewUndo() throws IOException {
        synchronized (SETTINGS_LOCK) {
            PresetHistory.Entry quick = PresetHistory.load(files, schema).quick();
            if (quick == null) return null;
            UndoPreview preview = new UndoPreview(quick, schema, false);
            return preview.fieldCount() == 0 ? null : preview;
        }
    }
    public void undo() throws IOException {
        synchronized (SETTINGS_LOCK) {
            UndoPreview plan = previewUndo();
            if (plan == null) throw new IOException("No settings can be undone");
            undo(plan);
        }
    }
    public void undo(UndoPreview confirmed) throws IOException {
        synchronized (SETTINGS_LOCK) {
            if (confirmed == null) throw new IOException("Missing undo confirmation");
            PresetHistory history = PresetHistory.load(files, schema);
            PresetHistory.Entry entry = confirmed.fromHistory ? history.latest() : history.quick();
            if (entry == null || !entry.document().equals(confirmed.entry.document()))
                throw new IOException("Undo changed after confirmation was opened");
            PresetUndo eligible = entry.eligible(schema);
            PresetUndo undo = eligible.reverse();
            if (!undo.document().equals(confirmed.undo.document()))
                throw new IOException("Settings changed after confirmation was opened");
            history.step(entry, eligible);
            JsonObject changes = undo.changes();
            transact(changes, schema.captureFields(changes), undo.document(), true, history);
        }
    }
    public static final class UndoPreview {
        private final PresetHistory.Entry entry;
        private final PresetUndo undo;
        private final JsonObject settings;
        private final List<FieldChange> changes;
        private final boolean fromHistory;
        private UndoPreview(PresetHistory.Entry entry, PresetSchema schema, boolean fromHistory) {
            this.entry = entry;
            this.fromHistory = fromHistory;
            undo = entry.eligible(schema).reverse();
            settings = undo.changes();
            changes = Collections.unmodifiableList(undo.describe(schema));
        }
        public boolean isHudLayout(){return undo.isHudLayout();}
        public int fieldCount(){return changes.size();}
        public List<FieldChange> changes(){return changes;}
        public boolean affects(String group,String field) {
            return settings.has(group) && settings.getAsJsonObject(group).has(field);
        }
    }
    public void apply(JsonObject document)throws IOException {
        synchronized (SETTINGS_LOCK) { applyPlan(previewApply(document)); }
    }

    public synchronized ApplyPreview previewApply(JsonObject document) throws IOException {
        JsonObject doc = PresetJson.validate(document, schema);
        JsonObject settings = schema.canonicalSettings(doc.getAsJsonObject("settings"));
        JsonObject before = schema.subsetCurrent(settings);
        PresetUndo undo = PresetUndo.capture(false, before, settings);
        List<FieldChange> changes = schema.describeChanges(before, undo.changes());
        return new ApplyPreview(doc.get("name").getAsString(), before, settings, undo, changes);
    }

    /** Returns false if the current values differ from those the player reviewed. */
    public boolean applyConfirmed(ApplyPreview preview) throws IOException {
        synchronized (SETTINGS_LOCK) {
            if (!preview.before.equals(schema.subsetCurrent(preview.settings))) return false;
            if (!preview.changes.isEmpty()) applyPlan(preview);
            return true;
        }
    }

    ApplyPreview previewBackupUndo(PresetUndo checkpoint) {
        synchronized (SETTINGS_LOCK) {
            PresetUndo undo = checkpoint.eligible(schema, new JsonObject()).reverse();
            JsonObject changes = undo.changes();
            return new ApplyPreview("Last restore", schema.captureFields(changes), changes, undo, undo.describe(schema));
        }
    }

    boolean undoBackupSettings(PresetUndo checkpoint, ApplyPreview preview) throws IOException {
        synchronized (SETTINGS_LOCK) {
            if (!preview.undo.document().equals(previewBackupUndo(checkpoint).undo.document())) return false;
            if (!preview.changes.isEmpty()) {
                transact(preview.settings, preview.before, preview.undo.document(), true, null);
            }
            return true;
        }
    }

    private void applyPlan(ApplyPreview preview) throws IOException {
        JsonObject checkpoint = preview.changes.isEmpty() ? null : preview.undo.document();
        transact(preview.settings, preview.before, checkpoint, false,
                checkpoint == null ? null : record(preview.name, preview.undo));
    }

    public static final class ApplyPreview {
        private final String name;
        private final JsonObject before, settings;
        private final PresetUndo undo;
        private final List<FieldChange> changes;

        private ApplyPreview(String name, JsonObject before, JsonObject settings, PresetUndo undo,
                List<FieldChange> changes) {
            this.name = name;
            this.before = before;
            this.settings = settings;
            this.undo = undo;
            this.changes = Collections.unmodifiableList(changes);
        }

        public String name() { return name; }
        public List<FieldChange> changes() { return changes; }
        PresetUndo checkpoint() { return undo; }
    }

    public static final class FieldChange {
        public final String group, field, labelKey;
        public final JsonPrimitive before, after;

        FieldChange(String group, String field, String labelKey, JsonPrimitive before, JsonPrimitive after) {
            this.group = group;
            this.field = field;
            this.labelKey = labelKey;
            this.before = before;
            this.after = after;
        }
    }
    private PresetHistory record(String name, PresetUndo checkpoint) throws IOException {
        PresetHistory history = PresetHistory.load(files, schema);
        history.push(new PresetHistory.Entry(name, checkpoint));
        return history;
    }
    public void applyHudLayout(JsonObject document)throws IOException {
        synchronized (SETTINGS_LOCK) {
            JsonObject settings=PresetJson.validate(document,schema).getAsJsonObject("settings");
            PresetUndo undo=PresetUndo.capture(true,schema.subsetCurrent(settings),settings);
            JsonObject changed=undo.changes();
            if(changed.size()!=0)transact(changed,schema.captureFields(changed),undo.document(),true,record("",undo));
        }
    }
    private void transact(JsonObject settings,JsonObject before,JsonObject checkpoint,boolean partial,
            PresetHistory history)throws IOException {
        Map<Path,byte[]> originals=new LinkedHashMap<>(),written=new LinkedHashMap<>();
        Path attempt=files.directory("preset-backups").resolve(UUID.randomUUID().toString());Files.createDirectory(attempt);
        for(Map.Entry<String,JsonElement> entry:settings.entrySet()) {
            Path target=config.resolve(schema.file(entry.getKey()));
            if(Files.isSymbolicLink(target))throw new IOException("Symbolic config targets cannot be replaced by a preset");
            byte[] bytes=Files.exists(target)?Files.readAllBytes(target):null;originals.put(target,bytes);
            if(bytes!=null)PresetFiles.write(attempt.resolve(target.getFileName()),bytes,false);
        }
        JsonObject backup=partial?checkpoint:PresetJson.document("Before apply",before);
        PresetFiles.write(attempt.resolve("before.json"),PresetJson.encode(backup),false);
        boolean temperature=settings.has("temperature");
        try {
            for(Map.Entry<String,JsonElement> entry:settings.entrySet()) {
                String group=entry.getKey();JsonObject values=entry.getValue().getAsJsonObject();Path target=config.resolve(schema.file(group));
                ConfigFileStore.write(target.toFile(),c->{
                    try {schema.write(c,group,values);}catch(IOException e){throw new IllegalArgumentException(e);}
                },c->schema.matches(c,group,values));
                written.put(target,Files.readAllBytes(target));
            }
            schema.applyFields(settings);
            if(temperature){
                // A partial write already updated its live fields. Reload Forge's cache for later settings saves.
                if(partial && refreshTemperature instanceof TemperaturePresetBridge) {
                    ((TemperaturePresetBridge)refreshTemperature).reloadOnly();
                }else{
                    try {refreshTemperature.run();}
                    finally {Path temp=config.resolve("sdtemperaturehud.cfg");if(Files.isRegularFile(temp))written.put(temp,Files.readAllBytes(temp));}
                }
                HudSettings.refreshFromConfig();
            }
            for(Map.Entry<String,JsonElement> entry:settings.entrySet())if(!schema.matches(
                    ConfigFileStore.read(config.resolve(schema.file(entry.getKey())).toFile()),entry.getKey(),entry.getValue().getAsJsonObject()))
                throw new IOException("Preset persistence verification failed");
            if(history!=null)history.commit(files,attempt);
        }catch(IOException|RuntimeException problem) {
            IOException failure=new IOException("Preset application failed; previous settings restored where possible",problem);
            for(Map.Entry<Path,byte[]> entry:originals.entrySet()) {
                Path path=entry.getKey();byte[] original=entry.getValue();
                try {
                    if(!written.containsKey(path))continue;
                    byte[] current=Files.exists(path)?Files.readAllBytes(path):null;
                    // A concurrent external edit must not be silently overwritten by rollback.
                    if(!Arrays.equals(current,written.get(path)))throw new IOException("Config changed externally during rollback");
                    if(original==null)Files.deleteIfExists(path);else PresetFiles.write(path,original,true);
                }catch(IOException rollback){failure.addSuppressed(rollback);}
            }
            schema.applyFields(before);
            if(temperature)try{
                if(refreshTemperature instanceof TemperaturePresetBridge)((TemperaturePresetBridge)refreshTemperature).reloadOnly();
                else refreshTemperature.run();
                HudSettings.refreshFromConfig();
            }catch(RuntimeException rollback){failure.addSuppressed(rollback);}
            throw failure;
        }
    }
}
