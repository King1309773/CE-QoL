package dev.rlcraftceaddons.visualcontrols.binding;

import com.northwestwind.forgeautofish.keybind.KeyBinds;
import java.util.*;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.IKeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.input.Keyboard;

/** Snapshot for CE QoL menus. Never register a temporary KeyBinding to test a candidate. */
public final class ShortcutCheck {
    private static final int[] CANDIDATES = { Keyboard.KEY_HOME, Keyboard.KEY_END, Keyboard.KEY_INSERT,
            Keyboard.KEY_LBRACKET, Keyboard.KEY_RBRACKET, Keyboard.KEY_SEMICOLON, Keyboard.KEY_APOSTROPHE,
            Keyboard.KEY_COMMA, Keyboard.KEY_PERIOD, Keyboard.KEY_MINUS, Keyboard.KEY_EQUALS,
            Keyboard.KEY_BACKSLASH, Keyboard.KEY_PRIOR, Keyboard.KEY_NEXT };

    public final KeyBinding binding;
    public final int originalCode, suggestion;
    public final KeyModifier modifier;
    public final List<KeyBinding> conflicts;
    private final IKeyConflictContext context;

    private ShortcutCheck(KeyBinding target, KeyBinding[] all, Set<Integer> used, BindingEditor editor) {
        binding = target;
        originalCode = target.getKeyCode();
        modifier = target.getKeyModifier();
        context = target.getKeyConflictContext();
        List<KeyBinding> hits = new ArrayList<>();
        if (originalCode != 0) {
            for (KeyBinding other : all) {
                if (other != target && other.getKeyCode() != 0 && BindingIndex.reportedConflict(target, other))
                    hits.add(other);
            }
        }
        conflicts = Collections.unmodifiableList(hits);
        int free = 0;
        if (!hits.isEmpty()) {
            for (int key : CANDIDATES) {
                if (!used.contains(key) && editor.conflictsFor(target, key, modifier).isEmpty()) {
                    free = key;
                    used.add(key);
                    break;
                }
            }
        }
        suggestion = free;
    }

    public static List<ShortcutCheck> scan(KeyBinding[] registry) {
        List<KeyBinding> keys = new ArrayList<>();
        Set<KeyBinding> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<Integer> used = new HashSet<>();
        for (KeyBinding key : registry) {
            if (key != null && seen.add(key)) {
                keys.add(key);
                used.add(key.getKeyCode());
            }
        }
        KeyBinding[] all = keys.toArray(new KeyBinding[0]);
        BindingEditor preview = new BindingEditor(all, () -> {});
        List<ShortcutCheck> result = new ArrayList<>();
        for (KeyBinding key : keys) {
            if (owned(key)) result.add(new ShortcutCheck(key, all, used, preview));
        }
        result.sort(Comparator.comparing(row -> row.conflicts.isEmpty()));
        return result;
    }

    private static boolean owned(KeyBinding key) {
        if (key == KeyBinds.autofish) return true; // AutoFish registers a translated description.
        switch (key.getKeyDescription()) {
            case "key.sdtemperaturehud.analysis":
            case "key.ceqol.mob_drops":
            case "key.ceqol.recent_mob_drops":
            case "ceqol.tools.key":
            case "ceqol.tools.drops.key":
            case "ceqol.tools.lock.key":
            case "ceqol.tools.PLAN":
            case "ceqol.tools.CAMERA":
            case "ceqol.tools.POINT":
                return true;
            default: return false;
        }
    }

    /** Reject a stale confirmation even if a newly registered key only shares the physical key. */
    public boolean apply(KeyBinding[] current, BindingEditor editor, int code, KeyModifier proposed,
                         List<KeyBinding> accepted, boolean recommended) {
        if (code == 0 || originalCode != binding.getKeyCode() || modifier != binding.getKeyModifier()
                || context != binding.getKeyConflictContext()) return false;
        if (recommended && (code != suggestion || proposed != modifier || !accepted.isEmpty())) return false;
        boolean registered = false, stillConflicts = false;
        for (KeyBinding other : current) {
            if (other == null) continue;
            if (recommended && other.getKeyCode() == suggestion) return false;
            if (other == binding) registered = true;
            else if (other.getKeyCode() != 0 && BindingIndex.reportedConflict(binding, other)) stillConflicts = true;
        }
        if (!registered || (recommended && !stillConflicts)
                || !editor.conflictsFor(binding, code, proposed).equals(accepted)) return false;
        editor.bind(binding, code, proposed);
        return true;
    }
}
