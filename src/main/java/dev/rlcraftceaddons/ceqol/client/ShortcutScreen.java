package dev.rlcraftceaddons.ceqol.client;

import com.northwestwind.forgeautofish.keybind.KeyBinds;
import dev.rlcraftceaddons.ceqol.client.SettingsChangesScreen.Line;
import dev.rlcraftceaddons.visualcontrols.binding.BindingEditor;
import dev.rlcraftceaddons.visualcontrols.binding.ShortcutCheck;
import dev.rlcraftceaddons.visualcontrols.client.CaptureSession;
import java.io.IOException;
import java.util.*;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** A focused view of the registered CE QoL shortcuts. Changes are separate from tool drafts. */
public final class ShortcutScreen extends GuiScreen {
    private final GuiScreen parent;
    private final CaptureSession capture = new CaptureSession();
    private final KeyBinding focus;
    private BindingEditor editor;
    private List<ShortcutCheck> rows;
    private ShortcutCheck editing;
    private int page, size, left, span, top, keyX, keyWidth, step;
    private String status;

    public ShortcutScreen(GuiScreen parent, KeyBinding focus) {
        this.parent = parent;
        this.focus = focus;
    }

    static String tr(String key, Object... args) { return I18n.format("ceqol.keys." + key, args); }

    private static String name(KeyBinding key) {
        if (key == KeyBinds.autofish) return tr("fish");
        return I18n.format(key.getKeyDescription());
    }

    static String summary(List<ShortcutCheck> rows) {
        int count = 0;
        for (ShortcutCheck row : rows) if (!row.conflicts.isEmpty()) count++;
        return count == 0 ? tr("clear") : tr("count", count);
    }

    private String otherName(KeyBinding other) {
        return name(other) + "  ·  " + I18n.format(other.getKeyCategory());
    }

    @Override public void initGui() {
        boolean first = editor == null;
        if (first) editor = new BindingEditor(() -> mc.gameSettings.keyBindings, () -> mc.gameSettings.saveOptions());
        capture.cancel();
        editing = null;
        rows = ShortcutCheck.scan(mc.gameSettings.keyBindings);
        span = Math.min(width - 14, 364);
        left = (width - span) / 2;
        size = Math.max(1, Math.min(8, (height - 82) / 21));
        step = Math.min(25, (height - 82) / size);
        top = Math.max(0, (height - size * step - 82) / 2);
        keyWidth = Math.min(86, span / 4);
        keyX = left + span - 2 * keyWidth - 4;
        if (first && focus != null) {
            for (int i=0;i<rows.size();i++) if (rows.get(i).binding == focus) page = i / size;
        }
        page = Math.min(page, pages()-1);
        rebuild();
    }

    private int pages() { return Math.max(1, (rows.size()+size-1)/size); }
    private int y(int i) { return top + 39 + step * (i-page*size); }
    private boolean small() { return width < 176 || height < 130; }

    private void rebuild() {
        buttonList.clear();
        if (small()) {
            int w = Math.min(100, width);
            addButton(new ConfigButton(0,(width-w)/2,Math.max(0,height-22),w,20,I18n.format("gui.back")));
            return;
        }
        for (int i=page*size; i<Math.min(rows.size(),(page+1)*size); i++) {
            ShortcutCheck row = rows.get(i);
            String key = row.originalCode == 0 ? I18n.format("ceqol.tools.unbound") : row.binding.getDisplayName();
            ConfigButton b = addButton(new ConfigButton(100+i,keyX,y(i),keyWidth,18,editing==row?"> ... <":key));
            if (focus == row.binding || editing == row) b.selected(true);
            if (!row.conflicts.isEmpty()) b.packedFGColour = 0xffc05a;
            if (row.suggestion != 0) addButton(new ConfigButton(200+i,keyX+keyWidth+4,y(i),keyWidth,18,
                    tr("use",row.modifier.getLocalizedComboName(row.suggestion))));
        }
        int bottom = top + size*step + 56;
        int w = (span-4)/2;
        addButton(new ConfigButton(1,left,bottom,w,20,tr("undo"))).enabled = editor.canUndo();
        addButton(new ConfigButton(0,left+w+4,bottom,span-w-4,20,
                I18n.format(editing==null?"gui.done":"gui.cancel"))).primary();
        if (pages()>1) {
            addButton(new ConfigButton(2,left,top+2,20,16,"<")).enabled = page>0;
            addButton(new ConfigButton(3,left+span-20,top+2,20,16,">")).enabled = page+1<pages();
        }
        if (editing!=null) for (GuiButton b:buttonList) if (b.id!=0) b.enabled=false;
    }

    @Override public void drawScreen(int mx,int my,float ticks) {
        drawDefaultBackground();
        if (small()) {
            drawCenteredString(fontRenderer,I18n.format("ceqol.config.window_small"),width/2,height/2-10,0xffffff);
            super.drawScreen(mx,my,ticks);
            return;
        }
        String title = tr("title") + (pages()>1 ? "  "+(page+1)+"/"+pages() : "");
        drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,title,span-44),width/2,top+6,0xffffff);
        String info = editing!=null ? tr("record") : status!=null ? status : summary(rows);
        drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,info,span),width/2,top+23,0xffd084);
        int hover = -1;
        for (int i=page*size;i<Math.min(rows.size(),(page+1)*size);i++) {
            ShortcutCheck row=rows.get(i);
            boolean conflict=!row.conflicts.isEmpty();
            String label=(conflict?"!  ":"")+name(row.binding);
            drawString(fontRenderer,ConfigButton.fit(fontRenderer,label,keyX-left-4),left,y(i)+5,
                    conflict?0xffc05a:row.binding==focus?0xffff90:0xffffff);
            if (row.suggestion==0) drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,
                    conflict?tr("manual"):row.originalCode==0?"–":tr("ok"),keyWidth-2),
                    keyX+keyWidth+4+keyWidth/2,y(i)+5,0xaaaaaa);
            if (mx>=left && mx<left+span && my>=y(i) && my<y(i)+18) hover=i;
        }
        drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,tr("hint"),span),
                width/2,top+size*step+40,0xcccccc);
        super.drawScreen(mx,my,ticks);
        if (editing==null && hover>=0) {
            ShortcutCheck row=rows.get(hover);
            List<String> tip=new ArrayList<>();
            tip.add(name(row.binding)+"  "+row.binding.getDisplayName());
            for (int i=0;i<Math.min(4,row.conflicts.size());i++) tip.add("§6! "+otherName(row.conflicts.get(i)));
            if (row.conflicts.size()>4) tip.add(I18n.format("visualcontrols.more",row.conflicts.size()-4));
            if (row.suggestion!=0) tip.add("§a"+tr("use",row.modifier.getLocalizedComboName(row.suggestion)));
            tip.add("§7"+tr("scope"));
            GuiUtils.drawHoveringText(tip,mx,my,width,height,Math.min(230,width-20),fontRenderer);
        }
    }

    @Override protected void actionPerformed(GuiButton b) {
        if (!b.enabled) return;
        status=null;
        if (b.id==0) { mc.displayGuiScreen(parent); return; }
        if (b.id==1) {
            try { status=tr(editor.undo()?"undone":"changed"); }
            catch (RuntimeException ex) { status=I18n.format("ceqol.config.save_failed"); }
            initGui();
        } else if (b.id==2 || b.id==3) {
            page += b.id==2?-1:1;
            rebuild();
        } else if (b.id>=200) {
            ShortcutCheck row=rows.get(b.id-200);
            confirm(row,row.suggestion,row.modifier,true);
        } else if (b.id>=100) {
            editing=rows.get(b.id-100);
            capture.begin();
            rebuild();
        }
    }

    private void confirm(ShortcutCheck row,int code,KeyModifier modifier,boolean suggested) {
        if (!Arrays.asList(mc.gameSettings.keyBindings).contains(row.binding)) {
            status=tr("changed"); initGui(); return;
        }
        List<KeyBinding> hits=editor.conflictsFor(row.binding,code,modifier);
        List<Line> lines=new ArrayList<>();
        lines.add(new Line(name(row.binding)+"  "+row.binding.getDisplayName()+" → "+modifier.getLocalizedComboName(code),0xffffff));
        if (hits.isEmpty()) {
            for (KeyBinding other:row.conflicts) lines.add(new Line(tr("keep",name(other),other.getDisplayName()),0xcccccc));
        } else {
            lines.add(new Line(tr("warning"),0xffb452));
            for (KeyBinding other:hits) lines.add(new Line(otherName(other),0xffcd80));
        }
        lines.add(new Line(tr("scope"),0xaaaaaa));
        mc.displayGuiScreen(new SettingsChangesScreen(this,lines,tr("confirm"),tr("separate"),
                tr(hits.isEmpty()?"apply":"share"),I18n.format("gui.cancel"),"",()->{
            try {
                boolean saved=row.apply(mc.gameSettings.keyBindings,editor,code,modifier,hits,suggested);
                status=saved?tr("saved",name(row.binding),row.binding.getDisplayName()):tr("changed");
                if(saved) {
                    String description=row.binding.getKeyDescription();
                    if(row.binding==KeyBinds.autofish) NavigationState.changed("FISHING_KEY");
                    else switch(description) {
                        case "ceqol.tools.drops.key": NavigationState.changed("DROP_HIGHLIGHT");break;
                        case "ceqol.tools.lock.key": NavigationState.changed("ITEM_LOCK");break;
                        case "ceqol.tools.key": NavigationState.changed("CONTAINER_GLOW");break;
                        case "ceqol.tools.PLAN": NavigationState.changed("PLAN_BOOKS");break;
                        case "ceqol.tools.POINT": NavigationState.changed("QUICK_POINT");break;
                        case "ceqol.tools.CAMERA": NavigationState.changed("CAMERA");break;
                        case "key.ceqol.performance": NavigationState.changed("PERF_HUD");break;
                        case "key.ceqol.mob_drops": NavigationState.changed("MOB_DROP_SHORTCUT");break;
                        default:break;
                    }
                }
            } catch (RuntimeException ex) { status=I18n.format("ceqol.config.save_failed"); }
            mc.displayGuiScreen(this);
        }));
    }

    private void handle(CaptureSession.Result input) {
        if (input.kind==CaptureSession.Kind.WAIT) return;
        ShortcutCheck row=editing;
        editing=null;
        if (input.kind==CaptureSession.Kind.APPLY) confirm(row,input.keyCode,input.modifier,false);
        else rebuild();
    }

    @Override protected void mouseClicked(int x,int y,int button) throws IOException {
        if (editing==null) { super.mouseClicked(x,y,button); return; }
        mouseHandled=true;
        for (GuiButton b:buttonList) if (b.id==0 && button==0 && b.mousePressed(mc,x,y)) {
            capture.cancel(); editing=null; rebuild(); return;
        }
        handle(capture.mouseDown(button,KeyModifier.getActiveModifier()));
    }

    @Override public void handleKeyboardInput() throws IOException {
        if (editing==null) { super.handleKeyboardInput(); return; }
        keyHandled=true;
        if (!Keyboard.isRepeatEvent()) handle(Keyboard.getEventKeyState()
                ? capture.keyDown(Keyboard.getEventKey(),KeyModifier.getActiveModifier())
                : capture.keyUp(Keyboard.getEventKey()));
    }

    @Override protected void keyTyped(char c,int key) {
        if (editing!=null) handle(capture.keyDown(key,KeyModifier.getActiveModifier()));
        else if (key==Keyboard.KEY_ESCAPE && !Keyboard.isRepeatEvent()) mc.displayGuiScreen(parent);
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        if (editing==null && mc.currentScreen==this && Mouse.getEventDWheel()!=0) {
            page=Math.max(0,Math.min(pages()-1,page+(Mouse.getEventDWheel()<0?1:-1)));
            rebuild();
        }
    }
}
