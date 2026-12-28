package dev.rlcraftceaddons.ceqol.client.tools;

import java.io.IOException;
import net.minecraft.item.ItemStack;

/** Batch shortcut presses only. Hold IDs, never stacks, and publish only after a verified write. */
final class DropEdits {
    private ToolSettings original;
    private DropOptions edits;
    private int age,idle,count;

    DropOptions preview() { return edits==null?ToolSettings.live.drops:edits; }
    boolean add(ItemStack stack) { return change(stack,false); }
    boolean change(ItemStack stack,boolean remove) {
        ToolSettings current=ToolSettings.live;
        DropOptions draft=edits;
        if(draft==null) {
            draft=new DropOptions();
            draft.copyFrom(current.drops);
        }
        if(!DropShortcut.edit(draft,stack,remove)) return false;
        if(edits==null) {
            original=current;
            edits=draft;
            age=0;
        }
        count++;
        idle=0;
        return true;
    }

    boolean pending() { return edits!=null; }
    boolean due() { return pending() && (++age>=20 || ++idle>=6); }

    int flush() throws IOException {
        if(!pending()) return 0;
        try {
            boolean changed=!original.drops.same(edits);
            ToolSettings.saveDrops(original,edits);
            if(changed) dev.rlcraftceaddons.ceqol.client.NavigationState.changed("DROP_HIGHLIGHT");
            return count;
        } finally {
            count=0;
            original=null;
            edits=null;
        }
    }
}
