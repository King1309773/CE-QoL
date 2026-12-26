package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import static dev.rlcraftceaddons.ceqol.client.tools.DropOptions.Flag.*;
import static dev.rlcraftceaddons.ceqol.client.tools.MobHighlights.Mark;

/** Receives candidates from the existing world scan. Locked drops take precedence. */
final class DropHighlights {
    static final int LIMIT=24, GLOWS=6;
    private final NearestTargets<Mark> nearest=new NearestTargets<>(m->m.priority<0?m.distance-256:m.distance);
    private final MobSightings seen=new MobSightings();
    private DropOptions options;
    private int tick,arrivals,order,nextSound;
    private Mark first;
    void reset(boolean worldChanged) {
        first=null;
        nearest.clear();
        if(worldChanged) { seen.clear(); DropTosses.clear(); nextSound=0; }
    }
    void begin(int now,DropOptions o) {
        reset(false);
        tick=now; options=o; arrivals=order=0;
        if(tick%100==1) seen.expire(tick);
    }
    void visit(EntityItem item,double sq) {
        if(sq>options.range*options.range) return;
        ItemStack stack=item.getItem();
        if(stack.isEmpty()) return;
        boolean locked=options.on(LOCKED) && ItemLocks.locked(stack);
        int color=locked?0xff6050:options.color(stack);
        if(color<0) return;
        boolean fresh=(options.on(ALERT) || options.on(SOUND)) && seen.first(item.getUniqueID(),tick);
        if(fresh && options.extras.contains(DropOptions.Extra.SELF)
                && DropTosses.consume(item,Minecraft.getSystemTime())) fresh=false;
        int limit=options.on(BOX) || options.on(LABEL) || options.extras.contains(DropOptions.Extra.ARROWS) ? LIMIT : options.on(GLOW) ? GLOWS : 0;
        double distance=Math.sqrt(sq);
        if(!fresh) {
            if(limit==0) return;
            if(nearest.size()>=limit) {
                Mark last=nearest.get(limit-1);
                boolean lastLocked=last.priority<0;
                if(locked==lastLocked ? distance>=last.distance : lastLocked) return;
            }
        }
        Mark candidate=new Mark(item,locked,distance,options,order++,color);
        nearest.offer(candidate,limit);
        if(fresh) {
            if(first==null || candidate.compareTo(first)<0) first=candidate;
            arrivals++;
        }
    }
    void finish(Minecraft mc,List<Mark> marks) {
        for(int i=0;i<nearest.size();i++) {
            Mark m=nearest.get(i);
            if(m.showGlow && i<GLOWS) MobGlow.item(m.mob);
            if(m.showLabel || m.color>=0 || options.extras.contains(DropOptions.Extra.ARROWS)) marks.add(m);
        }
        if(first!=null) {
            if(options.on(ALERT)) {
                String summary=first.label();
                if(arrivals>1) summary+=" "+I18n.format("ceqol.tools.mobs.more",arrivals-1);
                ClientNotices.show(mc.player,"drops",I18n.format(DropOptions.PREFIX+
                        (first.priority<0?"lost":"found"),summary),first.priority<0);
            }
            if(options.on(SOUND) && tick>=nextSound) {
                mc.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP,.45f,1.4f);
                nextSound=tick+40;
            }
        }
        reset(false);
    }
}
