package dev.rlcraftceaddons.ceqol.client.tools;

import java.io.IOException;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.lwjgl.input.Keyboard;
import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import static dev.rlcraftceaddons.ceqol.client.tools.DropOptions.*;

/** Edits a private copy, including rule text that has not been validated yet. */
public final class DropScreen extends GuiScreen {
    private final GuiScreen parent;
    private final ToolSettings draft=ToolSettings.live.copy();
    private final DropOptions o=draft.drops;
    private final Map<Rule,GuiTextField> fields=new EnumMap<>(Rule.class);
    private int x,y,w;
    private boolean manual,advanced;
    private String error="";
    public DropScreen(GuiScreen parent) {this.parent=parent;}
    static String tr(String k,Object... a) { return I18n.format(PREFIX+k,a); }
    @Override public void initGui() {
        buttonList.clear();
        w=Math.min(388,width-12); x=(width-w)/2; y=(height-218)/2;
        if(width<250 || height<218) {
            addButton(new ConfigButton(31,width/2-40,height-23,80,18,I18n.format("gui.cancel")));
            return;
        }
        int h=(w-4)/2;
        if(!advanced) {
            Flag[] common={Flag.ENABLED,Flag.ALERT,Flag.BOX,Flag.LABEL};
            for(int i=0;i<common.length;i++) {
                Flag f=common[i];
                addButton(new ConfigButton(f.ordinal(),x+(i%2)*(h+4),y+17+(i/2)*20,h,18,tr(f.name())).toggle(o.on(f)));
            }
            addButton(new ConfigButton(26,x,y+57,w,18,I18n.format("ceqol.nav.advanced")));
            addButton(new ConfigButton(25,x,y+77,h,18,tr("groups")));
        } else for(Flag f:Flag.values()) {
            int i=f.ordinal();
            addButton(new ConfigButton(i,x+(i%2)*(h+4),y+17+(i/2)*20,h,18,tr(f.name())).toggle(o.on(f)));
        }
        addButton(new ConfigButton(20,x+h+4,y+77,20,18,"-"));
        addButton(new ConfigButton(21,x+w-20,y+77,20,18,"+"));
        for(Rule rule:Rule.values()) {
            int row=y+98+rule.ordinal()*20;
            if(!manual) {
                addButton(new ConfigButton(10+rule.ordinal(),x,row,w,18,
                        tr("choose",tr(rule.name()),o.rules.get(rule).size())));
                continue;
            }
            GuiTextField field=new GuiTextField(rule.ordinal(),fontRenderer,x+64,row+1,w-66,16);
            field.setMaxStringLength(4096);
            field.setText(fields.containsKey(rule)?fields.get(rule).getText():String.join(",",o.rules.get(rule)));
            fields.put(rule,field);
        }
        if(advanced) {
            int quarter=(w-12)/4;
            addButton(new ConfigButton(22,x,y+159,quarter,18,tr("held"))).enabled=mc.player!=null;
            addButton(new ConfigButton(23,x+quarter+4,y+159,quarter,18,tr(manual?"backList":"manual")));
            addButton(new ConfigButton(25,x+2*quarter+8,y+159,quarter,18,tr("groups")));
            addButton(new ConfigButton(26,x+3*quarter+12,y+159,w-3*quarter-12,18,I18n.format("ceqol.nav.basic")));
        } else {
            addButton(new ConfigButton(22,x,y+159,h,18,tr("held"))).enabled=mc.player!=null;
            addButton(new ConfigButton(24,x+h+4,y+159,h,18,tr("binding")));
        }
        addButton(new ConfigButton(30,x,y+195,h,19,I18n.format("ceqol.config.save")).primary());
        addButton(new ConfigButton(31,x+h+4,y+195,h,19,I18n.format("gui.cancel")));
    }
    private boolean readFields() {
        if(!manual) return true;
        for(Rule r:Rule.values()) try { o.set(r,fields.get(r).getText()); }
        catch(IllegalArgumentException invalid) { error=tr("invalid",tr(r.name())); return false; }
        return true;
    }

    @Override protected void actionPerformed(GuiButton b) {
        error="";
        if(b.id<Flag.values().length) {
            Flag f=Flag.values()[b.id]; o.set(f,!o.on(f)); ((ConfigButton)b).toggle(o.on(f));
        } else if(b.id>=10 && b.id<13) {
            mc.displayGuiScreen(new DropPicker(this,o,Rule.values()[b.id-10]));
        } else if(b.id==20 || b.id==21) {
            o.range=Math.max(4,Math.min(128,o.range+(b.id==20?-1:1)*(isShiftKeyDown()?16:4)));
        } else if(b.id==22 && mc.player!=null) {
            ItemStack held=mc.player.getHeldItemMainhand();
            String id=ItemIdentity.id(held);
            if(id==null) { error=tr("empty"); return; }
            if(!readFields()) return;
            try {
                if(!o.add(Rule.ITEMS,Collections.singleton(id))) { error=tr("exists"); return; }
                fields.clear();
                initGui();
            } catch(IllegalArgumentException invalid) { error=tr("cannotAdd"); }
        } else if(b.id==23) {
            if(!readFields()) return;
            manual=!manual;
            fields.clear();
            initGui();
        } else if(b.id==26) {
            if(!readFields()) return;
            advanced=!advanced; manual=false; fields.clear(); initGui();
        } else if(b.id==25) {
            mc.displayGuiScreen(new DropGroups(this,o));
        } else if(b.id==24) {
            mc.displayGuiScreen(new dev.rlcraftceaddons.ceqol.client.ShortcutScreen(this,DropShortcut.key));
        } else if(b.id==31) mc.displayGuiScreen(parent);
        else if(b.id==30) {
            if(!readFields()) return;
            try { draft.saveFromMenu(ToolSwitch.DROP_HIGHLIGHT); }
            catch(IOException | RuntimeException failure) { error=I18n.format("ceqol.config.save_failed"); return; }
            mc.displayGuiScreen(parent);
        }
    }
    @Override protected void keyTyped(char c,int code) throws IOException {
        if(code==Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(parent); return; }
        for(GuiTextField f:fields.values()) if(f.textboxKeyTyped(c,code)) {error="";return;}
    }
    @Override public void updateScreen() { for(GuiTextField f:fields.values()) f.updateCursorCounter(); }
    @Override protected void mouseClicked(int mx,int my,int b)throws IOException {
        for(GuiTextField f:fields.values()) f.mouseClicked(mx,my,b);
        super.mouseClicked(mx,my,b);
    }
    @Override public void drawScreen(int mx,int my,float ticks) {
        drawDefaultBackground();
        if(width>=250 && height>=218) drawRect(x-5,y-4,x+w+5,y+218,0xCE171717);
        super.drawScreen(mx,my,ticks);
        if(width<250 || height<218) {
            drawCenteredString(fontRenderer,I18n.format("ceqol.config.window_small"),width/2,height/2,0xffffff);return;
        }
        drawCenteredString(fontRenderer,tr("title"),width/2,y+3,0xffffff);
        drawCenteredString(fontRenderer,tr("distance",o.range),x+3*w/4,y+82,0xffffff);
        String hint=null;
        if(manual) for(Rule r:Rule.values()) {
            int row=y+99+r.ordinal()*20;
            drawString(fontRenderer,tr(r.name()),x+2,row+4,0xffffff);
            fields.get(r).drawTextBox();
            if(mx>=x && mx<x+61 && my>=row && my<row+16) hint=r.name();
        }
        String msg=error.isEmpty()?tr(manual?"guide":"pickHint"):error;
        drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,msg,w),width/2,y+181,error.isEmpty()?0xcccccc:0xff9999);
        for(GuiButton b:buttonList) if(b.isMouseOver() && b.id<30)
            hint=b.id==26?"advanced":b.id==25?"groups":b.id==24?"binding":b.id==23?"manual":b.id==22?"held":b.id>=20?"range":
                    b.id>=10?Rule.values()[b.id-10].name():Flag.values()[b.id].name();
        if(hint!=null) GuiUtils.drawHoveringText(Collections.singletonList(tr(hint+".tip")),mx,my,width,height,Math.min(220,width-18),fontRenderer);
    }
}
