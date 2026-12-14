package dev.rlcraftceaddons.visualcontrols.binding;

import com.northwestwind.forgeautofish.keybind.KeyBinds;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;

/** A side-effect-free preview tied to the exact controls state the player reviewed. */
public final class BindingProfilePlan {
    public final List<Change> changes;
    public final List<String> missing;
    public final List<String> ambiguous;
    public final List<Conflict> conflicts;
    final BindingEditor editor;
    final List<Snapshot> before;

    BindingProfilePlan(BindingEditor editor, List<Snapshot> before, List<Change> changes, List<String> missing,
                       List<String> ambiguous, List<Conflict> conflicts) {
        this.editor = editor;
        this.before = immutable(before);
        this.changes = immutable(changes);
        this.missing = immutable(missing);
        this.ambiguous = immutable(ambiguous);
        this.conflicts = immutable(conflicts);
    }

    private static <T> List<T> immutable(List<T> values) {
        return Collections.unmodifiableList(new ArrayList<>(values));
    }

    public static final class Change {
        public final KeyBinding binding;
        public final String id;
        public final int previousCode, nextCode;
        public final KeyModifier previousModifier, nextModifier;

        Change(Snapshot before, int nextCode, KeyModifier nextModifier) {
            binding = before.binding;
            id = before.id;
            previousCode = before.code;
            previousModifier = before.modifier;
            this.nextCode = nextCode;
            this.nextModifier = nextModifier;
        }
    }

    public static final class Conflict {
        public final KeyBinding first, second;

        Conflict(KeyBinding first, KeyBinding second) {
            this.first = first;
            this.second = second;
        }
    }

    static final class Snapshot {
        final KeyBinding binding;
        final String id;
        final int code;
        final KeyModifier modifier;
        final IKeyConflictContext context;

        Snapshot(KeyBinding binding) {
            this.binding = binding;
            id = profileId(binding);
            code = binding.getKeyCode();
            modifier = binding.getKeyModifier();
            context = binding.getKeyConflictContext();
        }

        boolean matches(KeyBinding current) {
            return binding == current && code == current.getKeyCode() && modifier == current.getKeyModifier()
                    && context == current.getKeyConflictContext() && Objects.equals(id, profileId(current));
        }

        private static String profileId(KeyBinding binding) {
            // AutoFish historically persisted a translated description in options.txt.
            return binding == KeyBinds.autofish ? "key.forgeautofish.autofish" : binding.getKeyDescription();
        }
    }
}
