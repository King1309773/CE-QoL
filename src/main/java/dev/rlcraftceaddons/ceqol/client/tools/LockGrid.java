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

    // A normal shift-click routes filters and portable disks into equipment slots first.
    static boolean accessory(net.minecraft.inventory.Container box,ItemStack stack) {
        com.raoulvdberge.refinedstorage.api.network.grid.IGrid grid=
                ((com.raoulvdberge.refinedstorage.container.ContainerGrid)box).getGrid();
        if(stack.getItem() instanceof com.raoulvdberge.refinedstorage.item.ItemFilter) return true;
        if(grid instanceof com.raoulvdberge.refinedstorage.tile.grid.portable.IPortableGrid) {
            net.minecraftforge.items.IItemHandler disk=
                    ((com.raoulvdberge.refinedstorage.tile.grid.portable.IPortableGrid)grid).getDisk();
            return disk.insertItem(0,stack.copy(),true).getCount()<stack.getCount();
        }
        return false;
    }

    static boolean smart(IMessage msg) {
        if(!"MessageGridItemInsertInventory".equals(msg.getClass().getSimpleName())) return false;
        Minecraft mc=Minecraft.getMinecraft();
        if(!(mc.currentScreen instanceof GuiGrid) || mc.player==null) return true;
        GuiGrid gui=(GuiGrid)mc.currentScreen;
        if(!mc.player.inventory.getItemStack().isEmpty()) { if(ItemLocks.on(ToolSettings.Lock.NOTIFY)) ItemLocks.notice("emptyCursor"); return true; }
        if(!block(msg)) return false;
        try {
            if(gui.getGrid().isActive() && gui.getGrid().getGridType()!=com.raoulvdberge.refinedstorage.api.network.grid.GridType.FLUID
                    && gui.inventorySlots instanceof com.raoulvdberge.refinedstorage.container.ContainerGrid)
                LockActions.queue(gui.inventorySlots,mc.player,(boolean)field(msg,"hotbar"));
        } catch(ReflectiveOperationException | ClassCastException ignored) { ItemLocks.deny(true); }
        return true;
    }

    static boolean block(IMessage msg) {
        Minecraft mc=Minecraft.getMinecraft();
        if(!(mc.currentScreen instanceof GuiGrid) || mc.player==null) return false;
        GuiGrid grid=(GuiGrid)mc.currentScreen;
        InventoryPlayer inv=mc.player.inventory;
        try {
            switch(msg.getClass().getSimpleName()) {
                case "MessageGridItemInsertInventory":
                    if(ItemLocks.locked(inv.getItemStack())) return true;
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
