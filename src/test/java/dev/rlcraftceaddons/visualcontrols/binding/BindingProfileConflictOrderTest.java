package dev.rlcraftceaddons.visualcontrols.binding;

import dev.rlcraftceaddons.visualcontrols.binding.BindingProfilePlan.Change;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfilePlan.Conflict;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfilePlan.Snapshot;
import java.lang.reflect.Method;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import org.junit.Test;
import org.lwjgl.input.Keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public final class BindingProfileConflictOrderTest {
    @Test
    public void matchesAllPairsInRegistryOrderForSparseAndDenseEdits() {
        int[] codes = {0, 20, 21, 22, -100, -99, Keyboard.KEY_LCONTROL, Keyboard.KEY_RCONTROL,
                Keyboard.KEY_LSHIFT, Keyboard.KEY_RSHIFT, Keyboard.KEY_LMENU, Keyboard.KEY_RMENU, 300};
        KeyModifier[] modifiers = KeyModifier.values();
        IKeyConflictContext asymmetric = new IKeyConflictContext() {
            @Override public boolean isActive() { return true; }
            @Override public boolean conflicts(IKeyConflictContext other) { return other == KeyConflictContext.GUI; }
        };
        IKeyConflictContext[] contexts = {KeyConflictContext.IN_GAME, KeyConflictContext.GUI,
                KeyConflictContext.UNIVERSAL, asymmetric};
        Random random = new Random(3435);
        KeyBinding[] bindings = new KeyBinding[52];
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < 48; i++) {
            bindings[i] = new KeyBinding("oracle." + i, contexts[i % contexts.length], modifiers[random.nextInt(modifiers.length)],
                    codes[random.nextInt(codes.length)], "test.profile");
            indices.add(i);
        }
        bindings[48] = bindings[3];
        bindings[49] = null;
        bindings[50] = new KeyBinding("oracle.duplicate", KeyConflictContext.IN_GAME, KeyModifier.NONE, 20, "test.profile");
        bindings[51] = new KeyBinding("oracle.duplicate", KeyConflictContext.GUI, KeyModifier.NONE, 21, "test.profile");
        BindingEditor editor = new BindingEditor(bindings, () -> fail("preview must not save"));

        boolean sawConflict = false;
        for (int count : new int[]{0, 1, 6, 48}) {
            for (int trial = 0; trial < 24; trial++) {
                Collections.shuffle(indices, random);
                Map<String, BindingProfile.Value> assignments = new LinkedHashMap<>();
                for (int i = 0; i < count; i++) {
                    KeyBinding binding = bindings[indices.get(i)];
                    assignments.put(binding.getKeyDescription(), new BindingProfile.Value(
                            codes[random.nextInt(codes.length)], modifiers[random.nextInt(modifiers.length)]));
                }
                assignments.put("oracle.missing", new BindingProfile.Value(20, KeyModifier.NONE));
                assignments.put("oracle.duplicate", new BindingProfile.Value(20, KeyModifier.NONE));
                BindingProfilePlan plan = editor.previewProfile(new BindingProfile("Oracle", assignments));
                List<Conflict> expected = legacyPairs(plan);
                assertEquals(Collections.singletonList("oracle.missing"), plan.missing);
                assertEquals(Collections.singletonList("oracle.duplicate"), plan.ambiguous);
                assertEquals(expected.size(), plan.conflicts.size());
                for (int pair = 0; pair < expected.size(); pair++) {
                    assertSame(expected.get(pair).first, plan.conflicts.get(pair).first);
                    assertSame(expected.get(pair).second, plan.conflicts.get(pair).second);
                }
                sawConflict |= !expected.isEmpty();
            }
        }
        assertTrue(sawConflict);
    }

    @Test
    public void limitsSnapshotReadsForUnchangedAndSparsePreviews() throws Exception {
        List<Snapshot> states = new ArrayList<>();
        for (int i = 0; i < 256; i++) {
            states.add(new Snapshot(new KeyBinding("oracle.sparse." + i, KeyConflictContext.IN_GAME,
                    KeyModifier.NONE, 20 + i % 5, "test.profile")));
        }
        int[] reads = {0};
        List<Snapshot> counted = new AbstractList<Snapshot>() {
            @Override public Snapshot get(int index) { reads[0]++; return states.get(index); }
            @Override public int size() { return states.size(); }
        };
        Method conflicts = BindingEditor.class.getDeclaredMethod("introducedConflicts", List.class, Map.class);
        conflicts.setAccessible(true);
        conflicts.invoke(null, counted, Collections.emptyMap());
        assertEquals("unchanged preview should skip pair traversal", 0, reads[0]);

        Snapshot changed = states.get(127);
        conflicts.invoke(null, counted, Collections.singletonMap(changed.binding, new Change(changed, 22, KeyModifier.CONTROL)));
        assertTrue("one edit should read a linear number of snapshots: " + reads[0], reads[0] <= states.size() * 3);
    }

    private static List<Conflict> legacyPairs(BindingProfilePlan plan) {
        Map<KeyBinding, Change> changes = new IdentityHashMap<>();
        for (Change change : plan.changes) changes.put(change.binding, change);
        List<Conflict> conflicts = new ArrayList<>();
        for (int i = 0; i < plan.before.size(); i++) {
            Snapshot first = plan.before.get(i);
            Change firstChange = changes.get(first.binding);
            for (int j = i + 1; j < plan.before.size(); j++) {
                Snapshot second = plan.before.get(j);
                Change secondChange = changes.get(second.binding);
                if (firstChange == null && secondChange == null) continue;
                if (legacyConflict(first.context, firstChange == null ? first.code : firstChange.nextCode,
                        firstChange == null ? first.modifier : firstChange.nextModifier,
                        second.context, secondChange == null ? second.code : secondChange.nextCode,
                        secondChange == null ? second.modifier : secondChange.nextModifier)
                        && !legacyConflict(first.context, first.code, first.modifier, second.context, second.code, second.modifier)) {
                    conflicts.add(new Conflict(first.binding, second.binding));
                }
            }
        }
        return conflicts;
    }

    private static boolean legacyConflict(IKeyConflictContext first, int firstCode, KeyModifier firstModifier,
            IKeyConflictContext second, int secondCode, KeyModifier secondModifier) {
        if (firstCode == 0 || secondCode == 0 || !first.conflicts(second) && !second.conflicts(first)) return false;
        boolean bareInGame = (firstModifier == KeyModifier.NONE || secondModifier == KeyModifier.NONE)
                && (first.conflicts(KeyConflictContext.IN_GAME) || second.conflicts(KeyConflictContext.IN_GAME));
        return firstModifier.matches(secondCode) || secondModifier.matches(firstCode)
                || firstCode == secondCode && (firstModifier == secondModifier || bareInGame);
    }
}
