package dev.rlcraftceaddons.ceqol.client.tools;

import com.raoulvdberge.refinedstorage.gui.grid.GuiGrid;
import com.raoulvdberge.refinedstorage.gui.grid.stack.GridStackItem;
import com.raoulvdberge.refinedstorage.gui.grid.stack.IGridStack;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

/** Only reached from an RS item grid. Use the displayed, sorted view including its scroll offset. */
final class LockGrid {
    private static ItemStack item(IGridStack stack) {
        return stack instanceof GridStackItem ? ((GridStackItem)stack).getStack() : ItemStack.EMPTY;
    }

    static ItemStack hovered(GuiContainer gui) {
        GuiGrid grid=(GuiGrid)gui;
        if(grid.getView()==null || !grid.getGrid().isActive()) return ItemStack.EMPTY;
        int i=grid.getSlotNumber();
        List<IGridStack> stacks=grid.getView().getStacks();
        return i>=0 && i<stacks.size()?item(stacks.get(i)):ItemStack.EMPTY;
    }

    static void draw(GuiContainer gui) {
        GuiGrid grid=(GuiGrid)gui;
        if(grid.getView()==null || !grid.getGrid().isActive()) return;
        int first=grid.getCurrentOffset()*9;
        List<IGridStack> stacks=grid.getView().getStacks();
        int count=Math.min(grid.getVisibleRows()*9,stacks.size()-first);
        for(int i=0;i<count;i++) if(ItemLocks.locked(item(stacks.get(first+i))))
            ItemLocks.icon(8+i%9*18,19+i/9*18);
    }

    private static Object field(IMessage msg,String name) throws ReflectiveOperationException {
        java.lang.reflect.Field f=msg.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(msg);
    }

    static boolean block(IMessage msg) {
        Minecraft mc=Minecraft.getMinecraft();
        if(!(mc.currentScreen instanceof GuiGrid) || mc.player==null) return false;
        GuiGrid grid=(GuiGrid)mc.currentScreen;
        InventoryPlayer inv=mc.player.inventory;
        try {
            switch(msg.getClass().getSimpleName()) {
                case "MessageGridItemInsertInventory":
                    boolean hotbar=(boolean)field(msg,"hotbar");
                    for(int i=hotbar?0:9;i<(hotbar?9:36);i++)
                        if(ItemLocks.locked(inv.getStackInSlot(i))) return true;
                    return false;
                case "MessageGridItemInsertHeld":
                    return ItemLocks.locked(inv.getItemStack());
                case "MessageGridItemInventoryScroll":
                    return ItemLocks.locked(inv.getStackInSlot((int)field(msg,"slot")));
                case "MessageGridItemPull":
                    if(((int)field(msg,"flags") & 4)==0) return false;
                    return protectedEntry(grid,msg);
                case "MessageGridItemScroll":
                    return protectedEntry(grid,msg);
                default: return false;
            }
        } catch (ReflectiveOperationException | ClassCastException ex) {
            return true;
        }
    }

    private static boolean protectedEntry(GuiGrid grid,IMessage message) throws ReflectiveOperationException {
        UUID id=(UUID)field(message,"id");
        return grid.getView()==null || ItemLocks.locked(item(grid.getView().get(id)));
    }
}
