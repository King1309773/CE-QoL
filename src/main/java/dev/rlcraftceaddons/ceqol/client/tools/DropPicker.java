package dev.rlcraftceaddons.ceqol.client.tools;

import java.io.IOException;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import static dev.rlcraftceaddons.ceqol.client.tools.DropScreen.tr;
import static dev.rlcraftceaddons.ceqol.client.tools.DropOptions.Rule;
import static dev.rlcraftceaddons.ceqol.client.tools.DropCatalog.Row;

/** Checkboxes are keyed by registry ID so selection survives filtering and paging. */
public final class DropPicker extends GuiScreen {
    private final DropScreen parent;
    private final DropOptions options;
    private final Rule rule;
    private final Set<String> selected;
    private final Map<String,DropDetail> edits=new HashMap<>();
    private DropCatalog catalog;
    private DropCatalog.Matches matches;
    private int generation;
    private List<Row> hits;
    private GuiTextField search;
    private boolean only, small, captured, repeat;
    private int x,y,w,rows,page,footer;
    private String error="",query="";

    DropPicker(DropScreen parent,DropOptions options,Rule rule) {
        this.parent=parent;
        this.options=options;
        this.rule=rule;
        selected=new LinkedHashSet<>(options.rules.get(rule));
        openCatalog();
    }

    private void openCatalog() {
        generation=DropCatalogCache.INSTANCE.version();
        catalog=DropCatalogCache.INSTANCE.open(rule,selected);
    }

    @Override public void initGui() {
        buttonList.clear();
        small=width<250 || height<160;
        if(small) {
            addButton(new ConfigButton(201,width/2-40,height-23,80,18,I18n.format("gui.cancel")));
            return;
        }
        if(!captured) {
            repeat=Keyboard.areRepeatEventsEnabled();
            captured=true;
            Keyboard.enableRepeatEvents(true);
        }
        w=Math.min(width-16,392);
        rows=Math.min(16,(height-112)/22);
        x=(width-w)/2;
        y=(height-rows*22-102)/2;
        footer=y+44+rows*22;
        search=new GuiTextField(0,fontRenderer,x+2,y+20,w-104,16);
        search.setMaxStringLength(96);
        search.setText(query);
        search.setFocused(true);
        refresh();
    }
    @Override public void onGuiClosed() {
        if(captured) Keyboard.enableRepeatEvents(repeat);
        captured=false;
    }

    private int pages() { return Math.max(1,(hits.size()+rows-1)/rows); }
    private void refresh() {
        matches=catalog.search(query,selected,only);
        hits=matches.hits;
        page=Math.min(page,pages()-1);
        rebuild();
    }
    private void rebuild() {
        buttonList.clear();
        addButton(new ConfigButton(202,x+w-96,y+19,96,18,tr("selected",selected.size())).toggle(only));
        boolean all=true;
        for(int i=0;i<rows && page*rows+i<hits.size();i++) {
            Row row=hits.get(page*rows+i);
            boolean on=selected.contains(row.id);
            all&=on;
            addButton(new ConfigButton(i,x+22,y+42+i*22,w-72,20,row.name+"  §7"+row.mod).toggle(on));
            addButton(new ConfigButton(300+i,x+w-48,y+42+i*22,48,20,tr("edit")));
        }
        addButton(new ConfigButton(203,x,footer,24,18,"<")).enabled=page>0;
        addButton(new ConfigButton(204,x+w-24,footer,24,18,">")).enabled=page+1<pages();
        addButton(new ConfigButton(205,x+28,footer,w-56,18,tr(all && !hits.isEmpty()?"unpage":"page",page+1,pages()))).enabled=!hits.isEmpty();
        int half=(w-4)/2;
        addButton(new ConfigButton(200,x,footer+36,half,19,tr("apply",selected.size())).primary());
        addButton(new ConfigButton(201,x+half+4,footer+36,half,19,I18n.format("gui.cancel")));
    }
    private void flip(int direction) {
        page=Math.max(0,Math.min(page+direction,pages()-1));
        rebuild();
    }

    @Override protected void actionPerformed(GuiButton b) {
        error="";
        if(b.id>=300) {
            Row row=hits.get(page*rows+b.id-300);
            mc.displayGuiScreen(new DropRuleScreen(this,rule,row,edits.getOrDefault(row.id,options.detail(rule,row.id)),
                    options.rules.get(Rule.QUALITY),d->{ edits.put(row.id,d); selected.add(row.id); }));
            return;
        }
        switch(b.id) {
            case 201: mc.displayGuiScreen(parent);return;
            case 200:
                try { options.apply(rule,selected,edits); }
                catch(IllegalArgumentException limit) { error=tr("limit");return; }
                mc.displayGuiScreen(parent);return;
            case 202: only=!only;page=0;refresh();return;
            case 203: flip(-1);return;
            case 204: flip(1);return;
            case 205:
                Set<String> visible=new LinkedHashSet<>();
                for(int i=page*rows;i<Math.min((page+1)*rows,hits.size());i++) visible.add(hits.get(i).id);
                if(selected.containsAll(visible)) selected.removeAll(visible); else selected.addAll(visible);
                break;
            default:
                String id=hits.get(page*rows+b.id).id;
                if(!selected.remove(id)) selected.add(id);
        }
        if(only) refresh(); else rebuild();
    }

    @Override protected void keyTyped(char ch,int code) {
        if(code==Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(parent);return; }
        if(small) return;
        if(code==Keyboard.KEY_PRIOR || code==Keyboard.KEY_NEXT) { flip(code==Keyboard.KEY_PRIOR?-1:1);return; }
        if(search.textboxKeyTyped(ch,code)) changed();
    }
    private void changed() {
        if(search.getText().equals(query)) return;
        query=search.getText();
        page=0;
        error="";
        refresh();
    }
    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int delta=Mouse.getEventDWheel();
        if(!small && delta!=0) flip(delta>0?-1:1);
    }
    @Override protected void mouseClicked(int mx,int my,int button) throws IOException {
        if(!small) {
            search.mouseClicked(mx,my,button);
            if(button==1 && search.isFocused()) {search.setText("");changed();}
            if(button==0 && mx>=x && mx<x+22 && my>=y+42 && my<footer-2) {
                int i=(my-y-42)/22;
                if(page*rows+i<hits.size()) {
                    actionPerformed(buttonList.get(2*i+1));
                    return;
                }
            }
        }
        super.mouseClicked(mx,my,button);
    }
    @Override public void updateScreen() {
        if(small) return;
        search.updateCursorCounter();
        changed();
        if(generation!=DropCatalogCache.INSTANCE.version()) {
            openCatalog();
            refresh();
        }
        if(catalog.loading()) {
            int before=hits.size();
            catalog.advance(matches);
            if(!catalog.loading()) DropCatalogCache.INSTANCE.remember(catalog,generation);
            if(before!=hits.size()) rebuild();
        }
    }

    @Override public void drawScreen(int mx,int my,float partial) {
        drawDefaultBackground();
        if(small) {
            drawCenteredString(fontRenderer,I18n.format("ceqol.config.window_small"),width/2,height/2,0xffffff);
            super.drawScreen(mx,my,partial);
            return;
        }
        drawRect(x-5,y-3,x+w+5,footer+59,0xDF171717);
        drawCenteredString(fontRenderer,tr("results",tr(rule.name()),hits.size())+(catalog.loading()?" ...":""),width/2,y+4,0xffffff);
        search.drawTextBox();
        if(query.isEmpty()) drawString(fontRenderer,ConfigButton.fit(fontRenderer,tr("search"),search.width-12),x+10,y+24,0x999999);
        super.drawScreen(mx,my,partial);
        if(hits.isEmpty()) drawCenteredString(fontRenderer,tr(catalog.loading()?"loading":"none"),width/2,y+50,0xcccccc);
        Row hover=null;
        RenderHelper.enableGUIStandardItemLighting();
        try {
            for(int i=0;i<rows && page*rows+i<hits.size();i++) {
                Row row=hits.get(page*rows+i);
                int top=y+42+i*22;
                if(!row.icon.isEmpty()) itemRender.renderItemAndEffectIntoGUI(row.icon,x+1,top+2);
                if(mx>=x && mx<x+w && my>=top && my<top+20) hover=row;
            }
        } finally { RenderHelper.disableStandardItemLighting(); }
        String hint=error.isEmpty()?tr("listHint"):error;
        drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,hint,w),width/2,footer+23,error.isEmpty()?0xcccccc:0xff9999);
        if(hover!=null) {
            DropDetail d=edits.getOrDefault(hover.id,options.detail(rule,hover.id));
            List<String> lines=new ArrayList<>(Arrays.asList(hover.name,"§7"+hover.mod,
                "§b"+hover.id,tr("group",tr(d.group.name()))));
            if(rule==Rule.BOOKS) lines.add(tr("level",d.level));
            if(!d.quality.isEmpty()) lines.add(tr("require",I18n.format(d.quality)));
            if(rule==Rule.ITEMS) lines.add(tr(d.exact.isEmpty()?"sameId":"exactOn"));
            lines.add(tr("editHint"));
            GuiUtils.drawHoveringText(lines,mx,my,width,height,Math.min(w,240),fontRenderer);
        }
    }
}
