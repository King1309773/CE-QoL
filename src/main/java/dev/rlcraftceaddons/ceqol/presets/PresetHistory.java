package dev.rlcraftceaddons.ceqol.presets;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The list and the quick undo/redo switch commit together in one atomic replacement. */
final class PresetHistory {
    static final int LIMIT = 5;
    private static final String FORMAT = "ceqol-undo-history";
    private static final String FILENAME = "Last before apply";
    final List<Entry> recent = new ArrayList<>();
    Entry redo;
    private byte[] original;
    private boolean legacy;

    static final class Entry {
        final String id, name;
        final PresetUndo checkpoint;
        private JsonObject protectedFields = new JsonObject();

        Entry(String name, PresetUndo checkpoint) {
            this(UUID.randomUUID().toString(), name, checkpoint);
        }

        private Entry(String id, String name, PresetUndo checkpoint) {
            this.id = id;
            this.name = name;
            this.checkpoint = checkpoint;
        }

        PresetUndo eligible(PresetSchema schema) {
            return checkpoint.eligible(schema, protectedFields);
        }

        void protect(JsonObject skipped) {
            for (Map.Entry<String, JsonElement> group : checkpoint.protectedSubset(skipped).entrySet()) {
                JsonObject fields = protectedFields.getAsJsonObject(group.getKey());
                if (fields == null) protectedFields.add(group.getKey(), group.getValue());
                else for (Map.Entry<String, JsonElement> field : group.getValue().getAsJsonObject().entrySet())
                    fields.add(field.getKey(), field.getValue());
            }
        }

        JsonObject document() {
            JsonObject doc = new JsonObject();
            doc.addProperty("id", id);
            doc.addProperty("name", name);
            doc.add("checkpoint", checkpoint.document());
            doc.add("protected", protectedFields);
            return doc;
        }

        static Entry read(JsonObject doc, PresetSchema schema) throws IOException {
            if (doc.size() != 4 || !doc.getAsJsonPrimitive("id").isString()
                    || !doc.getAsJsonPrimitive("name").isString()) throw new IOException("Invalid history entry");
            String id = doc.get("id").getAsString();
            if (!"legacy".equals(id) && !UUID.fromString(id).toString().equals(id))
                throw new IOException("Invalid history ID");
            String name = doc.get("name").getAsString();
            if (!name.isEmpty()) PresetJson.name(name);
            Entry entry = new Entry(id, name, PresetUndo.read(doc.getAsJsonObject("checkpoint"), schema));
            JsonObject blocked = doc.getAsJsonObject("protected");
            if (!entry.checkpoint.protectedSubset(blocked).equals(blocked))
                throw new IOException("Invalid protected fields");
            entry.protectedFields = blocked;
            return entry;
        }
    }

    static PresetHistory load(PresetFiles files, PresetSchema schema) throws IOException {
        PresetHistory history = new PresetHistory();
        Path path = files.file("preset-backups", FILENAME);
        if (!Files.exists(path)) return history;
        history.original = files.read("preset-backups", FILENAME);
        JsonObject doc = PresetJson.decodeObject(history.original, 7);
        if (!new JsonPrimitive(FORMAT).equals(doc.get("format"))) {
            history.legacy = true;
            if (PresetUndo.recognizes(doc)) {
                history.recent.add(new Entry("legacy", "", PresetUndo.read(doc, schema)));
            } else {
                PresetJson.validate(doc, schema);
            }
            return history;
        }
        try {
            if (doc.size() != (doc.has("redo") ? 4 : 3) || !doc.getAsJsonPrimitive("version").isNumber()
                    || doc.get("version").getAsBigDecimal().intValueExact() != 1)
                throw new IOException("Unsupported undo history");
            JsonObject items = doc.getAsJsonObject("recent");
            if (items.size() > LIMIT) throw new IOException("Too many history entries");
            Set<String> ids = new HashSet<>();
            for (int i = 0; i < items.size(); i++) {
                Entry entry = Entry.read(items.getAsJsonObject(Integer.toString(i)), schema);
                if (!ids.add(entry.id)) throw new IOException("Duplicate history ID");
                history.recent.add(entry);
            }
            if (doc.has("redo")) {
                history.redo = Entry.read(doc.getAsJsonObject("redo"), schema);
                if (!ids.add(history.redo.id)) throw new IOException("Duplicate redo ID");
            }
            return history;
        } catch (RuntimeException invalid) {
            throw new IOException("Invalid undo history", invalid);
        }
    }

    Entry latest() { return recent.isEmpty() ? null : recent.get(0); }
    Entry quick() { return redo == null ? latest() : redo; }

    void push(Entry entry) {
        recent.add(0, entry);
        if (recent.size() > LIMIT) recent.remove(LIMIT);
        redo = null;
    }

    void step(Entry entry, PresetUndo eligible) {
        boolean redoing = entry == redo;
        if (!redoing) recent.remove(0);
        JsonObject skipped = entry.checkpoint.skippedBy(eligible);
        for (Entry older : recent) older.protect(skipped);
        redo = null;
        if (eligible.changes().size() == 0) return;
        Entry inverse = new Entry(entry.name, eligible.reverse());
        if (redoing) push(inverse);
        else redo = inverse;
    }

    void commit(PresetFiles files, Path attempt) throws IOException {
        Path target = files.file("preset-backups", FILENAME);
        byte[] current = Files.exists(target) ? files.read("preset-backups", FILENAME) : null;
        if (!Arrays.equals(current, original)) throw new IOException("Undo history changed during operation");
        if (legacy) PresetFiles.write(attempt.resolve("previous-checkpoint.json"), original, false);
        JsonObject document = new JsonObject();
        document.addProperty("format", FORMAT);
        document.addProperty("version", 1);
        JsonObject entries = new JsonObject();
        for (int i = 0; i < recent.size(); i++) entries.add(Integer.toString(i), recent.get(i).document());
        document.add("recent", entries);
        if (redo != null) document.add("redo", redo.document());
        byte[] bytes = PresetJson.encode(document);
        if (bytes.length > PresetJson.MAX_BYTES) throw new IOException("Undo history too large");
        PresetFiles.write(target, bytes, original != null);
    }
}
