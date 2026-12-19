package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import java.io.IOException;
import java.util.Locale;
import net.minecraft.client.gui.*;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;

/** Child of the performance page. Only Done merges edits into its unsaved draft. */
final class MobDisplayScreen extends GuiScreen {
    private static final MobOptions.Layer[] TYPES=MobOptions.Layer.values();
    private static final MobOptions.Priority[] ORDERS=MobOptions.Priority.values();
    private static final int[] PALETTE={0x55ffff,0xffc23a,0xd36aff,0xff5555,0x55ff55,0x5599ff,0xffffff};
    private final GuiScreen parent;
    private final MobOptions target, draft=new MobOptions();
    private GuiTextField color;
    private int type, left, top, span, row;
    private boolean error, captured, repeat, small;

    MobDisplayScreen(GuiScreen parent,MobOptions target) {
        this.parent=parent;
        this.target=target;
        draft.copyFrom(target);
    }

    private MobOptions.Display current() { return draft.display.get(TYPES[type]); }
    private String tr(String key,Object... args) { return I18n.format("ceqol.tools.mobs."+key,args); }
    private int y(int i) { return top+21+row*i; }
    private ConfigButton button(int id,int x,int y,int w,String label) {
        return addButton(new ConfigButton(id,x,y,w,18,label));
    }
    private String hex(int value) { return String.format(Locale.ROOT,"%06X",value); }

    @Override public void initGui() {
        if (!captured) {
            captured=true;
            repeat=Keyboard.areRepeatEventsEnabled();
            Keyboard.enableRepeatEvents(true);
        }
        small=width<258 || height<200;
        span=Math.min(width-16,348);
        left=(width-span)/2;
        row=Math.min(26,(height-52)/7);
        top=Math.max(0,(height-48-7*row)/2);
        if (!small) {
            String previous=color==null?hex(current().color):color.getText();
            color=new GuiTextField(0,fontRenderer,left+span-75,y(2)+1,74,16);
            color.setMaxStringLength(6);
            color.setText(previous);
        }
        buttons();
    }

    private void buttons() {
        buttonList.clear();
        if (small) {
            button(1,width/2-40,Math.max(0,height-22),80,I18n.format("gui.cancel"));
            return;
        }
        int third=(span-8)/3, half=(span-4)/2;
        for (int i=0;i<TYPES.length;i++)
            button(10+i,left+i*(third+4),y(0),third,tr(TYPES[i].key)).selected(i==type);
        MobOptions.Display d=current();
        button(20,left,y(1),third,tr("shortBox")).toggle(d.box);
        button(21,left+third+4,y(1),third,tr("shortLabel")).toggle(d.label);
        button(22,left+span-third,y(1),third,tr("shortGlow")).toggle(d.glow);
        int step=(span+3)/PALETTE.length;
        for (int i=0;i<PALETTE.length;i++) button(30+i,left+i*step,y(3),step-3,"");
        button(23,left,y(4),span,tr("priority",tr("order."+draft.priority.name())));
        button(24,left,y(5),span,tr("resetType"));
        button(0,left,y(7),half,I18n.format("gui.done")).primary();
        button(1,left+half+4,y(7),half,I18n.format("gui.cancel"));
    }

    private int rgb() {
        String text=color.getText();
        if (text.length()!=6) return -1;
        int n=0;
        for (int i=0;i<6;i++) {
            int v=Character.digit(text.charAt(i),16);
            if (v<0) return -1;
            n=n*16+v;
        }
        return n;
    }

    @Override protected void actionPerformed(GuiButton b) {
        if (b.id==1) { mc.displayGuiScreen(parent); return; }
        MobOptions.Display d=current();
        if (b.id==0 || b.id>=10 && b.id<13) {
            if (rgb()<0) { error=true; return; }
            d.color=rgb();
            if (b.id==0) {
                target.copyFrom(draft);
                mc.displayGuiScreen(parent);
                return;
            }
            type=b.id-10;
            color.setText(hex(current().color));
        } else if (b.id==20) d.box=!d.box;
        else if (b.id==21) d.label=!d.label;
        else if (b.id==22) d.glow=!d.glow;
        else if (b.id==23) draft.priority=ORDERS[(draft.priority.ordinal()+1)%ORDERS.length];
        else if (b.id==24) {
            d.copyFrom(new MobOptions.Display(TYPES[type].defaultColor));
            color.setText(hex(d.color));
        } else if (b.id>=30) color.setText(hex(PALETTE[b.id-30]));
        error=false;
        buttons();
    }

    @Override public void drawScreen(int mx,int my,float ticks) {
        drawDefaultBackground();
        if (small) {
            drawCenteredString(fontRenderer,I18n.format("ceqol.config.window_small"),width/2,height/2,0xffffff);
            super.drawScreen(mx,my,ticks);
            return;
        }
        drawCenteredString(fontRenderer,tr("byType"),width/2,top+4,0xffffff);
        drawString(fontRenderer,ConfigButton.fit(fontRenderer,tr("boxColor"),span-109),left,y(2)+5,0xdddddd);
        int value=rgb();
        if (value>=0) drawRect(left+span-101,y(2)+2,left+span-83,y(2)+16,0xff000000|value);
        color.drawTextBox();
        String hint=error?tr("invalidColor"):tr("masterHint");
        drawString(fontRenderer,ConfigButton.fit(fontRenderer,hint,span),left,y(6)+5,error?0xff6666:0xffdf90);
        super.drawScreen(mx,my,ticks);
        for (GuiButton b:buttonList) {
            if (b.id>=30)
                drawRect(b.x+4,b.y+4,b.x+b.width-4,b.y+14,0xff000000|PALETTE[b.id-30]);
        }
        for (GuiButton b:buttonList) if (b.isMouseOver()) {
            String tip=null;
            if (b.id>=30) tip="#"+hex(PALETTE[b.id-30]);
            else if (b.id>=20 && b.id<=22) {
                boolean master=b.id==20?draft.boxes:b.id==21?draft.labels:draft.glow;
                tip=tr(master?"masterOn":"masterOff",b.displayString);
            } else if (b.id==23) tip=tr("priorityHint");
            else if (b.id==0) tip=tr("draftHint");
            if (tip!=null) drawHoveringText(fontRenderer.listFormattedStringToWidth(tip,Math.min(200,span)),mx,my);
            break;
        }
    }

    @Override protected void mouseClicked(int x,int y,int button) throws IOException {
        if (!small) color.mouseClicked(x,y,button);
        super.mouseClicked(x,y,button);
    }
    @Override protected void keyTyped(char ch,int key) throws IOException {
        if (key==Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(parent); return; }
        if (!small && color.textboxKeyTyped(ch,key)) { error=false; return; }
        super.keyTyped(ch,key);
    }
    @Override public void updateScreen() { if (!small) color.updateCursorCounter(); }
    @Override public void onGuiClosed() {
        if (captured) Keyboard.enableRepeatEvents(repeat);
        captured=false;
        super.onGuiClosed();
    }
}
