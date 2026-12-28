package dev.rlcraftceaddons.ceqol.compat.rs;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;

/** One confirmation per open grid, only for extra substitutions by CE QoL. Server thread only. */
final class QualityConfirmation {
    private static final Map<Container,QualityConfirmation> pending=new WeakHashMap<>();
    private final ItemStack[][] recipe;
    private final ItemStack[] choices;
    private final long created;
    private QualityConfirmation previous;
    private boolean prompt;

    QualityConfirmation(ItemStack[][] input,long now) {
        created=now;
        recipe=new ItemStack[input.length][];
        choices=new ItemStack[input.length];
        for(int i=0;i<input.length;i++) if(input[i]!=null) {
            recipe[i]=new ItemStack[input[i].length];
            for(int j=0;j<input[i].length;j++) recipe[i][j]=input[i][j].copy();
        }
    }

    static QualityConfirmation begin(EntityPlayer player,ItemStack[][] input) {
        if(!TransferGuard.integrated(player) || player.openContainer==null) return null;
        QualityConfirmation old=pending.remove(player.openContainer);
        if(!Feature.RS_CONFIRM.enabled()) return null;
        long now=System.nanoTime();
        QualityConfirmation current=new QualityConfirmation(input,now);
        if(old!=null && old.matches(input,now)) current.previous=old;
        return current;
    }

    boolean matches(ItemStack[][] input,long now) {
        if(now-created>5_000_000_000L || input.length!=recipe.length) return false;
        for(int i=0;i<input.length;i++) {
            ItemStack[] a=input[i],b=recipe[i];
            if(a==null || b==null) { if(a!=b) return false; continue; }
            if(a.length!=b.length) return false;
            for(int j=0;j<a.length;j++) if(!ItemStack.areItemStacksEqual(a[j],b[j])) return false;
        }
        return true;
    }

    boolean approve(int slot,ItemStack item) {
        if(!item.hasTagCompound() || !item.getTagCompound().hasKey("Quality",10)
                || item.getTagCompound().getCompoundTag("Quality").isEmpty()) return true;
        if(previous!=null && previous.choices[slot]!=null
                && ItemStack.areItemsEqual(previous.choices[slot],item)
                && ItemStack.areItemStackTagsEqual(previous.choices[slot],item)) return true;
        if(choices[slot]==null) choices[slot]=item.copy();
        prompt=true;
        return false;
    }

    void finish(EntityPlayer player) {
        previous=null;
        if(!prompt) return;
        pending.put(player.openContainer,this);
        player.sendStatusMessage(new TextComponentTranslation("ceqol.rs.confirm"),false);
    }
}
