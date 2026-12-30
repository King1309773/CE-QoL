package dev.rlcraftceaddons.ceqol.client;

import com.northwestwind.forgeautofish.keybind.KeyBinds;
import dev.rlcraftceaddons.ceqol.client.FeatureAvailability.State;
import dev.rlcraftceaddons.ceqol.client.SettingsChangesScreen.Line;
import dev.rlcraftceaddons.ceqol.client.SettingsSearch.Entry;
import dev.rlcraftceaddons.ceqol.client.tools.ToolSwitch;
import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.config.FeatureConfig;
import java.io.IOException;
import java.util.*;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.client.config.GuiUtils;
import net.minecraftforge.fml.common.Loader;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import static dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen.nav;
import static dev.rlcraftceaddons.ceqol.client.ConfigButton.fit;

/** One menu for a category or a list of favorites. No mod discovery or file reads in drawScreen. */
final class CategoryScreen extends GuiScreen {
    private static final int BACK=SwitchFooter.BACK, PREV=2, NEXT=3, FILTER=4, RESET=5;
    private static final int SWITCH=10, TOOL=100, PIN=200, OPEN=400, KEY=600;
    private final GuiScreen parent;
    private final Category category;
    private final Entry target;
    private final NavigationState navigation=NavigationState.get();
    private final CategoryDraft draft=new CategoryDraft(FeatureConfig.get().saved());
    private final List<Entry> visible=new ArrayList<>();
    private final Map<Entry,State> states=new EnumMap<>(Entry.class);
    private final Map<Entry,String> owners=new EnumMap<>(Entry.class), missing=new EnumMap<>(Entry.class);
    private final Map<Entry,String> rowTitles=new EnumMap<>(Entry.class), rowStates=new EnumMap<>(Entry.class);
    private final int[] stateX=new int[Entry.values().length];
    private final Set<Entry> viewed=EnumSet.noneOf(Entry.class);
    private final Map<Entry,KeyBinding> keys=new EnumMap<>(Entry.class);
    private int page,rows,step,left,span,top,footer;
    private boolean first=true, enabledOnly,small, moved;
    private String feedback="";

    CategoryScreen(GuiScreen parent,Category category,Entry target) {
        this.parent=parent;
        this.category=category;
        this.target=target;
        if (category.ordinal()<8) navigation.last=category;
    }

    private static String tr(String key,Object... args) { return I18n.format("ceqol.features."+key,args); }
    private static String label(boolean on) { return I18n.format(on?"options.on":"options.off"); }
    private static int toggleId(Entry e) {
        return e.feature==null ? TOOL+CategoryDraft.tool(e).ordinal() : SWITCH+e.feature.ordinal();
    }
    private static boolean details(Entry e) {
        switch(e) {
            case LYCANITES_PIERCE: return true;
            case QUICK_POINT: case PLAN_BOOKS: case FISHING_KEY: case ENCHANT_OFFERS: return false;
            default: return e.feature==null;
        }
    }
    static boolean requiresKey(Entry e) {
        switch(e) {
            case FISH_PAGE: case FISHING_KEY: case CAMERA: case PLAN_BOOKS:
            case QUICK_POINT: case MOB_DROP_SHORTCUT: case ITEM_LOCK: return true;
            default:return false;
        }
    }
    private boolean unbound(Entry e) {
        return requiresKey(e) && keys.containsKey(e) && keys.get(e).getKeyCode()==0
                && (!CategoryDraft.toggle(e) || draft.on(e));
    }
    private boolean collection() { return category==Category.FAVORITES || category==Category.RECENT; }
    private List<Entry> entries() {
        return category==Category.RECENT?navigation.recent():category==Category.FAVORITES?navigation.favorites():category.entries;
    }
    private KeyBinding shortcut(Entry e) {
        if (e==Entry.FISHING_KEY || e==Entry.FISH_PAGE) return KeyBinds.autofish;
        String key;
        switch (e) {
            case PERF_HUD: key="key.ceqol.performance"; break;
            case MOB_DROP_SHORTCUT: key="key.ceqol.mob_drops"; break;
            case CONTAINER_GLOW: key="ceqol.tools.key"; break;
            case DROP_HIGHLIGHT: key="ceqol.tools.drops.key"; break;
            case ITEM_LOCK: key="ceqol.tools.lock.key"; break;
            case CAMERA: case QUICK_POINT: case PLAN_BOOKS: key=e.titleKey; break;
            default: return null;
        }
        for (KeyBinding binding:mc.gameSettings.keyBindings) if (key.equals(binding.getKeyDescription())) return binding;
        return null;
    }
    private void refreshList() {
        visible.clear(); states.clear(); owners.clear(); keys.clear(); missing.clear();
        boolean remote=mc.world!=null && !mc.isSingleplayer();
        boolean chinese="zh_cn".equals(mc.getLanguageManager().getCurrentLanguage().getLanguageCode());
        boolean hidden=Loader.isModLoaded("jeresources") && jeresources.config.Settings.hiddenCategories!=null
                && Arrays.asList(jeresources.config.Settings.hiddenCategories).contains("mob");
        for (Entry e:entries()) {
            if (enabledOnly && (!CategoryDraft.toggle(e) || !draft.on(e))) continue;
            visible.add(e);
            KeyBinding binding=shortcut(e);
            if (binding!=null) keys.put(e,binding);
            if (!CategoryDraft.toggle(e)) continue;
            ToolSwitch tool=CategoryDraft.tool(e);
            String need=tool==null ? FeatureAvailability.requirement(e.feature) : tool.missing();
            missing.put(e,need);
            State state=tool==null ? FeatureAvailability.runtime(e.feature,e.feature.enabled(),draft.saved(e),
                    !need.isEmpty(),remote,chinese,hidden)
                    : !need.isEmpty()?State.MISSING : remote && e==Entry.AUTO_ROLL ? State.SINGLEPLAYER
                    : draft.saved(e)?State.ENABLED:State.DISABLED;
            states.put(e,state);
            String owner=ToolSwitch.owner(e.name());
            if (!owner.isEmpty()) owners.put(e,owner);
        }
    }
    private int pages() { return Math.max(1,(visible.size()+rows-1)/rows); }
    private ConfigButton button(int id,int x,int y,int w,String title) {
        return addButton(new ConfigButton(id,x,y,w,18,title));
    }
    @Override public void initGui() {
        Entry anchor=target!=null && !moved ? target : first ? navigation.positions.get(category)
                : rows>0 && page*rows<visible.size()?visible.get(page*rows):null;
        draft.refresh(FeatureConfig.get().saved());
        span=Math.min(404,width-16);
        left=(width-span)/2;
        small=width<176 || height<150;
        if (small) {
            buttonList.clear();
            button(BACK,width/2-40,Math.max(0,height-22),80,I18n.format("gui.back"));
            return;
        }
        step=span<300?38:24;
        rows=Math.min(9,Math.max(1,(height-100)/step));
        refreshList();
        if (visible.contains(anchor)) page=visible.indexOf(anchor)/rows;
        first=false;
        build();
    }
    private void build() {
        buttonList.clear();
        rowTitles.clear(); rowStates.clear();
        page=Math.min(Math.max(0,page),pages()-1);
        int count=Math.min(rows,visible.size()-page*rows);
        int capacity=Math.min(rows,Math.max(1,entries().size()));
        top=(height-100-capacity*step)/2+43;
        footer=top+capacity*step+28;
        if (count>0 && !enabledOnly) navigation.positions.put(category,visible.get(page*rows));
        boolean hasSwitches=category!=Category.BACKUPS;
        if (hasSwitches) {
            int w=Math.min(106,(span-6)/2);
            button(FILTER,left+span-w,top-23,w,nav(enabledOnly?"showAll":"only")).selected(enabledOnly);
            button(RESET,left,top-23,w,nav(collection()?(category==Category.FAVORITES?"RECENT":"FAVORITES"):"more"));
        }
        for (int i=0;i<count;i++) {
            Entry e=visible.get(page*rows+i);
            viewed.add(e);
            int available=titleWidth(e);
            String state=fit(fontRenderer,status(e),available/2);
            if (!state.isEmpty()) {
                int size=fontRenderer.getStringWidth(state);
                stateX[e.ordinal()]=left+(span<300?4:24)+available+3-size;
                rowStates.put(e,state);
                available-=size+6;
            }
            rowTitles.put(e,SettingLabel.fit(fontRenderer,available,I18n.format(e.titleKey),e.source()));
            int y=top+step*i+(span<300?16:(step-20)/2);
            boolean star=navigation.pinned(e);
            ConfigButton pin=button(PIN+e.ordinal(),left+2,y,18,star?"★":"☆");
            if (star) pin.packedFGColour=0xFFD65C;
            int right=left+span-3;
            if (CategoryDraft.toggle(e)) {
                boolean value=draft.on(e);
                button(toggleId(e),right-48,y,48,label(value)).toggle(value).selected(e==target)
                        .packedFGColour=value?0xACDE9A:0xBDBDBD;
                right-=51;
            }
            if (!details(e) && (keys.containsKey(e) || e==Entry.FISHING_KEY)) {
                int w=span<300?40:46;
                button(KEY+e.ordinal(),right-w,y,w,nav("edit"));
                right-=w+3;
            }
            if (details(e)) {
                int w=span<300?40:50;
                button(OPEN+e.ordinal(),right-w,y,w,nav(CategoryDraft.toggle(e)?"edit":"open"));
            }
        }
        if (pages()>1) {
            button(PREV,left,footer-24,25,"<").enabled=page>0;
            button(NEXT,left+span-25,footer-24,25,">").enabled=page+1<pages();
        }
        if (hasSwitches) {
            SwitchFooter.add(buttonList,left,footer,span,18,!draft.edits.isEmpty(),
                    I18n.format(draft.edits.isEmpty()?"gui.back":"gui.cancel"));
        } else button(BACK,left,footer,span,I18n.format("gui.back"));
    }
    private String status(Entry e) {
        if (unbound(e) && states.get(e)!=State.MISSING) return "! "+I18n.format("ceqol.tools.unbound");
        if (draft.edits.containsKey(e)) return tr("pending");
        State state=states.get(e);
        if (state!=null && state!=State.ENABLED && state!=State.DISABLED) return "! "+tr("state."+state.key);
        if (owners.containsKey(e) && draft.on(e)) return "! "+nav(CompatibilityReport.delegated(e)?"delegated":"overlap");
        if (navigation.isNew(e)) return nav("new");
        if (collection()) return I18n.format(Category.of(e).key());
        return "";
    }
    private int titleWidth(Entry e) {
        if (span<300) return span-11;
        int available=span-31;
        if (CategoryDraft.toggle(e)) available-=51;
        if (!details(e) && (keys.containsKey(e) || e==Entry.FISHING_KEY)) available-=49;
        if (details(e)) available-=53;
        return available;
    }
    private void drawRow(Entry e,int y,boolean hover) {
        boolean narrow=span<300;
        int textX=left+(narrow?4:24);
        drawRect(left,y,left+span,y+step-2,hover?0x77555575:0x60000000);
        if (draft.edits.containsKey(e) || e==target) drawRect(left,y,left+2,y+step-2,0xFFFFCC66);
        String state=rowStates.get(e);
        int line=narrow?y+3:y+(step-2-fontRenderer.FONT_HEIGHT)/2;
        if (state!=null) {
            int color=state.startsWith("!")?0xFFD073:collection()?0xbcbcbc:0xFFD073;
            drawString(fontRenderer,state,stateX[e.ordinal()],line,color);
        }
        drawString(fontRenderer,rowTitles.get(e),textX,line,0xFFFFFF);
    }
    @Override public void drawScreen(int x,int y,float ticks) {
        drawDefaultBackground();
        if (small) {
            drawCenteredString(fontRenderer,fit(fontRenderer,I18n.format("ceqol.config.window_small"),width-6),
                    width/2,height/2-7,0xCCCCCC);
            super.drawScreen(x,y,ticks);
            return;
        }
        drawCenteredString(fontRenderer,fit(fontRenderer,I18n.format(category.key()),span),width/2,top-39,0xFFFFFF);
        Entry hover=null;
        for (int i=0;i<rows && page*rows+i<visible.size();i++) {
            Entry e=visible.get(page*rows+i);
            int yy=top+i*step;
            if (x>=left && x<left+span && y>=yy && y<yy+step-2) hover=e;
            drawRow(e,yy,e==hover);
        }
        if (visible.isEmpty()) drawCenteredString(fontRenderer,
                fit(fontRenderer,nav(enabledOnly?"noneOn":category==Category.RECENT?"noHistory":"empty"),span),width/2,top+7,0xCCCCCC);
        String msg=feedback;
        if (msg.isEmpty() && pages()>1) msg=tr("page",page+1,pages());
        if (msg.isEmpty()) msg=draft.edits.isEmpty()?nav("starHint"):tr("draft_hint");
        drawCenteredString(fontRenderer,fit(fontRenderer,msg,span-(pages()>1?60:0)),width/2,footer-19,
                feedback.isEmpty()?0xCCCCCC:0xFF9999);
        super.drawScreen(x,y,ticks);
        for (GuiButton b:buttonList) if (b.isMouseOver()) {
            if (b.id==RESET || b.id==FILTER || (b.id>=PIN && b.id<OPEN)) {
                String note=nav(b.id==RESET?(collection()?"recentHint":"moreHint"):b.id==FILTER?"filterTip":
                        navigation.pinned(Entry.values()[b.id-PIN])?"remove":"pin");
                GuiUtils.drawHoveringText(ItemStack.EMPTY,Collections.singletonList(note),x,y,width,height,
                        Math.min(215,width-12),fontRenderer);
                return;
            }
        }
        if (hover!=null) tip(hover,x,y);
    }
    private void tip(Entry e,int x,int y) {
        List<String> lines;
        if (e.feature!=null) lines=FeatureConfigScreen.description(e.feature,states.get(e),missing.get(e),
                draft.saved(e),draft.edits.containsKey(e));
        else {
            lines=new ArrayList<>();
            lines.add(SettingLabel.full(I18n.format(e.titleKey),e.source()));
            ToolSwitch tool=CategoryDraft.tool(e);
            if (tool==null) lines.add(I18n.format("ceqol.config.home.detail."+e.screen));
            else {
                lines=new ArrayList<>(tool.description(I18n.format(e.titleKey)));
                if (states.get(e)==State.MISSING) lines.add(tr("state.missing_detail",missing.get(e)));
                if (states.get(e)==State.SINGLEPLAYER) lines.add(tr("state.singleplayer"));
                lines.add(tr("defaults",label(false)));
            }
        }
        lines.remove(tr("live"));
        lines.remove(tr("defaults",label(CategoryDraft.initial(e))));
        String usage="ceqol.nav.use."+e.name();
        if(I18n.hasKey(usage)) lines.add("§b"+nav("use",I18n.format(usage)));
        if(keys.containsKey(e)) {
            KeyBinding key=keys.get(e);
            lines.add((unbound(e)?"§e":"§7")+I18n.format("ceqol.tools.bind",
                    key.getKeyCode()==0?I18n.format("ceqol.tools.unbound"):key.getDisplayName()));
            if(unbound(e)) lines.add("§e"+nav("bindNow"));
        }
        if(CategoryDraft.toggle(e)) lines.add(nav("status",label(draft.on(e)))+(draft.edits.containsKey(e)?" · "+tr("pending"):""));
        if (owners.containsKey(e)) lines.add(CompatibilityReport.note(e,owners.get(e)));
        String source=e.source();
        if(e.feature!=null && source.isEmpty()) source=SettingsSearch.Result.origins(e);
        if(e==Entry.FISH_PAGE || e==Entry.FISHING_KEY) source="AutoFish";
        lines.set(0,"§f"+I18n.format(e.titleKey));
        if(!source.isEmpty()) {
            lines.removeIf(line->line.startsWith("§b"+I18n.format("ceqol.tools.origin","").trim()));
            lines.add("§7"+nav("sourceLine",source));
        }
        else if(CategoryDraft.tool(e)==null) lines.add("§7"+nav("sourceLine","CE QoL"));
        GuiUtils.drawHoveringText(ItemStack.EMPTY,lines,x,y,width,height,Math.min(230,width-12),fontRenderer);
    }
    private void review(Runnable then) {
        List<Line> lines=new ArrayList<>();
        for (Entry e:draft.edits.keySet()) {
            lines.add(new Line(tr("review.change",SettingLabel.full(I18n.format(e.titleKey),e.source()),label(draft.saved(e)),label(draft.on(e))),0xFFFFFF));
            if(unbound(e)) lines.add(new Line(nav("bindNow"),0xffd073));
            if (e.feature!=null) {
                boolean cancel=e.feature.restart && e.feature.enabled()==draft.on(e);
                lines.add(new Line(tr(cancel?"review.cancel_restart":FeatureConfigScreen.timing(e.feature)),0xFFD073));
                if (e==Entry.BAUBLE_REFILL && draft.on(e)) lines.add(new Line(tr("baubleRefill.help"),0xFFD073));
            }
            if (owners.containsKey(e) && draft.on(e)) lines.add(new Line(CompatibilityReport.note(e,owners.get(e)),0xFFD073));
            if (!missing.getOrDefault(e,"").isEmpty()) lines.add(new Line(tr(FeatureAvailability.detail(states.get(e)),missing.get(e)),0xBBBBBB));
        }
        mc.displayGuiScreen(new SettingsChangesScreen(this,lines,tr("review.title"),tr("review.count",draft.edits.size()),
                I18n.format("ceqol.config.save"),tr("review.back"),"",()->save(then)));
    }
    private final List<KeyBinding> prompts=new ArrayList<>();
    private void save(Runnable then) {
        prompts.clear();
        for(Entry e:draft.edits.keySet()) {
            KeyBinding key=shortcut(e);
            if(draft.on(e) && requiresKey(e) && key!=null && key.getKeyCode()==0 && states.get(e)!=State.MISSING)
                prompts.add(key);
        }
        try {
            if (draft.save(FeatureConfig.get())) { then.run(); return; }
            feedback=tr("review.stale");
        } catch (IOException | RuntimeException ex) { feedback=I18n.format("ceqol.config.save_failed"); }
        mc.displayGuiScreen(this);
    }
    @Override protected void mouseClicked(int x,int y,int button) throws IOException {
        if(!small && button==0 && y>=top) {
            int row=(y-top)/step, index=page*rows+row;
            if(row<rows && index<visible.size()) {
                Entry entry=visible.get(index);
                int labelX=left+(span<300?4:24);
                int line=top+row*step+(span<300?3:(step-2-fontRenderer.FONT_HEIGHT)/2);
                String title=rowTitles.get(entry);
                int suffix=title.indexOf("§7");
                if(suffix>0 && y>=line-1 && y<=line+fontRenderer.FONT_HEIGHT &&
                        x>=labelX+fontRenderer.getStringWidth(title.substring(0,suffix)) &&
                        x<labelX+fontRenderer.getStringWidth(title)) {
                    Runnable open=()->mc.displayGuiScreen(new CEQoLConfigScreen(this).fromSource(entry.source()));
                    if(draft.edits.isEmpty())open.run(); else review(open);
                    return;
                }
            }
        }
        super.mouseClicked(x,y,button);
    }

    private void turn(int delta) { if (!small) { moved=true; page+=delta; build(); } }
    private void leave() { leave(false); }
    private void savedAndLeave() { leave(true); }
    private void leave(boolean saved) {
        try { navigation.visited(viewed); }
        catch (IOException e) { org.apache.logging.log4j.LogManager.getLogger("CE QoL").warn("Could not mark settings as seen",e); }
        if(saved && !prompts.isEmpty()) BindingReminder.show(parent,prompts);
        else mc.displayGuiScreen(parent);
    }
    @Override protected void actionPerformed(GuiButton b) {
        if (!b.enabled) return;
        feedback="";
        switch (b.id) {
            case BACK: leave(); return;
            case SwitchFooter.REVIEW: review(this::savedAndLeave); return;
            case SwitchFooter.SAVE: save(this::savedAndLeave); return;
            case PREV: turn(-1); return;
            case NEXT: turn(1); return;
            case RESET:
                if(collection()) {
                    if(!draft.edits.isEmpty()) review(()->mc.displayGuiScreen(new CategoryScreen(parent,
                            category==Category.FAVORITES?Category.RECENT:Category.FAVORITES,null)));
                    else mc.displayGuiScreen(new CategoryScreen(parent,category==Category.FAVORITES?Category.RECENT:Category.FAVORITES,null));
                } else {
                    mc.displayGuiScreen(new SettingsChangesScreen(this,Collections.singletonList(new Line(nav("resetTip"),0xdddddd)),
                            I18n.format(category.key()),nav("more"),nav("reset"),I18n.format("gui.back"),"",()->{
                        draft.defaults(category); enabledOnly=false; mc.displayGuiScreen(this);
                    }));
                }
                return;
            case FILTER: enabledOnly=!enabledOnly; page=0; refreshList(); build(); return;
            default: break;
        }
        if (b.id>=KEY) {
            Entry e=Entry.values()[b.id-KEY];
            mc.displayGuiScreen(new ShortcutScreen(this,keys.get(e)));
        } else if (b.id>=OPEN) {
            Entry e=Entry.values()[b.id-OPEN];
            Runnable open=()->{
                if (e==Entry.LYCANITES_PIERCE) mc.displayGuiScreen(new PierceScreen(this));
                else if (e.screen==CEQoLConfigScreen.TOOLS) {
                    mc.displayGuiScreen(CEQoLConfigScreen.toolPage(this,e,true));
                } else CEQoLConfigScreen.openEntry(this,e.screen,e.control,e.feature);
            };
            if ((e==Entry.LYCANITES_PIERCE && !draft.edits.isEmpty()) || (e.screen==CEQoLConfigScreen.TOOLS && draft.edits.keySet().stream().anyMatch(k->CategoryDraft.tool(k)!=null)))
                review(open);
            else open.run();
        } else if (b.id>=PIN) {
            Entry e=Entry.values()[b.id-PIN];
            try { navigation.pin(e); }
            catch (IOException ex) { feedback=I18n.format("ceqol.config.save_failed"); }
            refreshList(); build();
        } else {
            for (Entry e:visible) if (CategoryDraft.toggle(e) && toggleId(e)==b.id) {
                draft.set(e,!draft.on(e)); break;
            }
            refreshList(); build();
        }
    }
    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        if (mc.currentScreen==this && Mouse.getEventDWheel()!=0) turn(Mouse.getEventDWheel()>0?-1:1);
    }
    @Override protected void keyTyped(char typed,int code) throws IOException {
        if (code==Keyboard.KEY_ESCAPE) leave();
        else if (code==Keyboard.KEY_PRIOR) turn(-1);
        else if (code==Keyboard.KEY_NEXT) turn(1);
        else super.keyTyped(typed,code);
    }
}
