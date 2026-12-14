package dev.rlcraftceaddons.visualcontrols.binding;

import com.northwestwind.forgeautofish.keybind.KeyBinds;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import org.junit.Test;

import static org.junit.Assert.*;

public class BindingProfilePlanTest {
    @Test public void editsApplyOnlyToTheDraftAndRecheckAllConflicts() {
        KeyBinding imported = key("resolve.imported", 30);
        KeyBinding jump = key("resolve.jump", 31);
        KeyBinding other = key("resolve.other", 32);
        BindingEditor editor = new BindingEditor(new KeyBinding[]{imported, jump, other},
                () -> fail("editing a draft must not save"));
        BindingProfile original = profile("resolve.imported", 31, "missing.mod.key", 33);
        BindingProfilePlan conflict = editor.previewProfile(original);
        assertEquals(1, conflict.conflicts.size());
        assertEquals("resolve.imported", conflict.changes.get(0).id);
        BindingProfile skipped = original.withBinding(conflict.changes.get(0).id, null);
        assertTrue(editor.previewProfile(skipped).changes.isEmpty());
        BindingProfile remapped = original.withBinding("resolve.imported", new BindingProfile.Value(32, KeyModifier.NONE));
        BindingProfilePlan newConflict = editor.previewProfile(remapped);
        assertEquals(1, newConflict.conflicts.size());
        assertSame(other, newConflict.conflicts.get(0).second);
        assertEquals(Arrays.asList("missing.mod.key"), newConflict.missing);
        assertEquals(31, original.bindings().get("resolve.imported").keyCode());
        assertEquals(30, imported.getKeyCode());
    }

    @Test public void appliesSwapAsOneEditAndUndoKeepsUnrelatedBindings() {
        KeyBinding left = key("swap.left", 30);
        KeyBinding right = key("swap.right", 31);
        KeyBinding unrelated = key("swap.unrelated", 32);
        AtomicInteger saves = new AtomicInteger();
        BindingEditor editor = new BindingEditor(new KeyBinding[]{left, right, unrelated}, saves::incrementAndGet);
        BindingProfilePlan plan = editor.previewProfile(profile("swap.left", 31, "swap.right", 30));
        assertEquals(2, plan.changes.size());
        assertEquals(30, plan.changes.get(0).previousCode);
        assertEquals(31, plan.changes.get(0).nextCode);
        assertTrue(plan.conflicts.isEmpty());
        assertEquals(30, left.getKeyCode());
        assertEquals(31, right.getKeyCode());
        assertEquals(0, saves.get());

        assertTrue(editor.applyProfile(plan));
        assertEquals(31, left.getKeyCode());
        assertEquals(30, right.getKeyCode());
        assertEquals(1, saves.get());
        unrelated.setKeyModifierAndCode(KeyModifier.SHIFT, 33);
        assertTrue(editor.undo());
        assertEquals(2, saves.get());
        assertEquals(30, left.getKeyCode());
        assertEquals(31, right.getKeyCode());
        assertEquals(33, unrelated.getKeyCode());
        assertEquals(KeyModifier.SHIFT, unrelated.getKeyModifier());
    }

    @Test public void reportsNewConflictsWithUntouchedKeysButOmitsExistingPairs() {
        KeyBinding target = key("conflicts.target", 29);
        KeyBinding existing = key("conflicts.existing", 29);
        KeyBinding untouched = key("conflicts.untouched", 20);
        KeyBinding menu = key("conflicts.menu", 20);
        menu.setKeyConflictContext(KeyConflictContext.GUI);
        Map<String, BindingProfile.Value> values = new LinkedHashMap<>();
        values.put(target.getKeyDescription(), new BindingProfile.Value(20, KeyModifier.CONTROL));
        values.put("profile.not.installed", new BindingProfile.Value(50, KeyModifier.NONE));
        BindingEditor editor = new BindingEditor(new KeyBinding[]{target, existing, untouched, menu},
                () -> fail("preview must not save"));
        BindingProfilePlan plan = editor.previewProfile(new BindingProfile("Preview", values));

        assertEquals(Arrays.asList("profile.not.installed"), plan.missing);
        assertEquals(1, plan.conflicts.size());
        assertSame(target, plan.conflicts.get(0).first);
        assertSame(untouched, plan.conflicts.get(0).second);
        assertEquals(KeyModifier.CONTROL, plan.changes.get(0).nextModifier);
    }

    @Test public void staleChangesOrRegistryReplacementRequireNewConfirmation() {
        KeyBinding target = key("stale.target", 30);
        KeyBinding other = key("stale.other", 32);
        AtomicReference<KeyBinding[]> registry = new AtomicReference<>(new KeyBinding[]{target, other});
        AtomicInteger saves = new AtomicInteger();
        BindingEditor editor = new BindingEditor(registry::get, saves::incrementAndGet);
        BindingProfile requested = profile("stale.target", 31);
        BindingProfilePlan plan = editor.previewProfile(requested);
        other.setKeyModifierAndCode(KeyModifier.SHIFT, 34);
        assertFalse(editor.applyProfile(plan));

        plan = editor.previewProfile(requested);
        registry.set(new KeyBinding[]{target, key("stale.other", 34)});
        assertFalse(editor.applyProfile(plan));
        assertEquals(30, target.getKeyCode());
        assertEquals(0, saves.get());
    }

    @Test public void skipsAmbiguousRuntimeIdsAndKeepsVanillaCharacterCodes() {
        KeyBinding duplicate = key("capture.ambiguous", 30);
        KeyBinding otherDuplicate = key("capture.ambiguous", 31);
        int chineseCharacter = '\u4E2D' + 256;
        KeyBinding literal = key("capture.character", chineseCharacter);
        BindingEditor editor = new BindingEditor(new KeyBinding[]{duplicate, otherDuplicate, literal, literal},
                () -> fail("capture must not save"));
        BindingProfile captured = editor.captureProfile("Current");
        assertEquals(2, editor.countUnexportableBindings());
        assertEquals(1, captured.bindings().size());
        assertEquals(chineseCharacter, captured.bindings().get("capture.character").keyCode());

        BindingProfilePlan plan = editor.previewProfile(profile("capture.ambiguous", 32));
        assertEquals(Arrays.asList("capture.ambiguous"), plan.ambiguous);
        assertTrue(plan.missing.isEmpty());
        assertTrue(plan.changes.isEmpty());
        assertTrue(editor.applyProfile(plan));
    }

    @Test public void singleChangedMemberInvalidatesWholeBatchUndo() {
        KeyBinding first = key("undo.first", 30);
        KeyBinding second = key("undo.second", 31);
        AtomicInteger saves = new AtomicInteger();
        BindingEditor editor = new BindingEditor(new KeyBinding[]{first, second}, saves::incrementAndGet);
        assertTrue(editor.applyProfile(editor.previewProfile(profile("undo.first", 32, "undo.second", 33))));
        first.setKeyModifierAndCode(KeyModifier.CONTROL, 32);
        assertFalse(editor.undo());
        assertEquals(1, saves.get());
        assertEquals(33, second.getKeyCode());
        assertEquals(KeyModifier.CONTROL, first.getKeyModifier());
    }

    @Test public void autoFishMatchesAcrossTranslatedRuntimeDescriptions() {
        KeyBinding original = KeyBinds.autofish;
        try {
            KeyBinds.autofish = key("Switch fishing", 30);
            BindingEditor source = new BindingEditor(new KeyBinding[]{KeyBinds.autofish}, () -> fail("capture saved"));
            BindingProfile captured = source.captureProfile("Fishing");
            assertTrue(captured.bindings().containsKey("key.forgeautofish.autofish"));

            KeyBinds.autofish = key("切换钓鱼", 31);
            BindingEditor target = new BindingEditor(new KeyBinding[]{KeyBinds.autofish}, () -> {});
            BindingProfilePlan plan = target.previewProfile(captured);
            assertTrue(plan.missing.isEmpty());
            assertTrue(target.applyProfile(plan));
            assertEquals(30, KeyBinds.autofish.getKeyCode());
        } finally {
            KeyBinds.autofish = original;
        }
    }

    private static KeyBinding key(String id, int code) {
        return new KeyBinding(id, KeyConflictContext.IN_GAME, KeyModifier.NONE, code, "test.profile");
    }

    private static BindingProfile profile(Object... assignments) {
        Map<String, BindingProfile.Value> values = new LinkedHashMap<>();
        for (int i = 0; i < assignments.length; i += 2) {
            values.put((String) assignments[i], new BindingProfile.Value((Integer) assignments[i + 1], KeyModifier.NONE));
        }
        return new BindingProfile("Example", values);
    }
}
