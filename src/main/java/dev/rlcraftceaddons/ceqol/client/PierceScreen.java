package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.config.FeatureConfig;
import dev.rlcraftceaddons.ceqol.config.PierceSettings;
import dev.rlcraftceaddons.ceqol.config.PierceSettings.Option;
import dev.rlcraftceaddons.ceqol.client.SettingsChangesScreen.Line;
import java.io.IOException;
import java.util.*;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.lwjgl.input.Keyboard;
import static dev.rlcraftceaddons.ceqol.config.PierceSettings.Option.*;

final class PierceScreen extends GuiScreen {
    private static final Feature MASTER=Feature.LYCANITES_PIERCE;
    private static final Option[] ROWS={null,SCALE,LIMIT,ENCHANT,RESIST,PLAYERS};
    private static final int SWITCH=10, MINUS=20, PLUS=30, RESET=40;
    private final GuiScreen parent;
    private final FeatureConfig config=FeatureConfig.get();
    private final EnumSet<Feature> before=config.saved();
    private final PierceSettings original=config.pierce();
    private PierceSettings edited=original;
    private boolean master=before.contains(MASTER);
    private int left,span,top,step,footer;
    private String error="";

    PierceScreen(GuiScreen parent) { this.parent=parent; }

    private static String label(boolean value) { return I18n.format(value?"options.on":"options.off"); }
    private static String key(Option o) { return "ceqol.features."+(o==null?MASTER.key:o.key); }
    private static String value(PierceSettings p,Option o) {
        return o.percent?p.value(o)+"%":label(p.on(o));
    }
    private static Option percent(int i) { return i==1?MULTIPLIER:i==2?CAP:null; }
    private boolean on(int i) { return i==0?master:edited.on(ROWS[i]); }

    @Override public void initGui() {
        span=Math.min(398,width-16);
        left=(width-span)/2;
        step=Math.min(26,Math.max(19,(height-78)/6));
        top=(height-step*6)/2-2;
        footer=top+step*6+14;
        build();
    }

    private void build() {
        buttonList.clear();
        if (height<182 || width<270) {
            addButton(new ConfigButton(SwitchFooter.BACK,width/2-44,height-24,88,18,I18n.format("gui.back")));
            return;
        }
        addButton(new ConfigButton(RESET,left+span-64,top-25,64,18,I18n.format("ceqol.pierce.reset")));
        for (int i=0;i<ROWS.length;i++) {
            int y=top+i*step;
            addButton(new ConfigButton(SWITCH+i,left+span-50,y,50,18,label(on(i))).toggle(on(i)));
            Option o=percent(i);
            if (o==null) continue;
            addButton(new ConfigButton(MINUS+i,left+span-148,y,21,18,"-")).enabled=edited.value(o)>0;
            addButton(new ConfigButton(PLUS+i,left+span-75,y,21,18,"+")).enabled=edited.value(o)<100;
        }
        boolean changed=master!=before.contains(MASTER)||!original.equals(edited);
        SwitchFooter.add(buttonList,left,footer,span,18,changed,I18n.format(changed?"gui.cancel":"gui.back"));
    }

    @Override public void drawScreen(int x,int y,float partial) {
        drawDefaultBackground();
        if (height<182 || width<270) {
            drawCenteredString(fontRenderer,I18n.format("ceqol.config.window_small"),width/2,height/2,0xffffff);
            super.drawScreen(x,y,partial);
            return;
        }
        drawString(fontRenderer,ConfigButton.fit(fontRenderer,I18n.format(key(null)),span-70),left,top-20,0xffffff);
        int hover=-1;
        for (int i=0;i<ROWS.length;i++) {
            int yy=top+i*step;
            if (x>=left && x<left+span && y>=yy && y<yy+18) hover=i;
            drawRect(left,yy,left+span,yy+18,hover==i?0x99556277:0x76000000);
            Option o=percent(i);
            String name=I18n.format(i==0?"ceqol.pierce.master":key(ROWS[i]));
            drawString(fontRenderer,ConfigButton.fit(fontRenderer,name,span-(o==null?62:156)),
                    left+5,yy+5,i==0||master?0xffffff:0xbdbdbd);
            if (o!=null) drawCenteredString(fontRenderer,value(edited,o),left+span-101,yy+5,on(i)?0xffffff:0xaaaaaa);
        }
        String hint=error.isEmpty()?I18n.format(mc.isSingleplayer()||mc.world==null?
                (master?"ceqol.pierce.step":"ceqol.pierce.off"):"ceqol.pierce.server"):error;
        drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,hint,span),width/2,footer-12,error.isEmpty()?0xcccccc:0xff9999);
        super.drawScreen(x,y,partial);
        if (hover>=0) {
            List<String> lines=new ArrayList<>();
            lines.add(I18n.format(key(ROWS[hover])+".help"));
            if (percent(hover)!=null) lines.add(I18n.format(key(percent(hover))+".help"));
            GuiUtils.drawHoveringText(ItemStack.EMPTY,lines,x,y,width,height,Math.min(218,width-12),fontRenderer);
        }
    }

    @Override protected void actionPerformed(GuiButton b) {
        if (!b.enabled) return;
        error="";
        if (b.id==SwitchFooter.BACK) { mc.displayGuiScreen(parent); return; }
        if (b.id==SwitchFooter.SAVE) { save(); return; }
        if (b.id==SwitchFooter.REVIEW) { review(); return; }
        if (b.id==RESET) { edited=new PierceSettings(); master=false; }
        else if (b.id==SWITCH) master=!master;
        else if (b.id>=MINUS) {
            Option o=percent(b.id%10);
            int n=edited.value(o)+(b.id>=PLUS?1:-1)*(isShiftKeyDown()?1:5);
            edited=edited.with(o,Math.max(0,Math.min(100,n)));
        } else {
            Option o=ROWS[b.id-SWITCH];
            edited=edited.with(o,edited.on(o)?0:1);
        }
        build();
    }

    private void review() {
        List<Line> lines=new ArrayList<>();
        if (master!=before.contains(MASTER)) change(lines,null,label(!master),label(master));
        for (Option o:Option.values()) if (original.value(o)!=edited.value(o))
            change(lines,o,value(original,o),value(edited,o));
        mc.displayGuiScreen(new SettingsChangesScreen(this,lines,I18n.format(key(null)),
                I18n.format("ceqol.features.review.count",lines.size()),I18n.format("ceqol.config.save"),
                I18n.format("gui.back"),"",this::save));
    }

    private static void change(List<Line> lines,Option o,String old,String next) {
        lines.add(new Line(I18n.format("ceqol.features.review.change",I18n.format(key(o)),old,next),0xffffff));
    }
    private void save() {
        EnumSet<Feature> next=before.clone();
        if (master) next.add(MASTER); else next.remove(MASTER);
        try {
            if (config.saveIfUnchanged(before,next,original,edited)) {
                NavigationState.changed(MASTER.name());
                mc.displayGuiScreen(parent);
                return;
            }
            error=I18n.format("ceqol.features.review.stale");
        } catch (IOException | RuntimeException ex) { error=I18n.format("ceqol.config.save_failed"); }
        mc.displayGuiScreen(this);
    }
    @Override protected void keyTyped(char c,int key) {
        if (key==Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
    }
}
