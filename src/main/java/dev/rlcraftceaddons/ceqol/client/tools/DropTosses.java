package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

/** A server often omits the thrower. Pair one recent local action with one nearby spawn. */
final class DropTosses {
    private static final Deque<DropTosses> recent=new ArrayDeque<>();
    private final String name,id,signature;
    private final long until;
    private final double x,y,z;

    private DropTosses(ItemStack stack,String name,long now,double x,double y,double z) {
        this.name=name; id=ItemIdentity.id(stack); signature=DropDetail.fingerprint(stack);
        until=now+2000; this.x=x; this.y=y; this.z=z;
    }
    static boolean enabled() {
        DropOptions o=ToolSettings.live.drops;
        return o.on(DropOptions.Flag.ENABLED) && o.extras.contains(DropOptions.Extra.SELF)
                && (o.on(DropOptions.Flag.ALERT) || o.on(DropOptions.Flag.SOUND));
    }
    static void clear() { recent.clear(); }
    static void record(EntityPlayer player,ItemStack stack) {
        if(!enabled() || stack.isEmpty()) return;
        try { remember(stack,player.getName(),net.minecraft.client.Minecraft.getSystemTime(),player.posX,player.posY,player.posZ); }
        catch(RuntimeException ignored) { /* A third-party stack must not prevent a manual drop. */ }
    }
    static void remember(ItemStack stack,String name,long now,double x,double y,double z) {
        if(recent.size()>=32) recent.removeFirst();
        recent.addLast(new DropTosses(stack,name,now,x,y,z));
    }
    static boolean consume(EntityItem item,long now) {
        if(recent.isEmpty()) return false;
        String id=ItemIdentity.id(item.getItem()), signature=null;
        for(Iterator<DropTosses> it=recent.iterator();it.hasNext();) {
            DropTosses t=it.next();
            if(now>t.until) { it.remove();continue; }
            if(!Objects.equals(t.id,id) || item.getDistanceSq(t.x,t.y,t.z)>25
                    || item.getThrower()!=null && !t.name.equals(item.getThrower())) continue;
            if(signature==null) {
                try { signature=DropDetail.fingerprint(item.getItem()); }
                catch(RuntimeException invalid) { return false; }
            }
            if(t.signature.equals(signature)) { it.remove();return true; }
        }
        return false;
    }
}
