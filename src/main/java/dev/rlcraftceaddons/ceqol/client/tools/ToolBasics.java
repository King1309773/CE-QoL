package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import dev.rlcraftceaddons.ceqol.client.ShortcutScreen;
import java.io.IOException;
import net.minecraft.client.gui.*;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;
import static dev.rlcraftceaddons.ceqol.client.tools.ToolSwitch.*;

/** Short, task-specific view. Advanced controls inherit the same unpublished draft. */
public final class ToolBasics extends GuiScreen {
    private final GuiScreen parent;
    private final ToolSwitch focus;
    private final int tab;
    private final String title;
    private final ToolSettings draft;
    private int left,top,span;
    private KeyBinding key;
    private String[] recent;
    private int index;
    private String error="";

    public static boolean supports(ToolSwitch focus) {
        return focus==RARE || focus==BLIGHT || focus==CHAMPION || focus==CONTAINER_GLOW || focus==MUTE_SOUNDS;
    }
    public ToolBasics(GuiScreen parent,ToolSwitch focus,int tab,String title) {
        this(parent,focus,tab,title,ToolSettings.live.copy());
    }
    ToolBasics(GuiScreen parent,ToolSwitch focus,int tab,String title,ToolSettings draft) {
        this.parent=parent; this.focus=focus; this.tab=tab; this.title=title; this.draft=draft;
    }
    private int y(int row) { return top+20+22*row; }
    private ConfigButton button(int id,int row,String label) {
        return addButton(new ConfigButton(id,left,y(row),span,19,label));
    }
    private void number(int id,int row,String label) {
        addButton(new ConfigButton(id,left,y(row),24,19,"-"));
        addButton(new ConfigButton(id+1,left+28,y(row),span-56,19,label).readout());
        addButton(new ConfigButton(id+2,left+span-24,y(row),24,19,"+"));
    }
    private String tr(String key,Object... args) {return I18n.format("ceqol.tools."+key,args);}
    @Override public void initGui() {
        buttonList.clear();
        span=Math.min(width-16,306); left=(width-span)/2; top=(height-188)/2;
        if(width<208 || height<188) {
            addButton(new ConfigButton(9,width/2-40,height-22,80,18,I18n.format("gui.cancel"))); return;
        }
        button(0,0,I18n.format(title)).toggle(focus.get.test(draft));
        if(focus==MUTE_SOUNDS) {
            button(1,1,tr("anvilSound")).toggle(draft.muteAnvil);
            button(2,2,tr("aegis")+" (Lycanites Mobs)").toggle(draft.muteAegis);
            number(10,3,I18n.format("ceqol.nav.volume",draft.soundVolume));
            if(recent==null) recent=ClientTools.recentSounds();
            if(recent.length==0) button(4,4,tr("recent")).enabled=false;
            else {
                addButton(new ConfigButton(17,left,y(4),24,19,"<")).enabled=recent.length>1;
                addButton(new ConfigButton(4,left+28,y(4),span-56,19,recent[index])).toggle(draft.sounds.contains(recent[index]));
                addButton(new ConfigButton(18,left+span-24,y(4),24,19,">")).enabled=recent.length>1;
            }
        } else if(focus==CONTAINER_GLOW) {
            button(1,1,tr("opened")).toggle(draft.skipOpened);
            number(10,2,tr("drops.distance",draft.range));
            for(KeyBinding k:mc.gameSettings.keyBindings) if(k.getKeyDescription().equals("ceqol.tools.key")) key=k;
            if(key!=null) button(3,3,tr("bind",key.getKeyCode()==0?tr("unbound"):key.getDisplayName()));
        } else {
            number(10,1,tr("drops.distance",draft.mobs.range));
            if(focus==CHAMPION) number(14,2,I18n.format("ceqol.nav.stars",draft.mobs.stars));
            else button(2,2,tr("mobs.labels")).toggle(draft.mobs.labels);
            button(1,3,tr("mobs.notify")).toggle(draft.mobs.notify);
            button(5,4,tr("mobs.boxes")).toggle(draft.mobs.boxes);
        }
        button(6,5,I18n.format("ceqol.nav.advanced"));
        int half=(span-4)/2;
        addButton(new ConfigButton(8,left,top+165,half,19,I18n.format("ceqol.config.save")).primary());
        addButton(new ConfigButton(9,left+half+4,top+165,half,19,I18n.format("gui.cancel")));
    }
    @Override protected void actionPerformed(GuiButton b) {
        error="";
        switch(b.id) {
            case 0:focus.set.accept(draft,!focus.get.test(draft));break;
            case 1:
                if(focus==MUTE_SOUNDS) draft.muteAnvil=!draft.muteAnvil;
                else if(focus==CONTAINER_GLOW) draft.skipOpened=!draft.skipOpened;
                else draft.mobs.notify=!draft.mobs.notify;
                break;
            case 2:
                if(focus==MUTE_SOUNDS) draft.muteAegis=!draft.muteAegis;
                else draft.mobs.labels=!draft.mobs.labels;
                break;
            case 3:mc.displayGuiScreen(new ShortcutScreen(this,key));return;
            case 5:draft.mobs.boxes=!draft.mobs.boxes;break;
            case 17: case 18:
                index=Math.floorMod(index+(b.id==17?-1:1),recent.length);break;
            case 4:
                if(!draft.sounds.remove(recent[index])) draft.sounds.add(recent[index]);
                break;
            case 6:
                ClientToolsScreen advanced=new ClientToolsScreen(parent,tab,focus,draft,title);
                mc.displayGuiScreen(advanced);return;
            case 8:
                try { draft.saveFromMenu(focus); }
                catch(IOException | RuntimeException ex) { error=I18n.format("ceqol.config.save_failed");return; }
                mc.displayGuiScreen(parent);return;
            case 9: mc.displayGuiScreen(parent);return;
            case 10: case 12:
                int delta=(b.id==10?-1:1)*(isShiftKeyDown()?10:1);
                if(focus==MUTE_SOUNDS) draft.soundVolume=Math.min(100,Math.max(0,draft.soundVolume+delta*5));
                else if(focus==CONTAINER_GLOW) draft.range=Math.min(256,Math.max(1,draft.range+delta));
                else draft.mobs.range=Math.min(256,Math.max(1,draft.mobs.range+delta));
                break;
            case 14: case 16:draft.mobs.stars=Math.min(MobOptions.MAX_STARS,Math.max(1,draft.mobs.stars+(b.id==14?-1:1)));break;
            default:return;
        }
        initGui();
    }
    @Override protected void keyTyped(char c,int code) { if(code==Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent); }
    @Override public void drawScreen(int mx,int my,float ticks) {
        drawDefaultBackground();
        if(buttonList.size()>1) {
            drawCenteredString(fontRenderer,I18n.format("ceqol.nav.basic"),width/2,top+4,0xffffff);
            String hint=error.isEmpty()?I18n.format("ceqol.nav."+ (focus==MUTE_SOUNDS?"quietHint":focus==CONTAINER_GLOW?"stepHint":"sharedMob")):error;
            drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,hint,span),width/2,top+153,error.isEmpty()?0xcccccc:0xff7777);
        }
        super.drawScreen(mx,my,ticks);
        for(GuiButton b:buttonList) if(b.isMouseOver() && b.id==4 && recent.length>0) {
            drawHoveringText(ToolTips.content(recent[index],tr("pick"),recent[index]),mx,my);
        } else if(b.isMouseOver() && (b.id==6 || b.id==0 || b.id==3)) {
            String text=I18n.format(b.id==6?"ceqol.nav.advancedHint":b.id==3?"ceqol.tools.bindHint":focus.help);
            drawHoveringText(fontRenderer.listFormattedStringToWidth(text,Math.min(span,220)),mx,my);
        }
    }
}
