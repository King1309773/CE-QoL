package dev.rlcraftceaddons.visualcontrols.binding;

import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyBindingMap;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import org.junit.Test;

import static org.junit.Assert.*;

public class BindingEditorTest {
    private static final AtomicInteger IDS = new AtomicInteger();

    @Test public void previewUsesForgeContextAndModifierRulesWithoutSavingOrRegisteringKeys() {
        KeyBinding target = key(19, KeyModifier.NONE);
        KeyBinding game = key(20, KeyModifier.NONE);
        KeyBinding control = key(29, KeyModifier.NONE);
        KeyBinding gui = new KeyBinding("test.editor.gui", KeyConflictContext.GUI, KeyModifier.CONTROL, 20, "category");
        AtomicInteger saves = new AtomicInteger();
        BindingEditor editor = new BindingEditor(new KeyBinding[]{target, game, control, gui, null, game}, saves::incrementAndGet);
        assertEquals(java.util.Arrays.asList(game, control), editor.conflictsFor(target, 20, KeyModifier.CONTROL));
        assertEquals(19, target.getKeyCode());
        assertEquals(KeyModifier.NONE, target.getKeyModifier());
        assertEquals(1, new KeyBindingMap().lookupAll(19).stream().filter(k -> k == target).count());
        assertFalse(new KeyBindingMap().lookupAll(20).contains(target));
        assertEquals(0, saves.get());
        assertFalse(editor.canUndo());
    }

    @Test public void previewMatchesBothDirectionsOfThePatchedForgePredicate() {
        KeyBinding target = key(19, KeyModifier.NONE);
        KeyBinding other = key(20, KeyModifier.NONE);
        BindingEditor editor = new BindingEditor(new KeyBinding[]{target, other}, () -> fail("preview saved"));
        for (KeyConflictContext a : KeyConflictContext.values()) for (KeyConflictContext b : KeyConflictContext.values()) {
            target.setKeyConflictContext(a);
            other.setKeyConflictContext(b);
            for (int proposed : new int[]{20, 29, -99, 0}) for (int occupied : new int[]{20, 29, -99, 0}) {
                for (KeyModifier first : KeyModifier.values()) for (KeyModifier second : KeyModifier.values()) {
                    other.setKeyModifierAndCode(second, occupied);
                    boolean predicted = editor.conflictsFor(target, proposed, first).contains(other);
                    target.setKeyModifierAndCode(proposed == 0 ? KeyModifier.NONE : first, proposed);
                    boolean actual = proposed != 0 && occupied != 0 && (target.conflicts(other) || other.conflicts(target)
                        || target.hasKeyCodeModifierConflict(other) || other.hasKeyCodeModifierConflict(target));
                    assertEquals(actual, predicted);
                    target.setKeyModifierAndCode(KeyModifier.NONE, 19);
                }
            }
        }
    }

    @Test public void undoRestoresOneEditAndPreservesUnrelatedChanges() {
        KeyBinding target = key(19, KeyModifier.CONTROL);
        KeyBinding other = key(20, KeyModifier.NONE);
        AtomicInteger saves = new AtomicInteger();
        BindingEditor editor = new BindingEditor(new KeyBinding[]{target, other}, saves::incrementAndGet);
        editor.bind(target, -99, KeyModifier.ALT);
        editor.bind(target, -99, KeyModifier.ALT);
        other.setKeyModifierAndCode(KeyModifier.SHIFT, 21);
        assertTrue(editor.canUndo());
        assertTrue(editor.undo());
        assertFalse(editor.undo());
        assertEquals(19, target.getKeyCode());
        assertEquals(KeyModifier.CONTROL, target.getKeyModifier());
        assertEquals(21, other.getKeyCode());
        assertEquals(KeyModifier.SHIFT, other.getKeyModifier());
        assertEquals(2, saves.get());
    }

    @Test public void undoDoesNotOverwriteALaterModifierEditOrReplacedBinding() {
        KeyBinding target = key(19, KeyModifier.NONE);
        KeyBinding[] bindings = {target};
        AtomicInteger saves = new AtomicInteger();
        BindingEditor editor = new BindingEditor(bindings, saves::incrementAndGet);
        editor.bind(target, 20, KeyModifier.SHIFT);
        target.setKeyModifierAndCode(KeyModifier.CONTROL, 20);
        assertFalse(editor.undo());
        assertEquals(KeyModifier.CONTROL, target.getKeyModifier());
        editor.bind(target, 21, KeyModifier.ALT);
        bindings[0] = key(21, KeyModifier.ALT);
        assertFalse(editor.undo());
        assertEquals(2, saves.get());
        assertEquals(21, bindings[0].getKeyCode());
    }

    @Test
    public void bindingUpdatesModifierAndRebuildsGlobalMappingBeforeSaving() {
        KeyBinding binding = key(19, KeyModifier.NONE);
        AtomicInteger saves = new AtomicInteger();
        BindingEditor editor = new BindingEditor(new KeyBinding[] {binding}, () -> {
            assertEquals(KeyModifier.CONTROL, binding.getKeyModifier());
            assertFalse(new KeyBindingMap().lookupAll(19).contains(binding));
            assertEquals(1, new KeyBindingMap().lookupAll(20).stream().filter(value -> value == binding).count());
            saves.incrementAndGet();
        });
        editor.bind(binding, 20, KeyModifier.CONTROL);
        assertEquals(20, binding.getKeyCode());
        assertEquals(KeyModifier.CONTROL, binding.getKeyModifier());
        assertEquals(1, saves.get());
        editor.bind(binding, 20, KeyModifier.CONTROL);
        assertEquals(1, saves.get());
    }

    @Test
    public void clearRemovesModifierAndSavesOnlyForAChange() {
        KeyBinding binding = key(19, KeyModifier.CONTROL);
        AtomicInteger saves = new AtomicInteger();
        BindingEditor editor = new BindingEditor(new KeyBinding[] {binding}, saves::incrementAndGet);
        editor.clear(binding);
        assertEquals(0, binding.getKeyCode());
        assertEquals(KeyModifier.NONE, binding.getKeyModifier());
        assertEquals(1, saves.get());
        editor.clear(binding);
        assertEquals(1, saves.get());
    }

    @Test
    public void resetRestoresTheDefaultCodeAndDefaultModifier() {
        KeyBinding binding = key(19, KeyModifier.CONTROL);
        binding.setKeyModifierAndCode(KeyModifier.SHIFT, -99);
        AtomicInteger saves = new AtomicInteger();
        BindingEditor editor = new BindingEditor(new KeyBinding[] {binding}, saves::incrementAndGet);
        editor.reset(binding);
        assertEquals(19, binding.getKeyCode());
        assertEquals(KeyModifier.CONTROL, binding.getKeyModifier());
        assertEquals(1, saves.get());
        editor.reset(binding);
        assertEquals(1, saves.get());
    }

    @Test
    public void resetAllSavesOnceAcrossAllRegisteredBindings() {
        KeyBinding first = key(19, KeyModifier.CONTROL);
        KeyBinding second = key(20, KeyModifier.SHIFT);
        KeyBinding unchanged = key(-100, KeyModifier.NONE);
        first.setKeyModifierAndCode(KeyModifier.NONE, 21);
        second.setKeyModifierAndCode(KeyModifier.ALT, 22);
        AtomicInteger saves = new AtomicInteger();
        BindingEditor editor = new BindingEditor(new KeyBinding[] {first, second, unchanged, first, null}, saves::incrementAndGet);
        editor.resetAll();
        assertEquals(19, first.getKeyCode());
        assertEquals(KeyModifier.CONTROL, first.getKeyModifier());
        assertEquals(20, second.getKeyCode());
        assertEquals(KeyModifier.SHIFT, second.getKeyModifier());
        assertEquals(-100, unchanged.getKeyCode());
        assertEquals(1, saves.get());
        editor.resetAll();
        assertEquals(1, saves.get());
    }

    @Test
    public void acceptsExtendedMouseButtonsAndTheEntireLwjglKeyRange() {
        KeyBinding binding = key(19, KeyModifier.NONE);
        AtomicInteger saves = new AtomicInteger();
        BindingEditor editor = new BindingEditor(new KeyBinding[] {binding}, saves::incrementAndGet);
        for (int code : new int[] {-100, -85, -1, 255}) {
            editor.bind(binding, code, KeyModifier.NONE);
            assertEquals(code, binding.getKeyCode());
        }
        assertEquals(4, saves.get());
    }

    @Test
    public void rejectsInvalidCodesWithoutMutationOrSave() {
        KeyBinding binding = key(19, KeyModifier.NONE);
        AtomicInteger saves = new AtomicInteger();
        BindingEditor editor = new BindingEditor(new KeyBinding[] {binding}, saves::incrementAndGet);
        for (int code : new int[] {-101, 256, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            try {
                editor.bind(binding, code, KeyModifier.NONE);
                fail("Expected invalid key code to be rejected: " + code);
            } catch (IllegalArgumentException expected) { }
        }
        assertEquals(19, binding.getKeyCode());
        assertEquals(0, saves.get());
    }

    @Test
    public void rejectsBindingsOutsideTheRuntimeArray() {
        KeyBinding registered = key(19, KeyModifier.NONE);
        KeyBinding foreign = key(20, KeyModifier.NONE);
        AtomicInteger saves = new AtomicInteger();
        BindingEditor editor = new BindingEditor(new KeyBinding[] {registered}, saves::incrementAndGet);
        try {
            editor.bind(foreign, 21, KeyModifier.SHIFT);
            fail("Expected foreign binding to be rejected");
        } catch (IllegalArgumentException expected) { }
        try {
            editor.clear(foreign);
            fail("Expected foreign binding to be rejected");
        } catch (IllegalArgumentException expected) { }
        try {
            editor.reset(foreign);
            fail("Expected foreign binding to be rejected");
        } catch (IllegalArgumentException expected) { }
        assertEquals(20, foreign.getKeyCode());
        assertEquals(0, saves.get());
    }

    @Test
    public void normalizesModifierKeysUsingForgeBeforeCheckingForChanges() {
        KeyBinding binding = key(29, KeyModifier.NONE);
        AtomicInteger saves = new AtomicInteger();
        BindingEditor editor = new BindingEditor(new KeyBinding[] {binding}, saves::incrementAndGet);
        editor.bind(binding, 29, KeyModifier.CONTROL);
        assertEquals(KeyModifier.NONE, binding.getKeyModifier());
        assertEquals(0, saves.get());
        editor.bind(binding, 0, KeyModifier.CONTROL);
        assertEquals(0, binding.getKeyCode());
        assertEquals(KeyModifier.NONE, binding.getKeyModifier());
        assertEquals(1, saves.get());
    }

    private static KeyBinding key(int code, KeyModifier modifier) {
        return new KeyBinding("test.editor." + IDS.incrementAndGet(), KeyConflictContext.IN_GAME, modifier, code, "test.category");
    }
}
