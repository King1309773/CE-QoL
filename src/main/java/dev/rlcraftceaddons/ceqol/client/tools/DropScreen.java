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
        for(Flag f:Flag.values()) {
            int i=f.ordinal();
            addButton(new ConfigButton(i,x+(i%2)*(h+4),y+17+(i/2)*20,h,18,tr(f.name())).toggle(o.on(f)));
        }
        addButton(new ConfigButton(20,x+h+4,y+77,20,18,"-"));
        addButton(new ConfigButton(21,x+w-20,y+77,20,18,"+"));
        for(Rule rule:Rule.values()) {
            int row=y+102+rule.ordinal()*23;
            GuiTextField field=new GuiTextField(rule.ordinal(),fontRenderer,x+64,row,w-69-(rule==Rule.ITEMS?24:0),16);
            field.setMaxStringLength(4096);
            field.setText(fields.containsKey(rule)?fields.get(rule).getText():String.join(",",o.rules.get(rule)));
            fields.put(rule,field);
        }
        addButton(new ConfigButton(22,x+w-21,y+101,21,18,"+")).enabled=mc.player!=null;
        addButton(new ConfigButton(30,x,y+195,h,19,I18n.format("ceqol.config.save")).primary());
        addButton(new ConfigButton(31,x+h+4,y+195,h,19,I18n.format("gui.cancel")));
    }
    @Override protected void actionPerformed(GuiButton b) {
        error="";
        if(b.id<Flag.values().length) {
            Flag f=Flag.values()[b.id]; o.set(f,!o.on(f)); ((ConfigButton)b).toggle(o.on(f));
        } else if(b.id==20 || b.id==21) {
            o.range=Math.max(4,Math.min(128,o.range+(b.id==20?-1:1)*(isShiftKeyDown()?16:4)));
        } else if(b.id==22 && mc.player!=null) {
            ItemStack held=mc.player.getHeldItemMainhand();
            String id=ItemIdentity.id(held);
            if(id==null) { error=tr("empty"); return; }
            GuiTextField f=fields.get(Rule.ITEMS);
            try {
                o.set(Rule.ITEMS,f.getText());
                Set<String> items=new LinkedHashSet<>(o.rules.get(Rule.ITEMS));
                items.add(id);
                String list=String.join(",",items);
                o.set(Rule.ITEMS,list); f.setText(list);
            } catch(IllegalArgumentException invalid) { error=tr("invalid",tr("ITEMS")); }
        } else if(b.id==31) mc.displayGuiScreen(parent);
        else if(b.id==30) {
            for(Rule r:Rule.values()) try { o.set(r,fields.get(r).getText()); }
            catch(IllegalArgumentException invalid) { error=tr("invalid",tr(r.name())); return; }
            try { draft.save(); }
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
        for(Rule r:Rule.values()) {
            int row=y+102+r.ordinal()*23;
            drawString(fontRenderer,tr(r.name()),x+2,row+4,0xffffff);
            fields.get(r).drawTextBox();
            if(mx>=x && mx<x+61 && my>=row && my<row+16) hint=r.name();
        }
        String msg=error.isEmpty()?tr("guide"):error;
        drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,msg,w),width/2,y+175,error.isEmpty()?0xcccccc:0xff9999);
        for(GuiButton b:buttonList) if(b.isMouseOver() && b.id<30)
            hint=b.id==22?"held":b.id>=20?"range":Flag.values()[b.id].name();
        if(hint!=null) GuiUtils.drawHoveringText(Collections.singletonList(tr(hint+".tip")),mx,my,width,height,Math.min(220,width-18),fontRenderer);
    }
}
