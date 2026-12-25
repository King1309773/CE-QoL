package dev.rlcraftceaddons.ceqol.client.tools;

import java.lang.ref.WeakReference;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.text.*;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** One pending message per source. Never hold the client player across disconnects. */
public final class ClientNotices {
    private static final Map<String,ITextComponent> pending=new LinkedHashMap<>();
    private static WeakReference<EntityPlayer> owner=new WeakReference<>(null);
    private static String active;
    private static int remaining;

    private static void bind(EntityPlayer p) {
        if(owner.get()==p && (p!=null || remaining==0)) return;
        owner=new WeakReference<>(p);
        pending.clear();
        active=null;
        remaining=0;
    }

    public static void show(EntityPlayer p,String source,String text,boolean urgent) {
        show(p,source,new TextComponentString(text),urgent);
    }

    public static void show(EntityPlayer p,String source,ITextComponent text,boolean urgent) {
        bind(p);
        if(p==null) return;
        if(remaining>0 && !urgent && !source.equals(active)) {
            pending.put(source,text);
            return;
        }
        pending.remove(source);
        active=source;
        remaining=30;
        p.sendStatusMessage(text,true);
    }

    static void chat(EntityPlayer p,ITextComponent text) {
        p.sendMessage(text);
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || remaining==0) return;
        Minecraft mc=Minecraft.getMinecraft();
        bind(mc.player);
        if(remaining==0 || mc.isGamePaused() || --remaining>0 || pending.isEmpty()) return;
        String key=pending.keySet().iterator().next();
        show(mc.player,key,pending.remove(key),false);
    }
}
