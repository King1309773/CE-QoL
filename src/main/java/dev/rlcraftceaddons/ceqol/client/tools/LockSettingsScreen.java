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
    private boolean small, failed;

    public LockSettingsScreen(GuiScreen parent) { this.parent=parent; }

    @Override public void initGui() {
        buttonList.clear();
        small=width<260 || height<184;
        if(small) {
            addButton(new ConfigButton(22,width/2-40,height-24,80,18,I18n.format("gui.cancel")));
            return;
        }
        span=Math.min(width-16,364);
        int half=(span-4)/2;
        row=Math.min(25,(height-80)/5);
        left=(width-span)/2;
        top=(height-80-row*5)/2;
        for(ToolSettings.Lock flag:FLAGS) {
            int i=flag.ordinal();
            addButton(new ConfigButton(i,left+(half+4)*(i%2),top+41+row*(i/2),half,18,
                    text(flag.name())).toggle(draft.locks.contains(flag)));
        }
        addButton(new ConfigButton(20,left,top+18,span,18,text("binding",ItemLocks.KEY.getKeyCode()==0 ? I18n.format("ceqol.tools.unbound") : ItemLocks.KEY.getDisplayName())));
        int bottom=top+56+5*row;
        addButton(new ConfigButton(21,left,bottom,half,19,I18n.format("ceqol.config.save")).primary());
        addButton(new ConfigButton(22,left+half+4,bottom,half,19,I18n.format("gui.cancel")));
    }

    @Override protected void actionPerformed(GuiButton b) {
        if(b.id<FLAGS.length) {
            ToolSettings.Lock flag=FLAGS[b.id];
            draft.lock(flag,!draft.locks.contains(flag));
            ((ConfigButton)b).toggle(draft.locks.contains(flag));
        } else if(b.id==20) mc.displayGuiScreen(new ShortcutScreen(this,ItemLocks.KEY));
        else {
            if(b.id==21) try { draft.save(); }
            catch(IOException | RuntimeException ex) { failed=true; return; }
            mc.displayGuiScreen(parent);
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
            drawCenteredString(fontRenderer,text("title"),width/2,top+3,0xffffff);
            String msg=failed ? I18n.format("ceqol.config.save_failed") : text("identity");
            drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,msg,span),width/2,top+42+5*row,failed?0xff9999:0xcccccc);
        }
        super.drawScreen(x,y,ticks);
        for(GuiButton b:buttonList) if(b.isMouseOver() && b.id<=20) {
            String hint=b.id==20 ? text("help") : text(FLAGS[b.id].name()+".tip");
            GuiUtils.drawHoveringText(Collections.singletonList(hint),x,y,width,height,Math.min(225,width-22),fontRenderer);
        }
    }
}
