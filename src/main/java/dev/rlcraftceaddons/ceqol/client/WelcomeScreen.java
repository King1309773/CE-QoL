package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.client.SettingsChangesScreen.Line;
import dev.rlcraftceaddons.ceqol.client.SettingsSearch.Entry;
import dev.rlcraftceaddons.ceqol.client.tools.ToolSwitch;
import dev.rlcraftceaddons.ceqol.config.FeatureConfig;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;
import static dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen.nav;
import static dev.rlcraftceaddons.ceqol.client.SettingsSearch.Entry.*;

/** A preview is a fresh draft, never a live preset. Only the listed switches are touched. */
final class WelcomeScreen extends GuiScreen {
    enum Plan {
        BASIC(true, SCROLL_TOOLTIPS, TEMPERATURE_TOOLTIP, FISHING_WATER_HINT, FISHING_SUMMARY),
        EXPLORE(true, DROP_HIGHLIGHT, RARE, WARN_WITHER, WARN_GORGON, WARN_ELDER),
        LIGHT(false, CONTAINER_GLOW, DROP_HIGHLIGHT, RARE, CHAMPION, BLIGHT);
        final boolean value;
        final Entry[] entries;
        Plan(boolean value,Entry... entries) { this.value=value; this.entries=entries; }
        void prepare(CategoryDraft draft,java.util.function.Predicate<Entry> available) {
            for(Entry e:entries) if(!value || available.test(e)) draft.set(e,value);
        }
    }
    private final CEQoLConfigScreen home;
    private final boolean first;
    private int x,y,w;
    private String message="";
    WelcomeScreen(CEQoLConfigScreen home,boolean first) { this.home=home; this.first=first; }
    @Override public void initGui() {
        buttonList.clear();
        w=Math.min(width-16,362); x=(width-w)/2; y=(height-194)/2;
        if(w<160 || height<194) {
            addButton(new ConfigButton(5,width/2-40,height-23,80,18,I18n.format("gui.back"))); return;
        }
        for(Plan plan:Plan.values())
            addButton(new ConfigButton(plan.ordinal(),x,y+79+20*plan.ordinal(),w,18,nav("plan."+plan.name())));
        int half=(w-4)/2;
        addButton(new ConfigButton(3,x,y+141,half,19,nav("RECENT")));
        addButton(new ConfigButton(4,x+half+4,y+141,half,19,nav("manual")));
        addButton(new ConfigButton(5,x,y+171,w,19,first?nav("skip"):I18n.format("gui.back")).primary());
    }
    @Override public void drawScreen(int mx,int my,float ticks) {
        drawDefaultBackground();
        if(buttonList.size()>1) {
            drawCenteredString(fontRenderer,nav(first?"welcome":"start"),width/2,y+3,0xffffff);
            for(int i=0;i<3;i++) drawString(fontRenderer,ConfigButton.fit(fontRenderer,nav("step"+i),w),x,y+19+i*14,0xdddddd);
            drawString(fontRenderer,ConfigButton.fit(fontRenderer,message.isEmpty()?nav("preview"):message,w),
                    x,y+65,message.isEmpty()?0xffd073:0xff9090);
        }
        super.drawScreen(mx,my,ticks);
        for(GuiButton b:buttonList) if(b.id<3 && b.isMouseOver())
            drawHoveringText(fontRenderer.listFormattedStringToWidth(nav("plan."+Plan.values()[b.id].name()+".tip"),Math.min(w,210)),mx,my);
    }
    @Override protected void keyTyped(char c,int key) { if(key==Keyboard.KEY_ESCAPE) mc.displayGuiScreen(home); }
    @Override protected void actionPerformed(GuiButton b) {
        if(b.id==5) mc.displayGuiScreen(home);
        else if(b.id==4) home.openGuide();
        else if(b.id==3) mc.displayGuiScreen(new CategoryScreen(this,Category.RECENT,null));
        else preview(Plan.values()[b.id]);
    }
    private void preview(Plan plan) {
        CategoryDraft draft=new CategoryDraft(FeatureConfig.get().saved());
        List<Line> lines=new ArrayList<>();
        plan.prepare(draft,e->{
            String need=e.feature!=null?FeatureAvailability.requirement(e.feature):CategoryDraft.tool(e).missing();
            String owner=ToolSwitch.owner(e.name());
            if(need.isEmpty() && owner.isEmpty()) return true;
            lines.add(new Line(nav("skipped",I18n.format(e.titleKey),need.isEmpty()?owner:need),0xffc477));
            return false;
        });
        for(Entry e:draft.edits.keySet()) {
            lines.add(new Line(I18n.format("ceqol.features.review.change",I18n.format(e.titleKey),
                    I18n.format(draft.saved(e)?"options.on":"options.off"),I18n.format(plan.value?"options.on":"options.off")),0xffffff));
        }
        String title=nav("plan."+plan.name());
        if(draft.edits.isEmpty()) {
            lines.add(new Line(nav("unchanged"),0xdddddd));
            mc.displayGuiScreen(SettingsChangesScreen.guide(this,lines,title));return;
        }
        mc.displayGuiScreen(new SettingsChangesScreen(this,lines,title,nav("changes",draft.edits.size()),
                I18n.format("ceqol.config.save"),I18n.format("gui.cancel"),"",()->{
            try {
                if(draft.save(FeatureConfig.get())) { mc.displayGuiScreen(home);return; }
                message=I18n.format("ceqol.features.review.stale");
            } catch(java.io.IOException | RuntimeException failure) { message=I18n.format("ceqol.config.save_failed"); }
            mc.displayGuiScreen(this);
        }));
    }
}
