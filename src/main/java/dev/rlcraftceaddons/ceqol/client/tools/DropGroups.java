package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.lwjgl.input.Keyboard;
import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import static dev.rlcraftceaddons.ceqol.client.tools.DropScreen.tr;
import dev.rlcraftceaddons.ceqol.client.tools.DropDetail.Group;
import dev.rlcraftceaddons.ceqol.client.tools.DropOptions.Extra;

final class DropGroups extends GuiScreen {
    private final DropScreen parent;
    private final DropOptions draft;
    private int top;

    DropGroups(DropScreen parent,DropOptions draft) { this.parent=parent; this.draft=draft; }

    @Override public void initGui() {
        buttonList.clear();
        int w=Math.min(304,width-16), x=(width-w)/2, half=(w-4)/2;
        top=(height-192)/2;
        for(Group group:Group.values()) {
            int i=group.ordinal();
            addButton(new ConfigButton(i,x+i%2*(half+4),top+19+i/2*21,half,19,tr(group.name())).toggle(draft.groups.contains(group)));
        }
        for(Extra f:Extra.values()) {
            int i=f.ordinal();
            addButton(new ConfigButton(10+i,x,top+93+i*21,w,19,tr(f.name())).toggle(draft.extras.contains(f)));
        }
        addButton(new ConfigButton(20,x,top+169,w,20,I18n.format("gui.done")));
    }
    @Override protected void actionPerformed(GuiButton b) {
        if(b.id==20) { mc.displayGuiScreen(parent); return; }
        if(b.id<10) {
            Group g=Group.values()[b.id];
            if(!draft.groups.remove(g)) draft.groups.add(g);
        } else {
            Extra f=Extra.values()[b.id-10];
            if(!draft.extras.remove(f)) draft.extras.add(f);
        }
        initGui();
    }
    @Override protected void keyTyped(char c,int key) {
        if(key==Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
    }
    @Override public void drawScreen(int mx,int my,float ticks) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer,tr("groups"),width/2,top+3,0xffffff);
        super.drawScreen(mx,my,ticks);
        for(GuiButton b:buttonList) if(b.isMouseOver() && b.id<20)
            GuiUtils.drawHoveringText(Collections.singletonList(tr(b.id<10?"groupHint":Extra.values()[b.id-10].name()+".tip")),
                    mx,my,width,height,Math.min(224,width-16),fontRenderer);
    }
}
