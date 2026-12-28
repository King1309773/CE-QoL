package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import dev.rlcraftceaddons.ceqol.client.ShortcutScreen;
import java.io.IOException;
import java.util.Collections;
import net.minecraft.client.gui.*;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.lwjgl.input.Keyboard;
import static dev.rlcraftceaddons.ceqol.client.tools.ItemLocks.text;

public final class LockSettingsScreen extends GuiScreen {
    private static final ToolSettings.Lock[] FLAGS=ToolSettings.Lock.values();
    private final GuiScreen parent;
    private final ToolSettings draft=ToolSettings.live.copy();
    private int left, top, span, row;
    private boolean small, failed, advanced;

    public LockSettingsScreen(GuiScreen parent) { this.parent=parent; }

    @Override public void initGui() {
        buttonList.clear();
        small=width<260 || height<222;
        if(small) {
            addButton(new ConfigButton(22,width/2-40,height-24,80,18,I18n.format("gui.cancel")));
            return;
        }
        span=Math.min(width-16,364);
        int half=(span-4)/2;
        row=Math.min(25,(height-94)/7);
        left=(width-span)/2;
        top=(height-94-row*7)/2;
        for(ToolSettings.Lock flag:FLAGS) {
            int i=flag.ordinal();
            if(!advanced && i>=6) continue;
            addButton(new ConfigButton(i,left+(half+4)*(i%2),top+41+row*(i/2),half,18,
                    text(flag.name())).toggle(draft.locks.contains(flag)));
        }
        addButton(new ConfigButton(20,left,top+18,half,18,text("binding",ItemLocks.KEY.getKeyCode()==0 ? I18n.format("ceqol.tools.unbound") : ItemLocks.KEY.getDisplayName()))).packedFGColour=ItemLocks.KEY.getKeyCode()==0?0xffd073:0xdddddd;
        ConfigButton manage=new ConfigButton(23,left+half+4,top+18,half,18,text("manage"));
        manage.enabled=ItemLocks.current()!=null;
        addButton(manage);
        int at=top+41+7*row;
        if(!advanced) {
            addButton(new ConfigButton(26,left,top+41+4*row,span,19,I18n.format("ceqol.nav.advanced")));
        } else {
            addButton(new ConfigButton(24,left,at,24,18,"-"));
            addButton(new ConfigButton(25,left+span-24,at,24,18,"+"));
            addButton(new ConfigButton(26,left+span-80,top-2,80,18,I18n.format("ceqol.nav.basic")));
        }
        int bottom=at+24;
        addButton(new ConfigButton(21,left,bottom,half,19,I18n.format("ceqol.config.save")).primary());
        addButton(new ConfigButton(22,left+half+4,bottom,half,19,I18n.format("gui.cancel")));
    }

    @Override protected void actionPerformed(GuiButton b) {
        if(b.id==26) { advanced=!advanced;initGui();return; }
        if(b.id<FLAGS.length) {
            ToolSettings.Lock flag=FLAGS[b.id];
            draft.lock(flag,!draft.locks.contains(flag));
            ((ConfigButton)b).toggle(draft.locks.contains(flag));
        } else if(b.id==20) mc.displayGuiScreen(new ShortcutScreen(this,ItemLocks.KEY));
        else if(b.id==23) { if(ItemLocks.current()!=null) mc.displayGuiScreen(new LockListScreen(this,ItemLocks.current())); }
        else if(b.id==24 || b.id==25) {
            draft.wearLimit=Math.min(100,Math.max(1,draft.wearLimit+(b.id==24?-1:1)*(isShiftKeyDown()?10:1)));
            initGui();
        } else {
            boolean enabled=b.id==21 && !ToolSwitch.ITEM_LOCK.enabled() && draft.locks.contains(ToolSettings.Lock.ENABLED);
            if(b.id==21) try { draft.saveFromMenu(ToolSwitch.ITEM_LOCK); }
            catch(IOException | RuntimeException ex) { failed=true; return; }
            dev.rlcraftceaddons.ceqol.client.BindingReminder.afterSave(parent,ItemLocks.KEY,enabled);
        }
    }

    @Override protected void keyTyped(char ch,int code) throws IOException {
        if(code==Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else super.keyTyped(ch,code);
    }

    @Override public void drawScreen(int x,int y,float ticks) {
        drawDefaultBackground();
        if(small) drawCenteredString(fontRenderer,I18n.format("ceqol.config.window_small"),width/2,height/2,0xffffff);
        else {
            String title=failed?I18n.format("ceqol.config.save_failed"):text("title");
            drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,title,advanced?span-164:span),width/2,top+3,failed?0xff9999:0xffffff);
            String msg=advanced?text("limitValue",draft.wearLimit):I18n.format("ceqol.nav.use.ITEM_LOCK");
            drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,msg,span-56),width/2,top+46+(advanced?7:6)*row,0xcccccc);
        }
        super.drawScreen(x,y,ticks);
        for(GuiButton b:buttonList) if(b.isMouseOver() && (b.id<=20 || b.id>=23)) {
            String hint=b.id==26?I18n.format(advanced?"ceqol.nav.basic":"ceqol.nav.lockAdvanced"):b.id==23?text("manage.tip"):b.id>=24?text("limit.tip"):b.id==20 ? text("help") : text(FLAGS[b.id].name()+".tip");
            GuiUtils.drawHoveringText(Collections.singletonList(hint),x,y,width,height,Math.min(225,width-22),fontRenderer);
        }
    }
}
