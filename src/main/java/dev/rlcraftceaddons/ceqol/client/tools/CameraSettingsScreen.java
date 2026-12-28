package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import java.io.IOException;
import java.util.Arrays;
import net.minecraft.client.gui.*;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.lwjgl.input.Keyboard;

public final class CameraSettingsScreen extends GuiScreen {
    private static final String[] KEYS = {"CAMERA", "camera.returnOnDamage", "camera.returnOnAbsorption",
            "camera.blockLowHealth", "camera.healthThreshold", "camera.guardMessages"};
    private final GuiScreen parent;
    private final ToolSettings draft = ToolSettings.live.copy();
    private int left, top, span, row;
    private boolean small, failed;

    public CameraSettingsScreen(GuiScreen parent) { this.parent = parent; }

    private String text(int i) { return I18n.format("ceqol.tools." + KEYS[i]); }
    private int y(int i) { return top + 18 + i * row; }

    @Override public void initGui() {
        small = width < 244 || height < 178;
        span = Math.min(300, width-16);
        left = (width-span)/2;
        row = Math.min(25, (height-58)/6);
        top = (height-58-6*row)/2;
        refresh();
    }

    private void refresh() {
        buttonList.clear();
        if (small) {
            addButton(new ConfigButton(9,width/2-40,height-23,80,18,I18n.format("gui.cancel")));
            return;
        }
        boolean[] values = {draft.actions.contains(ToolSettings.Action.CAMERA), draft.returnOnDamage,
                draft.returnOnAbsorption, draft.blockLowHealth, false, draft.guardMessages};
        for (int i=0; i<KEYS.length; i++) {
            if (i==4) {
                addButton(new ConfigButton(6,left+span-96,y(i),22,18,"-")).enabled =
                        draft.blockLowHealth && draft.healthThreshold>1;
                addButton(new ConfigButton(7,left+span-22,y(i),22,18,"+")).enabled =
                        draft.blockLowHealth && draft.healthThreshold<99;
            } else {
                addButton(new ConfigButton(i,left,y(i),i==0?span-108:span,18,text(i)).toggle(values[i]));
                if(i==0) {
                    net.minecraft.client.settings.KeyBinding key=QuickActions.key(ToolSettings.Action.CAMERA);
                    if(key!=null) addButton(new ConfigButton(10,left+span-104,y(0),104,18,I18n.format("ceqol.tools.bind",
                            key.getKeyCode()==0?I18n.format("ceqol.tools.unbound"):key.getDisplayName())))
                            .packedFGColour=key.getKeyCode()==0?0xffd073:0xdddddd;
                }
            }
        }
        int half = (span-4)/2;
        addButton(new ConfigButton(8,left,y(6)+14,half,20,I18n.format("ceqol.config.save")).primary());
        addButton(new ConfigButton(9,left+span-half,y(6)+14,half,20,I18n.format("gui.cancel")));
    }

    @Override protected void actionPerformed(GuiButton b) {
        switch (b.id) {
            case 0:
                if (!draft.actions.add(ToolSettings.Action.CAMERA)) draft.actions.remove(ToolSettings.Action.CAMERA);
                break;
            case 1: draft.returnOnDamage = !draft.returnOnDamage; break;
            case 2: draft.returnOnAbsorption = !draft.returnOnAbsorption; break;
            case 3: draft.blockLowHealth = !draft.blockLowHealth; break;
            case 5: draft.guardMessages = !draft.guardMessages; break;
            case 6: case 7:
                int delta = (b.id==6 ? -1 : 1) * (isShiftKeyDown() ? 5 : 1);
                draft.healthThreshold = Math.max(1, Math.min(99, draft.healthThreshold+delta));
                break;
            case 8:
                boolean enabled=!ToolSwitch.CAMERA.enabled() && draft.actions.contains(ToolSettings.Action.CAMERA);
                try { draft.saveFromMenu(ToolSwitch.CAMERA); }
                catch (IOException | RuntimeException ex) { failed = true; return; }
                dev.rlcraftceaddons.ceqol.client.BindingReminder.afterSave(parent,QuickActions.key(ToolSettings.Action.CAMERA),enabled);
                return;
            case 10: mc.displayGuiScreen(new dev.rlcraftceaddons.ceqol.client.ShortcutScreen(this,QuickActions.key(ToolSettings.Action.CAMERA)));return;
            case 9: mc.displayGuiScreen(parent); return;
            default: return;
        }
        refresh();
    }

    @Override protected void keyTyped(char ch,int key) throws IOException {
        if (key==Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else super.keyTyped(ch,key);
    }

    @Override public void drawScreen(int mx,int my,float partial) {
        drawDefaultBackground();
        if (small) {
            drawCenteredString(fontRenderer,I18n.format("ceqol.config.window_small"),width/2,height/2,0xffffff);
        } else {
            drawCenteredString(fontRenderer,I18n.format("ceqol.tools.camera.title"),width/2,top+3,0xffffff);
            int color = draft.blockLowHealth ? 0xffffff : 0x999999;
            drawString(fontRenderer,ConfigButton.fit(fontRenderer,text(4),span-104),left+5,y(4)+5,color);
            drawCenteredString(fontRenderer,draft.healthThreshold+"%",left+span-48,y(4)+5,color);
            if (failed) drawCenteredString(fontRenderer,I18n.format("ceqol.config.save_failed"),width/2,y(6),0xff7777);
        }
        super.drawScreen(mx,my,partial);
        if (small || mx<left || mx>=left+span) return;
        for (int i=0; i<KEYS.length; i++) if (my>=y(i) && my<y(i)+18) {
            String key = i==0 ? "help.CAMERA" : KEYS[i]+".tip";
            GuiUtils.drawHoveringText(Arrays.asList(I18n.format("ceqol.tools."+key).replace("\\n","\n").split("\n")),
                    mx,my,width,height,Math.min(220,width-24),fontRenderer);
            break;
        }
    }
}
