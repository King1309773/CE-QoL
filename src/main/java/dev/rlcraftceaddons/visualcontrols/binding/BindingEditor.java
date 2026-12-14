package dev.rlcraftceaddons.visualcontrols.binding;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfilePlan.Change;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfilePlan.Conflict;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfilePlan.Snapshot;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;

/** Applies edits only to controls in the supplied runtime registry. */
public final class BindingEditor {
    private final Supplier<KeyBinding[]> runtimeBindings;
    private final Runnable save;
    private final Path optionsFile;
    private List<Change> lastChanges = Collections.emptyList();
    private boolean lastEditIsProfile;

    public BindingEditor(KeyBinding[] bindings, Runnable save) {
        this(() -> bindings, save);
        Objects.requireNonNull(bindings, "bindings");
    }

    public BindingEditor(Supplier<KeyBinding[]> bindings, Runnable save) {
        this(bindings, save, null);
    }

    public BindingEditor(Supplier<KeyBinding[]> bindings, Runnable save, Path optionsFile) {
        this.runtimeBindings = Objects.requireNonNull(bindings, "bindings");
        this.save = Objects.requireNonNull(save, "save");
        this.optionsFile = optionsFile;
    }

    public void bind(KeyBinding binding, int keyCode, KeyModifier modifier) {
        requireRegistered(binding);
        KeyModifier effective = effectiveModifier(keyCode, modifier);
        Snapshot before = new Snapshot(binding);
        if (before.code != keyCode || before.modifier != effective) {
            List<Change> changes = Collections.singletonList(new Change(before, keyCode, effective));
            commit(changes, true, false);
            lastChanges = changes;
            lastEditIsProfile = false;
        }
    }

    public BindingProfile captureProfile(String name) {
        return new BindingProfile(name, captureBindings(registeredBindings()));
    }

    public Set<String> bindingDescriptions() {
        Set<String> descriptions = new LinkedHashSet<>();
        for (KeyBinding binding : registeredBindings()) descriptions.add(binding.getKeyDescription());
        return Collections.unmodifiableSet(descriptions);
    }

    public int countUnexportableBindings() {
        List<KeyBinding> all = registeredBindings();
        return all.size() - captureBindings(all).size();
    }

    private static Map<String, BindingProfile.Value> captureBindings(List<KeyBinding> all) {
        Map<String, Snapshot> byId = new LinkedHashMap<>();
        Set<String> ambiguous = new LinkedHashSet<>();
        for (KeyBinding binding : all) indexId(new Snapshot(binding), byId, ambiguous);
        Map<String, BindingProfile.Value> values = new LinkedHashMap<>();
        for (Snapshot entry : byId.values()) {
            if (entry.code >= BindingProfile.Value.MIN_KEY_CODE && entry.code <= BindingProfile.Value.MAX_KEY_CODE
                    && entry.modifier != null && BindingProfile.validId(entry.id)) {
                values.put(entry.id, new BindingProfile.Value(entry.code, normalizeModifier(entry.code, entry.modifier)));
            }
        }
        return values;
    }

    public BindingProfilePlan previewProfile(BindingProfile profile) {
        return previewProfile(profile, null);
    }

    /** Rolls back only bindings still set to the values applied by the restore. */
    public BindingProfilePlan previewProfileUndo(BindingProfile previous, BindingProfile applied) {
        return previewProfile(previous, applied);
    }

    private BindingProfilePlan previewProfile(BindingProfile profile, BindingProfile expected) {
        List<Snapshot> before = new ArrayList<>();
        Map<String, Snapshot> byId = new LinkedHashMap<>();
        Set<String> duplicateIds = new LinkedHashSet<>();
        for (KeyBinding binding : registeredBindings()) {
            Snapshot state = new Snapshot(binding);
            before.add(state);
            indexId(state, byId, duplicateIds);
        }

        Map<KeyBinding, Change> staged = new IdentityHashMap<>();
        List<Change> changes = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        List<String> ambiguous = new ArrayList<>();
        for (Map.Entry<String, BindingProfile.Value> assignment : profile.bindings().entrySet()) {
            String id = assignment.getKey();
            Snapshot current = byId.get(id);
            if (current == null) {
                (duplicateIds.contains(id) ? ambiguous : missing).add(id);
                continue;
            }
            if (expected != null) {
                BindingProfile.Value applied = expected.bindings().get(id);
                if (applied == null || current.code != applied.keyCode() || current.modifier != applied.modifier()) continue;
            }
            int code = assignment.getValue().keyCode();
            KeyModifier modifier = normalizeModifier(code, assignment.getValue().modifier());
            if (current.code != code || current.modifier != modifier) {
                Change change = new Change(current, code, modifier);
                changes.add(change);
                staged.put(current.binding, change);
            }
        }
        return new BindingProfilePlan(this, before, changes, missing, ambiguous, introducedConflicts(before, staged));
    }

    private static void indexId(Snapshot state, Map<String, Snapshot> byId, Set<String> ambiguous) {
        if (ambiguous.contains(state.id)) return;
        if (byId.putIfAbsent(state.id, state) != null) {
            ambiguous.add(state.id);
            byId.remove(state.id);
        }
    }

    private static List<Conflict> introducedConflicts(List<Snapshot> before, Map<KeyBinding, Change> staged) {
        if (staged.isEmpty()) return Collections.emptyList();

        int size = before.size();
        Change[] changesByIndex = new Change[size];
        int[] nextChanged = new int[size + 1];
        nextChanged[size] = size;
        for (int index = size - 1; index >= 0; index--) {
            Change change = staged.get(before.get(index).binding);
            changesByIndex[index] = change;
            nextChanged[index] = change == null ? nextChanged[index + 1] : index;
        }

        List<Conflict> conflicts = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            Snapshot first = before.get(i);
            Change firstChange = changesByIndex[i];
            boolean firstChanged = firstChange != null;
            int firstCode = firstChanged ? firstChange.nextCode : first.code;
            KeyModifier firstModifier = firstChanged ? firstChange.nextModifier : first.modifier;
            // Skip pairs of unchanged bindings while retaining their original registry order.
            for (int j = firstChanged ? i + 1 : nextChanged[i + 1];
                    j < size; j = firstChanged ? j + 1 : nextChanged[j + 1]) {
                Snapshot second = before.get(j);
                Change secondChange = changesByIndex[j];
                int secondCode = secondChange == null ? second.code : secondChange.nextCode;
                KeyModifier secondModifier = secondChange == null ? second.modifier : secondChange.nextModifier;
                if (conflict(first.context, firstCode, firstModifier, second.context, secondCode, secondModifier)
                        && !conflict(first.context, first.code, first.modifier, second.context, second.code, second.modifier)) {
                    conflicts.add(new Conflict(first.binding, second.binding));
                }
            }
        }
        return conflicts;
    }

    public boolean applyProfile(BindingProfilePlan plan) {
        if (plan.editor != this) return false;
        List<KeyBinding> all = registeredBindings();
        if (all.size() != plan.before.size()) return false;
        for (int i = 0; i < all.size(); i++) {
            if (!plan.before.get(i).matches(all.get(i))) return false;
        }
        if (!plan.changes.isEmpty()) {
            commit(plan.changes, true, true);
            lastChanges = plan.changes;
            lastEditIsProfile = true;
        }
        return true;
    }

    /** Forge 1.12 registers every KeyBinding at construction. Evaluate the proposed values
     * directly so opening or cancelling a preview cannot alter global lookup or dispatch order. */
    public List<KeyBinding> conflictsFor(KeyBinding binding, int keyCode, KeyModifier modifier) {
        requireRegistered(binding);
        KeyModifier effective = effectiveModifier(keyCode, modifier);
        if (keyCode == 0) return Collections.emptyList();
        List<KeyBinding> affected = new ArrayList<>();
        IKeyConflictContext context = binding.getKeyConflictContext();
        for (KeyBinding other : registeredBindings()) {
            if (other != binding && conflict(context, keyCode, effective,
                    other.getKeyConflictContext(), other.getKeyCode(), other.getKeyModifier())) {
                affected.add(other);
            }
        }
        return affected;
    }

    public boolean canUndo() {
        if (lastChanges.isEmpty()) return false;
        for (Change change : lastChanges) {
            if (change.binding.getKeyCode() != change.nextCode || change.binding.getKeyModifier() != change.nextModifier
                    || !registered(change.binding)) return false;
        }
        return true;
    }

    public boolean undo() {
        if (!canUndo()) { lastChanges = Collections.emptyList(); return false; }
        commit(lastChanges, false, lastEditIsProfile);
        lastChanges = Collections.emptyList();
        return true;
    }

    public void clear(KeyBinding binding) {
        bind(binding, 0, KeyModifier.NONE);
    }

    public void reset(KeyBinding binding) {
        requireRegistered(binding);
        bind(binding, binding.getKeyCodeDefault(), binding.getKeyModifierDefault());
    }

    public void resetAll() {
        List<Change> changes = new ArrayList<>();
        for (KeyBinding binding : registeredBindings()) {
            Snapshot before = new Snapshot(binding);
            int keyCode = binding.getKeyCodeDefault();
            KeyModifier modifier = effectiveModifier(keyCode, binding.getKeyModifierDefault());
            if (before.code != keyCode || before.modifier != modifier) {
                changes.add(new Change(before, keyCode, modifier));
            }
        }
        if (!changes.isEmpty()) {
            commit(changes, true, false);
            lastChanges = Collections.emptyList();
        }
    }

    private static boolean conflict(IKeyConflictContext first, int firstCode, KeyModifier firstModifier,
                                    IKeyConflictContext second, int secondCode, KeyModifier secondModifier) {
        if (firstCode == 0 || secondCode == 0 || !first.conflicts(second) && !second.conflicts(first)) return false;
        boolean bareInGame = (firstModifier == KeyModifier.NONE || secondModifier == KeyModifier.NONE)
                && (first.conflicts(KeyConflictContext.IN_GAME) || second.conflicts(KeyConflictContext.IN_GAME));
        return firstModifier.matches(secondCode) || secondModifier.matches(firstCode)
                || firstCode == secondCode && (firstModifier == secondModifier || bareInGame);
    }

    private static KeyModifier effectiveModifier(int keyCode, KeyModifier modifier) {
        if (keyCode < -100 || keyCode > 255) throw new IllegalArgumentException("Unsupported key code: " + keyCode);
        return normalizeModifier(keyCode, Objects.requireNonNull(modifier, "modifier"));
    }

    private static KeyModifier normalizeModifier(int keyCode, KeyModifier modifier) {
        return keyCode == 0 || modifier.matches(keyCode) ? KeyModifier.NONE : modifier;
    }

    private void commit(List<Change> changes, boolean forward, boolean profile) {
        try {
            writeChanges(changes, forward);
            KeyBinding.resetKeyBindingArrayAndHash();
            if (profile && optionsFile != null) BindingProfileOptions.save(optionsFile, save, changes, forward);
            else save.run();
        } catch (IOException | RuntimeException failure) {
            writeChanges(changes, !forward);
            KeyBinding.resetKeyBindingArrayAndHash();
            if (failure instanceof IOException) throw new UncheckedIOException((IOException) failure);
            throw (RuntimeException) failure;
        }
    }

    private static void writeChanges(List<Change> changes, boolean forward) {
        for (Change change : changes) {
            change.binding.setKeyModifierAndCode(forward ? change.nextModifier : change.previousModifier,
                    forward ? change.nextCode : change.previousCode);
        }
    }

    private List<KeyBinding> registeredBindings() {
        List<KeyBinding> all = new ArrayList<>();
        Set<KeyBinding> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (KeyBinding binding : runtimeBindings.get()) {
            if (binding != null && seen.add(binding)) all.add(binding);
        }
        return all;
    }

    private boolean registered(KeyBinding binding) {
        if (binding != null) {
            for (KeyBinding registered : runtimeBindings.get()) {
                if (registered == binding) {
                    return true;
                }
            }
        }
        return false;
    }

    private void requireRegistered(KeyBinding binding) {
        if (!registered(binding)) throw new IllegalArgumentException("Binding is not in the runtime controls registry");
    }
}
