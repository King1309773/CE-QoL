package dev.rlcraftceaddons.ceqol.client.tools;

import java.io.IOException;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.*;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import static dev.rlcraftceaddons.ceqol.client.tools.ItemLocks.*;
import static dev.rlcraftceaddons.ceqol.client.tools.ToolSettings.Lock.*;

final class LockActions {
    private static final Map<Integer,String> warned=new HashMap<>();
    private static final Map<Integer,Integer> pending=new LinkedHashMap<>();
    private static final Map<Integer,ItemStack> expected=new HashMap<>();
    private static int window=-1,station=-1,anvil=-1,wait,delay;
    private static ItemStack before=ItemStack.EMPTY,output=ItemStack.EMPTY;

    static void reset() {
        pending.clear(); expected.clear(); warned.clear();
        window=station=anvil=-1; wait=delay=0; before=output=ItemStack.EMPTY;
    }

    static void queue(Container box,EntityPlayer player,boolean hotbar) {
        if(!pending.isEmpty() || player.openContainer!=box) return;
        window=box.windowId;
        for(Slot slot:box.inventorySlots) {
            int i=slot.getSlotIndex();
            if(slot.inventory!=player.inventory || i<(hotbar?0:9) || i>=(hotbar?9:36)) continue;
            ItemStack stack=slot.getStack();
            if(!stack.isEmpty() && !locked(stack) && slot.canTakeStack(player) && !LockGrid.accessory(box,stack)) {
                pending.put(i,slot.slotNumber);
                expected.put(i,stack.copy());
            }
        }
        if(on(NOTIFY)) notice("queued",pending.size());
    }

    private static void transfer(Minecraft mc,Container box) {
        if(pending.isEmpty()) return;
        EntityPlayer p=mc.player;
        if(window!=box.windowId || !on(NETWORK) || !on(SMART) || current()==null
                || !(mc.currentScreen instanceof net.minecraft.client.gui.inventory.GuiContainer)
                || ((net.minecraft.client.gui.inventory.GuiContainer)mc.currentScreen).inventorySlots!=box
                || !box.getClass().getName().startsWith("com.raoulvdberge.refinedstorage.container.ContainerGrid")
                || !p.inventory.getItemStack().isEmpty() || !p.isEntityAlive()) {
            pending.clear(); expected.clear(); return;
        }
        int i=pending.keySet().iterator().next();
        int n=pending.remove(i);
        ItemStack old=expected.remove(i);
        if(n<0 || n>=box.inventorySlots.size()) return;
        Slot slot=box.getSlot(n);
        if(slot.inventory==p.inventory && slot.getSlotIndex()==i && slot.canTakeStack(p)
                && ItemStack.areItemStacksEqual(old,slot.getStack()) && !locked(slot.getStack()) && !LockGrid.accessory(box,old))
            mc.playerController.windowClick(window,n,0,ClickType.QUICK_MOVE,p);
    }

    static void anvil(Container box,EntityPlayer p) {
        ItemStack input=at(box,0),result=at(box,2);
        if(locked(input) && !result.isEmpty() && input.getItem()==result.getItem()
                && !locked(result) && box.getSlot(2).canTakeStack(p)) {
            output=result.copy(); anvil=box.windowId; wait=40;
        }
    }

    private static void inherit(ItemStack stack) {
        if(locked(stack) || current()==null) return;
        try {
            current().protect(stack);
            if(on(NOTIFY)) notice("followed",stack.getDisplayName());
        } catch(IOException | RuntimeException failure) { notice("check"); }
    }

    static NBTTagCompound base(ItemStack item,boolean enchanting) {
        NBTTagCompound tag=item.hasTagCompound()?item.getTagCompound().copy():new NBTTagCompound();
        if(enchanting) { tag.removeTag("ench"); tag.removeTag("RepairCost"); }
        else tag.removeTag("Quality");
        return tag;
    }

    static boolean sameBauble(NBTTagCompound a,NBTTagCompound b) {
        if(a==null || b==null || !a.hasKey("baubleModifier",8) || !b.hasKey("baubleModifier",8)
                || !a.hasKey("reforgeCost",3) || !b.hasKey("reforgeCost",3)) return false;
        NBTTagCompound first=a.copy(),second=b.copy();
        for(String key:new String[]{"baubleModifier","reforgeCost"}) {
            first.removeTag(key);
            second.removeTag(key);
        }
        return first.equals(second);
    }

    private static void follow(Container box,EntityPlayer p) {
        if(!on(FOLLOW) || current()==null || current().empty()) {
            before=output=ItemStack.EMPTY; station=anvil=-1; return;
        }
        if(!output.isEmpty()) {
            if(anvil!=box.windowId || --wait<=0) output=ItemStack.EMPTY;
            else if(at(box,0).isEmpty()) {
                boolean found=ItemStack.areItemStacksEqual(output,p.inventory.getItemStack());
                for(ItemStack item:p.inventory.mainInventory) if(ItemStack.areItemStacksEqual(output,item)) found=true;
                if(found) { inherit(output); output=ItemStack.EMPTY; }
            }
        }
        boolean enchant=box instanceof ContainerEnchantment;
        boolean bauble=box.getClass().getName().equals("cursedflames.bountifulbaubles.block.ContainerReforger");
        if(!enchant && !bauble && !box.getClass().getName().equals("com.tmtravlr.qualitytools.reforging.ContainerReforgingStation")) {
            before=ItemStack.EMPTY; station=-1; return;
        }
        ItemStack now=at(box,0);
        if(station==box.windowId && ItemStack.areItemStacksEqual(before,now)) return;
        if(station==box.windowId && locked(before) && !now.isEmpty() && !locked(now)
                && before.getItem()==now.getItem() && before.getCount()==now.getCount()) {
            if(before.isItemEqual(now) && (bauble ? sameBauble(before.getTagCompound(),now.getTagCompound())
                    : base(before,enchant).equals(base(now,enchant)))) inherit(now);
            else if(on(NOTIFY)) notice("check");
        }
        station=box.windowId;
        before=now.copy();
    }

    static boolean low(ItemStack item) {
        return !item.isEmpty() && item.isItemStackDamageable()
                && item.getMaxDamage()-item.getItemDamage()<=ToolSettings.live.wearLimit;
    }

    static boolean prevent(EntityPlayer player,EnumHand hand) {
        if(!on(PREVENT) || player==null || player.capabilities.isCreativeMode) return false;
        ItemStack held=player.getHeldItem(hand);
        if(!low(held)) return false;
        if(delay==0 && on(NOTIFY)) { notice("halt",held.getDisplayName()); delay=30; }
        return true;
    }

    static void tick(Minecraft mc) {
        EntityPlayer p=mc.player;
        if(delay>0) delay--;
        if(p.openContainer!=null) {
            transfer(mc,p.openContainer);
            follow(p.openContainer,p);
        }
        if(!on(WARN) || p.capabilities.isCreativeMode) { warned.clear(); return; }
        if(p.ticksExisted%10!=0) return;
        StringJoiner message=new StringJoiner(" / ");
        int i=0;
        for(ItemStack item:p.getEquipmentAndArmor()) {
            if(low(item)) {
                String id=item.getItem().getRegistryName()+"|"+item.getDisplayName();
                if(!id.equals(warned.put(i,id))) message.add(item.getDisplayName()+"  "+(item.getMaxDamage()-item.getItemDamage()));
            } else warned.remove(i);
            i++;
        }
        if(message.length()>0) notice("wear",message.toString());
    }
}
