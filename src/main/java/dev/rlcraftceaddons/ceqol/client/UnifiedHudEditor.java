package dev.rlcraftceaddons.ceqol.client;

import com.northwestwind.forgeautofish.AutoFishSettings;
import dev.rlcraftceaddons.ceqol.CEQoL;
import dev.rlcraftceaddons.sdtemperaturehud.SDTemperatureHud;
import dev.rlcraftceaddons.sdtemperaturehud.client.*;
import dev.rlcraftceaddons.sdtemperaturehud.client.layout.*;
import dev.rlcraftceaddons.sdtemperaturehud.config.HudConfigNormalizer;
import dev.rlcraftceaddons.sdtemperaturehud.temperature.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** Shared layout editor. Every preview uses drafts; only Save commits. */
public final class UnifiedHudEditor extends GuiScreen {
    private static final int FISHING_PANEL = 2;
    private static final String FISHING_PREVIEW = "low_durability";
    private static final int FIRST_PANEL_BUTTON = 3;
    private static final int GUIDES = 6, AVOID = 7, HELP = 8, LOCK = 9;
    private final boolean[] locked = new boolean[PANEL_KEYS.length];
    private static final String[] PANEL_KEYS = {"compact", "analysis", "fishing"};
    private final GuiScreen parent;
    private final HudSettings base=HudSettings.current();
    private TemperatureHudRenderer renderer;
    private HudEditorSession session;
    private TemperatureSnapshot preview;
    private TemperatureHudRenderer.CompactPanel compact;
    private TemperatureHudRenderer.AnalysisPanel analysis;
    private HudSettings previewSettings;
    private HudLayoutState previewCompact,previewAnalysis;
    private int cw,ch,aw,ah,selected,dragX,dragY,lastDragX,lastDragY;
    private boolean dragging,closed,compactWindow,failed;
    private Object textContext;
    private String title,hint,fineHint,historyHint,example,emptyAnalysis;
    private boolean guides = true, helpOpen;
    private List<HudReferenceAreas> references = Collections.emptyList();
    private int refreshTicks, noticeTicks;
    private String notice;
    public UnifiedHudEditor(GuiScreen parent){this.parent=parent;}
    private String tr(String key){return I18n.format("ceqol.hud."+key);}
    @Override public void initGui() {
        if(closed)return;
        if(renderer==null)renderer=new TemperatureHudRenderer(mc);
        measure();
        if(session==null)session=new HudEditorSession(base,new FishingHudLayout(AutoFishSettings.hudX,
            AutoFishSettings.hudBottom,AutoFishSettings.hudScale),width,height,cw,ch,aw,ah);
        else finishDrag();
        buttonList.clear();compactWindow=width<280 || height<180;
        int y=Math.max(0,height-24);
        if(!compactWindow) {
            addButton(new ConfigButton(0,width/2-134,y,80,20,I18n.format("ceqol.config.save")).primary());
            addButton(new ConfigButton(2,width/2-50,y,100,20,tr("reset")));
            int panelButtonWidth = 86;
            int selectorLeft = (width - (3 * panelButtonWidth + 8)) / 2;
            for (int i = 0; i < PANEL_KEYS.length; ++i) {
                addButton(new ConfigButton(FIRST_PANEL_BUTTON + i, selectorLeft + i * (panelButtonWidth + 4),
                    17, panelButtonWidth, 18, ""));
            }
            int toolsY = 38;
            addButton(new ConfigButton(GUIDES, selectorLeft, toolsY, 86, 17, tr("guides")).toggle(guides));
            addButton(new ConfigButton(AVOID, selectorLeft + 90, toolsY, 86, 17, tr("avoid")));
            addButton(new ConfigButton(LOCK, selectorLeft + 180, toolsY, 53, 17, tr("lock")));
            addButton(new ConfigButton(HELP, selectorLeft + 236, toolsY, 30, 17, "?"));
            refreshAreas();
            updatePanelButtons();
        }
        addButton(new ConfigButton(1,compactWindow?Math.max(0,(width-80)/2):width/2+54,y,80,20,I18n.format("gui.cancel")));
    }
    private void measure() {
        Object context=HudRenderContext.current(mc);
        if(textContext!=context) {
            textContext=context;title=tr("title");hint=tr("hint");fineHint=tr("fine_hint");
            example=tr("example");emptyAnalysis=tr("empty_analysis");
            historyHint = I18n.format("ceqol.hud.history_hint", Minecraft.IS_RUNNING_ON_MAC ? "\u2318" : "Ctrl");
            updatePanelButtons();
        }
        TemperatureSnapshot live=SDTemperatureHud.currentSnapshot();
        if(live==null) {
            if(preview==null || !preview.isAvailable())preview=TemperatureSnapshot.withAnalysis(11,new TemperatureBreakdown(11,1,-1,2,0,13));
        }else if(!live.isAvailable() || live.hasBreakdown() || !live.hasTargetTemperature())preview=live;
        else {
            int body=live.getBodyTemperature(),target=live.hasTargetTemperature()?live.getTargetTemperature():body;
            TemperatureSnapshot fallback=TemperatureSnapshot.withAnalysis(body,new TemperatureBreakdown(body,0,0,0,0,target));
            if(!fallback.equals(preview))preview=fallback;
        }
        compact=renderer.measureCompact(preview,base);analysis=renderer.measureAnalysis(preview,base);
        cw=compact.getWidth();ch=compact.getHeight();
        aw=analysis==null?Math.max(96,fontRenderer.getStringWidth(emptyAnalysis)+8):analysis.getWidth();
        ah=analysis==null?16:analysis.getHeight();
    }
    private HudPanel panel(){return selected==1?HudPanel.ANALYSIS:HudPanel.COMPACT;}
    private int panelWidth(){return selected==1?aw:cw;}
    private int panelHeight(){return selected==1?ah:ch;}
    private int fishingTextWidth() {
        return FishingStatusHud.measure(FISHING_PREVIEW,width,session.fishing().scale()).width;
    }
    private HudBounds boundsFor(int which) {
        if(which==FISHING_PANEL)return session.fishing().bounds(width,height,fishingTextWidth(),fontRenderer.FONT_HEIGHT);
        return session.temperature().bounds(which==1?HudPanel.ANALYSIS:HudPanel.COMPACT,width,height,which==1?aw:cw,which==1?ah:ch);
    }
    private void selectPanel(int which) {
        finishDrag();
        noticeTicks = 0;
        selected = which;
        if (selected != FISHING_PANEL) session.temperature().select(panel());
        updatePanelButtons();
    }

    private void refreshAreas() {
        references = HudReferenceAreas.read(mc, width, height);
        refreshTicks = 10;
    }

    @Override public void updateScreen() {
        if (noticeTicks > 0) noticeTicks--;
        if (!closed && !compactWindow && guides && --refreshTicks <= 0) refreshAreas();
    }

    private void toggleGuides() {
        noticeTicks = 0;
        guides = !guides;
        if (guides) refreshAreas();
        for (GuiButton control : buttonList) {
            if (control.id == GUIDES) ((ConfigButton)control).toggle(guides);
        }
    }

    private void toggleLock() {
        finishDrag();
        locked[selected] = !locked[selected];
        notice = tr(locked[selected] ? "locked" : "unlocked");
        noticeTicks = 40;
        updatePanelButtons();
    }

    private void avoidOverlap() {
        if (locked[selected]) return;
        finishDrag();
        refreshAreas();
        HudBounds from = boundsFor(selected);
        List<HudBounds> blockers = new ArrayList<>();
        for (HudReferenceAreas area : references) blockers.add(area.bounds);
        for (int i = 0; i < PANEL_KEYS.length; i++) if (i != selected) blockers.add(boundsFor(i));
        HudBounds to = HudAvoidance.nearest(from, blockers, width, height);
        if (to == null) notice = tr("no_space");
        else if (to.equals(from)) notice = tr("clear");
        else {
            moveSelected(to.getX() - from.getX(), to.getY() - from.getY());
            notice = tr("moved");
        }
        noticeTicks = 40;
    }

    private boolean drawAreas(HudBounds selectedBox) {
        boolean overlap = false;
        for (HudReferenceAreas area : references) {
            HudBounds b = area.bounds;
            boolean collision = HudAvoidance.overlaps(selectedBox, b);
            overlap |= collision;
            int x = b.getX(), y = b.getY();
            drawRect(x, y, x + b.getWidth(), y + b.getHeight(), collision ? 0x50BB4326 : 0x384E93AF);
            outline(b, collision ? 0xFFFF9669 : 0xAA8BBCCE);
            String label = ConfigButton.fit(fontRenderer, tr("area." + area.key), b.getWidth() - 4);
            drawCenteredString(fontRenderer, label, x + b.getWidth() / 2, y + 3, collision ? 0xFFB084 : 0xB6D7E2);
        }
        return overlap;
    }
    private void updatePanelButtons() {
        for (GuiButton button : buttonList) {
            if (button.id == LOCK) ((ConfigButton)button).toggle(locked[selected]);
            if (button.id == 2 || button.id == AVOID) button.enabled = !locked[selected];
            int index = button.id - FIRST_PANEL_BUTTON;
            if (index >= 0 && index < PANEL_KEYS.length && button instanceof ConfigButton) {
                String label = tr("panel." + PANEL_KEYS[index]);
                button.displayString = locked[index] ? "[" + label + "]" : label;
                ((ConfigButton)button).selected(index == selected);
            }
        }
    }
    @Override public void drawScreen(int mouseX,int mouseY,float ticks) {
        if(closed)return;
        drawDefaultBackground();
        if(compactWindow) {
            drawCenteredString(fontRenderer,I18n.format("ceqol.config.window_small"),width/2,height/2,0xFFFFFF);
            super.drawScreen(mouseX,mouseY,ticks);return;
        }
        measure();
        HudBounds selectedBox = boundsFor(selected);
        boolean overlap = guides && drawAreas(selectedBox);
        HudLayoutState c=session.temperature().state(HudPanel.COMPACT),a=session.temperature().state(HudPanel.ANALYSIS);
        if(!c.equals(previewCompact) || !a.equals(previewAnalysis)) {
            previewCompact=c;previewAnalysis=a;previewSettings=base.withLayouts(c,a);
        }
        WarningPanelStyle style=WarningPanelStyle.forLevel(preview.isAvailable()?TemperatureWarning.classifyBodyTemperature(preview.getBodyTemperature()):TemperatureWarningLevel.NORMAL,
                System.currentTimeMillis(),base.isWarningFlashEnabled());
        ScaledResolution resolution=new ScaledResolution(mc);
        renderer.renderAnalysis(resolution,analysis,previewSettings,style);
        if(analysis==null) {
            HudBounds box=boundsFor(1);double scale=a.getScale();
            GlStateManager.pushMatrix();
            try {GlStateManager.translate(box.getX(),box.getY(),0);GlStateManager.scale(scale,scale,1);
                drawRect(0,0,aw,ah,0xCC20242A);fontRenderer.drawStringWithShadow(emptyAnalysis,4,4,0xFFE0E0E0);
            }finally{GlStateManager.color(1,1,1,1);GlStateManager.popMatrix();}
        }
        renderer.renderCompact(resolution,compact,previewSettings,style);
        FishingStatusHud.draw(FISHING_PREVIEW,session.fishing(),width,height);
        if(dragging) {
            drawRect(width/2,71,width/2+1,height-32,0x66FFFFFF);
            drawRect(4,height/2,width-4,height/2+1,0x66FFFFFF);
        }
        for(int i=0;i<PANEL_KEYS.length;i++)if(i!=selected) {
            HudBounds other = boundsFor(i);
            if (dragging && guides && !isShiftKeyDown()) alignment(selectedBox, other);
            boolean collision = guides && HudAvoidance.overlaps(selectedBox, other);
            overlap |= collision;
            outline(other, collision ? 0xFFFF9669 : 0x77CCCCCC);
        }
        outline(selectedBox,overlap ? 0xFFFF9669 : 0xFFFFFFFF);
        drawCenteredString(fontRenderer,title,width/2,7,0xFFFFFF);
        String status = dragging || noticeTicks == 0 ? (overlap ? tr("overlap") : hint) : notice;
        drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,status,width-12),width/2,59,overlap?0xFFB084:0xDDDDDD);
        boolean sample = mc.world == null || mc.player == null;
        String footer = guides && sample ? example : "";
        if (failed) footer = I18n.format("ceqol.config.save_failed");
        else if (selected == FISHING_PANEL) {
            String key = guides && sample ? "ceqol.hud.fishing_sample" : "ceqol.hud.fishing_preview";
            footer = I18n.format(key, Math.round(session.fishing().scale() * 100));
        }
        if (!footer.isEmpty()) drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,footer,width-12),width/2,height-37,failed?0xFF7777:0xBBBBBB);
        super.drawScreen(mouseX,mouseY,ticks);
        if (helpOpen) {
            drawHelp();
        } else if (!dragging) for (GuiButton button : buttonList) {
            if (button.id == HELP && button.isMouseOver()) {
                drawHoveringText(Arrays.asList(fineHint, historyHint, tr("keys")), mouseX, mouseY);
            }
        }
    }
    private void drawHelp() {
        int span = Math.min(312, width - 24);
        List<String> lines = new ArrayList<>();
        for (String line : Arrays.asList(hint, fineHint, historyHint, tr("keys"), tr("lockHelp"), tr("explain"), tr("modes"))) {
            lines.addAll(fontRenderer.listFormattedStringToWidth(line, span));
        }
        int step = fontRenderer.FONT_HEIGHT + 2;
        int left = (width - span) / 2, top = (height - (lines.size() + 1) * step - 5) / 2;
        drawRect(0, 0, width, height, 0x99000000);
        drawRect(left - 7, top - 7, left + span + 7, height - top + 7, 0xFF15141D);
        for (String line : lines) {
            fontRenderer.drawStringWithShadow(line, left, top, 0xEEEEEE);
            top += step;
        }
        drawCenteredString(fontRenderer, tr("dismiss"), width / 2, top + 5, 0xFFFF88);
    }
    private void alignment(HudBounds a, HudBounds b) {
        int x=a.getX(), y=a.getY(), u=b.getX(), v=b.getY();
        int w=a.getWidth(), h=a.getHeight(), bw=b.getWidth(), bh=b.getHeight();
        int dx=HudSnap.gap(x,w,u,bw), dy=HudSnap.gap(y,h,v,bh);
        int line=0xBB69E4DA;
        int col=x==u ? x : x+w==u+bw ? x+w : x+w/2==u+bw/2 ? x+w/2 : -1;
        int row=y==v ? y : y+h==v+bh ? y+h : y+h/2==v+bh/2 ? y+h/2 : -1;
        if (col>=0) drawRect(col,Math.min(y,v),col+1,Math.max(y+h,v+bh),line);
        if (row>=0) drawRect(Math.min(x,u),row,Math.max(x+w,u+bw),row+1,line);
        if (dx>0 && dy==0 || dy>0 && dx==0) {
            int cx=dx>0 ? Math.max(x,u)-dx/2 : (Math.max(x,u)+Math.min(x+w,u+bw))/2;
            int cy=dy>0 ? Math.max(y,v)-dy/2 : (Math.max(y,v)+Math.min(y+h,v+bh))/2;
            String label=(dx+dy)+" px";
            int half=fontRenderer.getStringWidth(label)/2+2;
            cx=Math.max(half,Math.min(width-half,cx));
            cy=Math.max(71,Math.min(height-38,cy));
            drawRect(cx-half,cy-2,cx+half,cy+fontRenderer.FONT_HEIGHT+1,0xDD101820);
            drawCenteredString(fontRenderer,label,cx,cy,0x69E4DA);
        }
    }

    private void outline(HudBounds b,int color) {
        int x=b.getX()-1,y=b.getY()-1,r=b.getX()+b.getWidth()+1,d=b.getY()+b.getHeight()+1;
        drawRect(x,y,r,y+1,color);drawRect(x,d-1,r,d,color);drawRect(x,y,x+1,d,color);drawRect(r-1,y,r,d,color);
    }
    @Override protected void mouseClicked(int x,int y,int button)throws IOException {
        if(closed)return;
        if (helpOpen) { helpOpen = false; return; }
        for(GuiButton control:buttonList)if(control.mousePressed(mc,x,y)){super.mouseClicked(x,y,button);return;}
        if(!compactWindow && button==0) {
            for(int which:new int[]{2,0,1})if(!locked[which] && boundsFor(which).contains(x,y)) {
                selectPanel(which);HudBounds bounds=boundsFor(which);dragX=x-bounds.getX();dragY=y-bounds.getY();dragging=true;
                lastDragX=x;lastDragY=y;
                session.beginEdit();
                if(which!=FISHING_PANEL)session.temperature().beginDrag(x,y,width,height,panelWidth(),panelHeight());
                break;
            }
        }
        super.mouseClicked(x,y,button);
    }
    @Override protected void mouseClickMove(int x,int y,int button,long elapsed) {
        if(closed || !dragging || button!=0 || x==lastDragX && y==lastDragY)return;
        lastDragX=x;lastDragY=y;
        HudBounds current=boundsFor(selected);int left=x-dragX,top=y-dragY;
        if (!isShiftKeyDown()) {
            int rawX = left, rawY = top;
            left = HudSnap.screenTarget(rawX,current.getWidth(),width,-1);
            top = HudSnap.screenTarget(rawY,current.getHeight(),height,-1);
            for (int i=0; i<PANEL_KEYS.length; i++) if (i!=selected) {
                HudBounds other = boundsFor(i);
                left = HudSnap.align(rawX,current.getWidth(),width,left,other.getX(),other.getWidth());
                top = HudSnap.align(rawY,current.getHeight(),height,top,other.getY(),other.getHeight());
            }
            if (left == -1) left = rawX;
            if (top == -1) top = rawY;
        }
        if(selected==FISHING_PANEL)session.fishing(session.fishing().moveTo(left,top,width,height,fishingTextWidth(),fontRenderer.FONT_HEIGHT));
        else session.temperature().dragTo(left+dragX,top+dragY,width,height,panelWidth(),panelHeight());
    }
    @Override protected void mouseReleased(int x,int y,int button) {
        if (button == 0) finishDrag();
        super.mouseReleased(x,y,button);
    }

    private void finishDrag() {
        dragging = false;
        if (session == null) return;
        session.temperature().endDrag();
        session.finishEdit();
    }
    @Override public void handleMouseInput()throws IOException {
        super.handleMouseInput();int wheel=Mouse.getEventDWheel();
        if(wheel!=0 && !closed && !compactWindow && !helpOpen) {
            mouseHandled=true;
            scaleSelected(wheel);
        }
    }
    private void scaleSelected(int wheel) {
        if (locked[selected]) return;
        finishDrag();
        noticeTicks = 0;
        session.edit(() -> {
            if (selected != FISHING_PANEL) {
                double scale = session.temperature().state(panel()).getScale();
                if (HudLayoutMath.stepScale(scale, wheel) != scale) {
                    session.temperature().wheel(wheel,width,height,panelWidth(),panelHeight());
                }
                return;
            }
            FishingHudLayout fishing = session.fishing();
            double scale = HudConfigNormalizer.stableScale(HudLayoutMath.stepScale(fishing.scale(),wheel));
            session.fishing(fishing.withScale(scale));
        });
    }
    private void resetSelected() {
        if (locked[selected]) return;
        finishDrag();
        noticeTicks = 0;
        session.edit(() -> {
            if(selected==FISHING_PANEL)session.fishing(new FishingHudLayout(8,58));
            else session.reset(panel(),width,height,cw,ch,aw,ah);
        });
    }
    private void moveSelected(int dx, int dy) {
        if (locked[selected]) return;
        finishDrag();
        noticeTicks = 0;
        session.edit(() -> {
            if (selected == FISHING_PANEL) {
                session.fishing(session.fishing().moveBy(dx, dy, width, height,
                    fishingTextWidth(), fontRenderer.FONT_HEIGHT));
            } else {
                session.temperature().moveBy(dx, dy, width, height, panelWidth(), panelHeight());
            }
        });
    }
    @Override protected void keyTyped(char c,int key)throws IOException {
        if(closed)return;
        if (helpOpen) {
            if (key == Keyboard.KEY_ESCAPE || key == Keyboard.KEY_RETURN) helpOpen = false;
            return;
        }
        if(key==Keyboard.KEY_ESCAPE){discardForLifecycle();mc.displayGuiScreen(parent);return;}
        if ((key == Keyboard.KEY_Z || key == Keyboard.KEY_Y) && isCtrlKeyDown() && !isAltKeyDown()) {
            if (!Keyboard.isRepeatEvent()) {
                finishDrag();
                noticeTicks = 0;
                if (key == Keyboard.KEY_Y || isShiftKeyDown()) session.redo();
                else session.undo();
            }
            return;
        }
        if (!compactWindow) {
            switch (key) {
                case Keyboard.KEY_LEFT: moveSelected(-1, 0); return;
                case Keyboard.KEY_RIGHT: moveSelected(1, 0); return;
                case Keyboard.KEY_UP: moveSelected(0, -1); return;
                case Keyboard.KEY_DOWN: moveSelected(0, 1); return;
                case Keyboard.KEY_R: resetSelected(); return;
                case Keyboard.KEY_L: if (!Keyboard.isRepeatEvent()) toggleLock(); return;
                case Keyboard.KEY_G: if (!Keyboard.isRepeatEvent()) toggleGuides(); return;
                case Keyboard.KEY_A: if (!Keyboard.isRepeatEvent()) avoidOverlap(); return;
                default: break;
            }
        }
        super.keyTyped(c,key);
    }
    @Override protected void actionPerformed(GuiButton button) {
        if(closed)return;
        int panelIndex = button.id - FIRST_PANEL_BUTTON;
        if (panelIndex >= 0 && panelIndex < PANEL_KEYS.length) {
            selectPanel(panelIndex);
            return;
        }
        if (button.id == LOCK) { toggleLock(); return; }
        if (button.id == GUIDES) { toggleGuides(); return; }
        if (button.id == AVOID) { avoidOverlap(); return; }
        if (button.id == HELP) {
            finishDrag();
            helpOpen = true;
            return;
        }
        if(button.id==2){resetSelected();return;}
        if(button.id==0) {
            finishDrag();
            try {session.save(CEQoL.presets(),width,height,cw,ch,aw,ah);}
            catch(IOException|RuntimeException failure){failed=true;SDTemperatureHud.LOGGER.error("HUD layout save failed; retaining editor draft",failure);return;}
        }
        discardForLifecycle();mc.displayGuiScreen(parent);
    }
    public void discardForLifecycle(){closed=true;dragging=false;if(session!=null)session.cancel();preview=null;compact=null;analysis=null;previewSettings=null;if(renderer!=null)renderer.invalidatePresentations();}
    @Override public void onGuiClosed(){discardForLifecycle();super.onGuiClosed();}
    @Override public boolean doesGuiPauseGame(){return mc!=null && mc.isSingleplayer();}
}
