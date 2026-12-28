package dev.rlcraftceaddons.ceqol.compat.rs;

import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.config.FeatureConfig;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;

/** No client class references on the server and no lock list sent over the network. */
public final class TransferGuard {
    private static volatile TransferGuard local;
    private final UUID owner;
    private final String folder;
    private final Predicate<ItemStack> locked;

    private TransferGuard(UUID owner,String folder,Predicate<ItemStack> locked) {
        this.owner=owner;
        this.folder=folder;
        this.locked=locked;
    }

    public static void publish(UUID owner,String folder,Predicate<ItemStack> locked) {
        local=locked==null?null:new TransferGuard(owner,folder,locked);
    }
    public static void clear() { local=null; }

    static boolean integrated(EntityPlayer p) {
        if(!(p instanceof EntityPlayerMP)) return false;
        EntityPlayerMP mp=(EntityPlayerMP)p;
        return mp.connection!=null && mp.connection.netManager.isLocalChannel()
                && mp.getServer()!=null && !mp.getServer().isDedicatedServer();
    }

    static boolean locked(EntityPlayer player,ItemStack candidate) {
        TransferGuard rule=local;
        return rule!=null && !candidate.isEmpty() && rule.owner.equals(player.getUniqueID())
                && integrated(player) && rule.folder.equals(player.getServer().getFolderName())
                && rule.locked.test(candidate);
    }

    static boolean excluded(int slot,boolean gear,boolean hotbar) {
        return gear && slot>=36 || hotbar && slot>=0 && slot<9;
    }

    public static ItemStack slot(InventoryPlayer inventory,int index) {
        FeatureConfig.get();
        if(excluded(index,Feature.RS_GEAR.enabled(),Feature.RS_HOTBAR.enabled())) return ItemStack.EMPTY;
        ItemStack item=inventory.getStackInSlot(index);
        return locked(inventory.player,item)?ItemStack.EMPTY:item;
    }
}
