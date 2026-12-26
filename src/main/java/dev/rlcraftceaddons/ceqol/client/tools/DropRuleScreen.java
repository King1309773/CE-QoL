package dev.rlcraftceaddons.ceqol.client.tools;

import java.io.IOException;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.gui.*;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.lwjgl.input.Keyboard;
import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import dev.rlcraftceaddons.ceqol.client.tools.DropDetail.Group;
import dev.rlcraftceaddons.ceqol.client.tools.DropOptions.Rule;
import static dev.rlcraftceaddons.ceqol.client.tools.DropScreen.tr;

final class DropRuleScreen extends GuiScreen {
    private final DropPicker parent;
    private final Rule rule;
    private final DropCatalog.Row row;
    private final Consumer<DropDetail> done;
    private final Set<String> global;
    private final Map<String,String> names=new LinkedHashMap<>();
    private final List<String> qualities=new ArrayList<>();
    private Group group;
    private int level,quality,x,y,w;
    private String exact,hex,error="";
    private GuiTextField color;
    private static final String[] SWATCHES={"FFCE46","4BC8FF","C078FF","78EB77","FF6060","FFFFFF"};

    DropRuleScreen(DropPicker parent,Rule rule,DropCatalog.Row row,DropDetail d,Set<String> global,Consumer<DropDetail> done) {
        this.parent=parent; this.rule=rule; this.row=row; this.global=global; this.done=done;
        group=d.group; level=d.level; exact=d.exact; hex=String.format(Locale.ROOT,"%06X",d.color);
        names.put("",tr("any"));
        if(rule==Rule.ITEMS) {
            DropHealth.qualityKeys().forEach((id,key)->names.put(id,I18n.format(key)));
            for(String id:global) names.putIfAbsent(id,I18n.format(id));
            if(!d.quality.isEmpty()) names.putIfAbsent(d.quality,I18n.format(d.quality));
        }
        qualities.addAll(names.keySet());
        quality=qualities.indexOf(d.quality);
    }

    @Override public void initGui() {
        if(height<198 || width<232) {
            buttonList.clear();
            addButton(new ConfigButton(8,width/2-40,height-23,80,18,I18n.format("gui.cancel")));
            return;
        }
        w=Math.min(326,width-16); x=(width-w)/2; y=(height-198)/2;
        color=new GuiTextField(1,fontRenderer,x+58,y+47,62,16);
        color.setMaxStringLength(6); color.setText(hex);
        rebuild();
    }
    private ItemStack held() { return mc.player==null?ItemStack.EMPTY:mc.player.getHeldItemMainhand(); }
    private void rebuild() {
        buttonList.clear();
        int h=(w-4)/2;
        addButton(new ConfigButton(0,x,y+21,w,19,tr("group",tr(group.name()))));
        for(int i=0;i<SWATCHES.length;i++) {
            int step=(w-126)/SWATCHES.length;
            addButton(new ConfigButton(20+i,x+126+i*step,y+46,step-1,18,""));
        }
        if(rule!=Rule.QUALITY) {
            addButton(new ConfigButton(1,x,y+72,24,19,"<"));
            addButton(new ConfigButton(2,x+w-24,y+72,24,19,">"));
            String name=rule==Rule.BOOKS?tr("level",level):tr("require",names.get(qualities.get(quality)));
            addButton(new ConfigButton(3,x+27,y+72,w-54,19,name));
        }
        if(rule==Rule.ITEMS) {
            addButton(new ConfigButton(4,x,y+96,h,19,tr("useHeld"))).enabled=row.id.equals(ItemIdentity.id(held()));
            addButton(new ConfigButton(5,x+h+4,y+96,h,19,tr("useIcon"))).enabled=row.id.equals(ItemIdentity.id(row.icon));
            addButton(new ConfigButton(6,x,y+118,w,19,tr(exact.isEmpty()?"exactOff":"exactOn"))).enabled=!exact.isEmpty();
        }
        addButton(new ConfigButton(7,x,y+174,h,20,tr("keep")).primary());
        addButton(new ConfigButton(8,x+h+4,y+174,h,20,I18n.format("gui.cancel")));
    }
    @Override protected void actionPerformed(GuiButton b) {
        error="";
        if(b.id==0) group=Group.values()[(group.ordinal()+1)%Group.values().length];
        else if(b.id>=20) color.setText(hex=SWATCHES[b.id-20]);
        else if(b.id<=3) {
            int delta=(b.id==1?-1:1)*(isShiftKeyDown()?10:1);
            if(rule==Rule.BOOKS) level=b.id==3?1:Math.min(32767,Math.max(1,level+delta));
            else quality=b.id==3?0:Math.floorMod(quality+delta,qualities.size());
        } else if(b.id==4 || b.id==5) {
            ItemStack sample=b.id==4?held():row.icon;
            if(!row.id.equals(ItemIdentity.id(sample))) { error=tr("empty");return; }
            try { exact=DropDetail.fingerprint(sample); }
            catch(RuntimeException invalid) { error=tr("cannotAdd");return; }
        } else if(b.id==6) exact="";
        else if(b.id==7) {
            if(!hex.matches("[a-fA-F0-9]{6}")) { error=tr("invalidColor");return; }
            done.accept(new DropDetail(group,Integer.parseInt(hex,16),level,qualities.get(quality),exact));
            mc.displayGuiScreen(parent);return;
        } else { mc.displayGuiScreen(parent);return; }
        rebuild();
    }
    @Override protected void keyTyped(char ch,int code) {
        if(code==Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else if(color!=null && color.textboxKeyTyped(ch,code)) { hex=color.getText(); error=""; }
    }
    @Override public void updateScreen() { if(color!=null) color.updateCursorCounter(); }
    @Override protected void mouseClicked(int mx,int my,int button) throws IOException {
        if(color!=null) color.mouseClicked(mx,my,button);
        super.mouseClicked(mx,my,button);
    }
    @Override public void drawScreen(int mx,int my,float ticks) {
        drawDefaultBackground();
        if(height<198 || width<232) {
            drawCenteredString(fontRenderer,I18n.format("ceqol.config.window_small"),width/2,height/2,0xffffff);
            super.drawScreen(mx,my,ticks);
            return;
        }
        drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,row.name,w),width/2,y+5,0xffffff);
        drawString(fontRenderer,tr("color"),x+1,y+51,0xffffff);
        color.drawTextBox();
        super.drawScreen(mx,my,ticks);
        String hint=null;
        for(GuiButton b:buttonList) {
            if(b.id>=20) drawRect(b.x+4,b.y+4,b.x+b.width-4,b.y+14,0xff000000|Integer.parseInt(SWATCHES[b.id-20],16));
            if(b.isMouseOver() && b.id<=6) hint=b.id==0?"groupHint":b.id<=3?"steps":"sampleHint";
        }
        boolean narrowing=global.contains(qualities.get(quality));
        String msg=error.isEmpty()?tr(narrowing?"narrow":"confirmHint"):error;
        drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,msg,w),width/2,y+150,narrowing||!error.isEmpty()?0xffb955:0xdddddd);
        if(hint!=null) GuiUtils.drawHoveringText(Collections.singletonList(tr(hint)),mx,my,width,height,Math.min(228,width-16),fontRenderer);
    }
}
