package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.presets.PresetService;
import dev.rlcraftceaddons.sdtemperaturehud.client.HudSettings;
import dev.rlcraftceaddons.sdtemperaturehud.client.editor.*;
import dev.rlcraftceaddons.sdtemperaturehud.client.layout.*;
import dev.rlcraftceaddons.sdtemperaturehud.config.LegacyLayoutMigration;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.*;

/** Draft only: mutations do not reach config fields or disk until save succeeds. */
public final class HudEditorSession {
    private static final int HISTORY_LIMIT = 100;
    private HudEditorModel temperature;
    private final HudLayoutState initialCompact,initialAnalysis;
    private final FishingHudLayout initialFishing;
    private final Deque<LayoutDraft> undo = new ArrayDeque<>();
    private final Deque<LayoutDraft> redo = new ArrayDeque<>();
    private FishingHudLayout fishing;
    private LayoutDraft beforeEdit;
    private boolean closed;
    public HudEditorSession(HudSettings base,FishingHudLayout fishing,int w,int h,int cw,int ch,int aw,int ah) {
        HudLayoutState compact=base.getCompactLayout(),analysis=base.getAnalysisLayout();
        if(base.isLegacyLayoutPending()) {
            LegacyLayoutMigration.PanelLayouts legacy=LegacyLayoutMigration.forPanels(base.getXOffset(),base.getYOffset(),
                    base.getScale(),compact.getScale(),analysis.getScale(),w,h,cw,ch,aw,ah);
            compact=legacy.compact();analysis=legacy.analysis();
        }
        initialCompact=compact;initialAnalysis=analysis;initialFishing=fishing;this.fishing=fishing;
        HudLayoutDefaults defaults=HudLayoutDefaults.forScreen(w,h,cw,ch,aw,ah);
        temperature=new HudEditorModel(compact,analysis,defaults.compact(),defaults.analysis());
    }
    public HudEditorModel temperature(){return temperature;}
    public FishingHudLayout fishing(){return fishing;}
    public void fishing(FishingHudLayout layout){if(!closed)fishing=Objects.requireNonNull(layout);}
    public boolean isClosed(){return closed;}
    public void cancel(){
        closed = true;
        beforeEdit = null;
        undo.clear();
        redo.clear();
        temperature.endDrag();
    }

    void edit(Runnable action) {
        if (closed) return;
        finishEdit();
        beginEdit();
        try {
            action.run();
        } finally {
            finishEdit();
        }
    }

    void beginEdit() {
        if (!closed && beforeEdit == null) beforeEdit = snapshot();
    }

    void finishEdit() {
        LayoutDraft previous = beforeEdit;
        beforeEdit = null;
        if (previous == null || previous.matches(temperature, fishing)) return;
        if (undo.size() == HISTORY_LIMIT) undo.removeFirst();
        undo.addLast(previous);
        redo.clear();
    }

    void undo() { moveThroughHistory(undo, redo); }

    void redo() { moveThroughHistory(redo, undo); }

    private void moveThroughHistory(Deque<LayoutDraft> from, Deque<LayoutDraft> to) {
        if (closed) return;
        finishEdit();
        temperature.endDrag();
        if (from.isEmpty()) return;
        to.addLast(snapshot());
        LayoutDraft target = from.removeLast();
        HudPanel selected = temperature.selected();
        temperature = new HudEditorModel(target.compact, target.analysis,
                temperature.defaultState(HudPanel.COMPACT), temperature.defaultState(HudPanel.ANALYSIS));
        temperature.select(selected);
        fishing = target.fishing;
    }

    private LayoutDraft snapshot() {
        return new LayoutDraft(temperature.state(HudPanel.COMPACT), temperature.state(HudPanel.ANALYSIS), fishing);
    }

    public void reset(HudPanel panel,int w,int h,int cw,int ch,int aw,int ah) {
        if(closed)return;
        HudLayoutDefaults defaults=HudLayoutDefaults.forScreen(w,h,cw,ch,aw,ah);
        temperature=new HudEditorModel(temperature.state(HudPanel.COMPACT),temperature.state(HudPanel.ANALYSIS),
                defaults.compact(),defaults.analysis());
        temperature.select(panel);temperature.resetSelected(w,h,cw,ch,aw,ah);
    }
    public void save(PresetService service,int w,int h,int cw,int ch,int aw,int ah)throws IOException {
        if(closed)return;
        finishEdit();
        Set<HudPanel> changed=EnumSet.noneOf(HudPanel.class);
        if(!initialCompact.equals(temperature.state(HudPanel.COMPACT)))changed.add(HudPanel.COMPACT);
        if(!initialAnalysis.equals(temperature.state(HudPanel.ANALYSIS)))changed.add(HudPanel.ANALYSIS);
        JsonObject doc=HudLayoutCommit.document(service,temperature.validatedStates(w,h,cw,ch,aw,ah),changed,
                initialFishing.equals(fishing)?null:fishing);
        if(doc!=null) {
            service.applyHudLayout(doc);
            NavigationState.changed("HUD_LAYOUT");
        }
        cancel();
    }

    private static final class LayoutDraft {
        private final HudLayoutState compact, analysis;
        private final FishingHudLayout fishing;

        private LayoutDraft(HudLayoutState compact, HudLayoutState analysis, FishingHudLayout fishing) {
            this.compact = compact;
            this.analysis = analysis;
            this.fishing = fishing;
        }

        private boolean matches(HudEditorModel temperature, FishingHudLayout otherFishing) {
            return compact.equals(temperature.state(HudPanel.COMPACT))
                    && analysis.equals(temperature.state(HudPanel.ANALYSIS))
                    && fishing.equals(otherFishing);
        }
    }
}
