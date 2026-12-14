package dev.rlcraftceaddons.ceqol.sharedconfig;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Extracts personal values and merges them into an existing instance's own schema. */
public interface SettingsCodec {
    JsonObject capture(byte[] bytes) throws IOException;

    Merge merge(byte[] target, JsonObject saved) throws IOException;

    default JsonObject undoReview(byte[] target) throws IOException {
        return capture(target);
    }

    /** Reverses confirmed changes that still have the value the application wrote. */
    default Merge undo(byte[] target, JsonObject original, JsonObject applied, JsonObject reviewed) throws IOException {
        return SettingsUndo.undo(this, target, original, applied, reviewed, this::merge);
    }

    final class Merge {
        public final byte[] bytes;
        public final List<String> changes;
        public final int skipped;

        public Merge(byte[] bytes, List<String> changes, int skipped) {
            this.bytes = bytes;
            this.changes = Collections.unmodifiableList(new ArrayList<>(changes));
            this.skipped = skipped;
        }
    }
}
