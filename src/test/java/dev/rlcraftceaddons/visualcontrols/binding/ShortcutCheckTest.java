package dev.rlcraftceaddons.visualcontrols.binding;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import org.junit.Test;
import org.lwjgl.input.Keyboard;
import static org.junit.Assert.*;

public class ShortcutCheckTest {
    private static KeyBinding key(String id,int code) {
        return new KeyBinding(id,KeyConflictContext.IN_GAME,KeyModifier.NONE,code,"tests");
    }
    private static boolean suggest(ShortcutCheck row,KeyBinding[] keys,BindingEditor editor) {
        return row.apply(keys,editor,row.suggestion,row.modifier,Collections.emptyList(),true);
    }

    @Test public void importantDropShortcutParticipatesInConflictCheck() {
        KeyBinding add=key("ceqol.tools.drops.key",38),other=key("test.second",38);
        List<ShortcutCheck> rows=ShortcutCheck.scan(new KeyBinding[]{add,other});
        assertEquals(1,rows.size());
        assertSame(add,rows.get(0).binding);
        assertFalse(rows.get(0).conflicts.isEmpty());
    }

    @Test public void tabConflictCountsOneActionAndProtectsOtherKeys() {
        KeyBinding tab=key("key.sdtemperaturehud.analysis",15), players=key("tmp.players",15),rs=key("tmp.search",15);
        KeyBinding[] keys={players,tab,null,rs,rs,tab,key("ceqol.tools.POINT",0)};
        AtomicInteger saves=new AtomicInteger();
        BindingEditor editor=new BindingEditor(keys,saves::incrementAndGet);
        List<ShortcutCheck> rows=ShortcutCheck.scan(keys);
        assertEquals(2,rows.size());
        ShortcutCheck first=rows.get(0);
        assertEquals(2,first.conflicts.size());
        assertEquals(Keyboard.KEY_HOME,first.suggestion);
        assertEquals(0,rows.get(1).suggestion);
        assertEquals(0,saves.get());
        assertTrue(suggest(first,keys,editor));
        assertEquals(1,saves.get());
        assertEquals(15,players.getKeyCode());
        assertEquals(15,rs.getKeyCode());
        assertTrue(ShortcutCheck.scan(keys).get(0).conflicts.isEmpty());
        assertTrue(editor.undo());
        assertEquals(15,tab.getKeyCode());
    }

    @Test public void noDuplicateSuggestionsAndStaleKeysRejected() {
        KeyBinding a=key("ceqol.tools.PLAN",15),b=key("ceqol.tools.CAMERA",15);
        KeyBinding busy=key("tmp.busy",Keyboard.KEY_HOME);
        KeyBinding[] keys={a,b,busy};
        BindingEditor editor=new BindingEditor(keys,()->fail("stale suggestion saved"));
        List<ShortcutCheck> rows=ShortcutCheck.scan(keys);
        assertNotEquals(Keyboard.KEY_HOME,rows.get(0).suggestion);
        assertNotEquals(rows.get(0).suggestion,rows.get(1).suggestion);
        busy.setKeyModifierAndCode(KeyModifier.NONE,rows.get(0).suggestion);
        assertFalse(suggest(rows.get(0),keys,editor));
        b.setKeyModifierAndCode(KeyModifier.NONE,0);
        assertFalse(suggest(rows.get(0),keys,editor));
        assertFalse(suggest(rows.get(1),keys,editor));
    }

    @Test public void mouseBindingsAndDisjointContexts() {
        KeyBinding a=key("key.ceqol.mob_drops",-97);
        KeyBinding gui=new KeyBinding("tmp.gui",KeyConflictContext.GUI,-97,"tests");
        assertTrue(ShortcutCheck.scan(new KeyBinding[]{a,gui}).get(0).conflicts.isEmpty());
        KeyBinding other=key("tmp.mouse",-97);
        KeyBinding[] keys={a,other,gui};
        ShortcutCheck row=ShortcutCheck.scan(keys).get(0);
        assertEquals(Collections.singletonList(other),row.conflicts);
        BindingEditor editor=new BindingEditor(keys,()->{});
        assertTrue(row.apply(keys,editor,-96,KeyModifier.CONTROL,Collections.emptyList(),false));
        assertEquals(KeyModifier.CONTROL,a.getKeyModifier());
        assertEquals(-96,a.getKeyCode());
        assertEquals(-97,other.getKeyCode());
    }

    @Test public void modifierConflictWithDifferentKeyAndNoFreeCandidate() {
        KeyBinding ctrl=key("tmp.ctrl",Keyboard.KEY_LCONTROL);
        KeyBinding a=new KeyBinding("ceqol.tools.key",KeyConflictContext.IN_GAME,KeyModifier.CONTROL,20,"tests");
        ShortcutCheck row=ShortcutCheck.scan(new KeyBinding[]{a,ctrl}).get(0);
        assertEquals(Collections.singletonList(ctrl),row.conflicts);
        assertEquals(0,row.suggestion);
    }

    @Test public void newConflictNeedsFreshConfirmation() {
        KeyBinding a=key("ceqol.tools.POINT",0),b=key("tmp.user",23);
        KeyBinding[] keys={a,b};
        ShortcutCheck row=ShortcutCheck.scan(keys).get(0);
        BindingEditor editor=new BindingEditor(keys,()->{});
        assertFalse(row.apply(keys,editor,23,KeyModifier.NONE,Collections.emptyList(),false));
        assertEquals(0,a.getKeyCode());
        assertTrue(row.apply(keys,editor,23,KeyModifier.NONE,Collections.singletonList(b),false));
        assertEquals(23,a.getKeyCode());
    }
}
