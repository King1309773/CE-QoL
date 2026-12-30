package dev.rlcraftceaddons.ceqol.client;

import static dev.rlcraftceaddons.ceqol.client.ConfigButton.INK;
import static dev.rlcraftceaddons.ceqol.client.ConfigButton.MUTED_INK;
import static dev.rlcraftceaddons.ceqol.client.ConfigButton.fit;

import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.client.SettingsChangesScreen.Line;
import dev.rlcraftceaddons.ceqol.client.SettingsSearch.Result;
import dev.rlcraftceaddons.sdtemperaturehud.client.config.GuiHudConfig;
import dev.rlcraftceaddons.visualcontrols.client.VisualControlsScreen;
import dev.rlcraftceaddons.visualcontrols.binding.ShortcutCheck;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.client.config.GuiUtils;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

@SideOnly(Side.CLIENT)
public final class CEQoLConfigScreen extends GuiScreen {
    public static final int DONE = 0, TEMPERATURE = 1, CONTROLS = 2, THIRST = 3, QUALITY = 4,
            AUTO_FISH = 5, FISHING_SETTINGS = 6, PRESETS = 7, HUD_EDITOR = 8, FEATURES = 9, BACKUP = 15,
            SHARED_SETTINGS = 16, TOOLS = 18, SHORTCUTS = 19, COMPATIBILITY = 21;
    private static final int FIRST_TAB = 10;
    private static final int CLEAR_SEARCH = 12, PREVIOUS_RESULT_PAGE = 13, NEXT_RESULT_PAGE = 14;
    private static final int GUIDE = 17, RECENT=22, PERFORMANCE=23, QUICK=40;
    private List<SettingsSearch.Entry> quick=Collections.emptyList();
    private boolean quickRow;
    private static final int FIRST_RESULT = 100, RESULTS_PER_PAGE = 4;
    private static final int FAVORITES = 20, FIRST_CATEGORY = 30;
    private static final int[][] GROUPS = {{30,32,34,36},{31,33,35,37}};
    private static final String[] GROUP_KEYS = {"first", "second"};
    private static final String PREFIX = "ceqol.config.home.";
    private static final int PADDING = 10;
    private static final int GUTTER = 8;

    private final GuiScreen parent;
    private boolean compact, twoColumns, showResults, repeatCaptured, previousRepeat, detailLine;
    private int panelX, panelY, panelWidth, panelHeight, columnWidth;
    private int tab, keyboardFocus = -1;
    private final NavigationState navigation = NavigationState.get();
    private int rowsTop, cardHeight, footerTop, resultPage, guideWidth, toolsWidth;
    private int shortcutWidth, conflictCount;
    private String shortcutDetail;
    private GuiTextField search;
    private String query = "", lastQuery;
    private List<Result> index = Collections.emptyList(), results = Collections.emptyList();

    public CEQoLConfigScreen(GuiScreen parent) {
        this.parent = parent;
        if (navigation.last != null) tab = navigation.last.ordinal() % 2;
    }

    CEQoLConfigScreen fromSource(String source) {
        query="@"+source;
        return this;
    }

    @Override public void initGui() {
        buttonList.clear();
        compact = width < 176 || height < 200;
        if (compact) {
            search = null;
            int buttonWidth = Math.min(132, Math.max(1, width - 8));
            int buttonHeight = Math.min(20, height);
            addButton(new ConfigButton(DONE, (width - buttonWidth) / 2, height - buttonHeight,
                buttonWidth, buttonHeight, I18n.format("gui.done")).primary());
            return;
        }

        HomeLayout layout=new HomeLayout(width,height);
        twoColumns=layout.twoColumns;
        panelWidth=layout.width;
        quickRow=layout.quickRow;
        quick=navigation.quick();
        rowsTop=layout.rowsTop;
        detailLine=layout.detailLine;
        cardHeight=layout.cardHeight;
        footerTop=layout.footerTop;
        panelHeight=layout.height;
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
        int contentWidth = panelWidth - 2 * PADDING;
        columnWidth = twoColumns ? (contentWidth - GUTTER) / 2 : contentWidth;
        boolean focused = search != null && search.isFocused();
        search = new GuiTextField(0, fontRenderer, panelX + PADDING + 1, panelY + 34, contentWidth - 27, 18);
        search.setMaxStringLength(96);
        search.setText(query);
        search.setFocused(focused);
        if (!repeatCaptured) {
            previousRepeat = Keyboard.areRepeatEventsEnabled();
            repeatCaptured = true;
        }
        Keyboard.enableRepeatEvents(true);
        List<ShortcutCheck> shortcuts = ShortcutCheck.scan(mc.gameSettings.keyBindings);
        conflictCount = (int) shortcuts.stream().filter(row -> !row.conflicts.isEmpty()).count();
        shortcutDetail = conflictCount == 0 ? tr("detail.19") : ShortcutScreen.summary(shortcuts);
        lastQuery = null;
        index = SettingsSearch.index(key -> I18n.format(key));
        refreshResults();
    }

    private void refreshResults() {
        String normalized = SettingsSearch.normalizedQuery(query);
        showResults = !normalized.isEmpty();
        if (!normalized.equals(lastQuery)) {
            results = SettingsSearch.findNormalized(index, normalized);
            lastQuery = normalized;
        }
        resultPage = Math.min(resultPage, resultPages() - 1);
        rebuildButtons();
    }

    private String header, sectionHint, searchHint, resultCount, noMatches;

    private void rebuildButtons() {
        buttonList.clear();
        int contentWidth = panelWidth - 2 * PADDING;
        if (showResults) {
            addResults(contentWidth);
        } else if (twoColumns) {
            if(quickRow) {
                int recentWidth=Math.min(72,contentWidth/5);
                int slot=(contentWidth-recentWidth-4*quick.size())/quick.size();
                for(int i=0;i<quick.size();i++) {
                    SettingsSearch.Entry entry=quick.get(i);
                    String name=I18n.format(entry.titleKey);
                    addButton(new MenuButton(QUICK+i,panelX+PADDING+i*(slot+4),panelY+56,slot,19,
                            (navigation.pinned(entry)?"★ ":"")+name,nav("quickHint",name),ItemStack.EMPTY,false));
                }
                addButton(new MenuButton(RECENT,panelX+panelWidth-PADDING-recentWidth,panelY+56,
                        recentWidth,19,nav("RECENT"),nav("recentHint"),ItemStack.EMPTY,false));
            }
            for (int group = 0; group < GROUPS.length; group++) {
                addGroup(group, columnX(group), panelY + rowsTop, cardHeight);
            }
        } else {
            int tabWidth = (contentWidth - 4) / 2;
            for (int group = 0; group < GROUPS.length; group++) {
                addButton(new MenuButton(FIRST_TAB + group, panelX + PADDING + group * (tabWidth + 4),
                    panelY + 55, tabWidth, 18, nav(GROUP_KEYS[group]), "", ItemStack.EMPTY, tab == group));
            }
            addGroup(tab, panelX + PADDING, panelY + rowsTop, cardHeight);
        }
        boolean tiny=contentWidth<220;
        String guide = tiny?nav("helpShort"):tr("guide.button");
        int cap = Math.max(34,(contentWidth-52)/3);
        guideWidth = Math.min(cap, Math.max(46, fontRenderer.getStringWidth(guide) + 12));
        addButton(new MenuButton(GUIDE, panelX + panelWidth - PADDING - guideWidth, panelY + 5,
                guideWidth, 18, guide, tr("guide.tooltip"), ItemStack.EMPTY, false));
        String pins = tiny?nav("pinsShort"):nav("pins",navigation.favorites().size());
        toolsWidth = Math.min(cap,Math.max(46,fontRenderer.getStringWidth(pins)+14));
        addButton(new MenuButton(FAVORITES, panelX+panelWidth-PADDING-guideWidth-4-toolsWidth, panelY+5,
                toolsWidth, 18, pins, nav("pinsHelp"), ItemStack.EMPTY, false));
        String badge = conflictCount == 0 ? "" : "! " + conflictCount + "  ";
        String keys = tiny?(conflictCount==0?nav("shortcutsShort"):"! "+conflictCount):badge+ShortcutScreen.tr("short");
        shortcutWidth = Math.min(cap, fontRenderer.getStringWidth(keys)+12);
        MenuButton shortcut = addButton(new MenuButton(SHORTCUTS,
                panelX+panelWidth-PADDING-guideWidth-toolsWidth-8-shortcutWidth, panelY+5,
                shortcutWidth,18,keys,shortcutDetail,ItemStack.EMPTY,false));
        if (conflictCount>0) shortcut.packedFGColour=0xFFC05A;
        addButton(new MenuButton(CLEAR_SEARCH, panelX + panelWidth - PADDING - 20, panelY + 33,
                20, 20, "\u00d7", tr("search.clear"), ItemStack.EMPTY, false)).enabled = !query.isEmpty();
        int gap = tiny ? 3 : GUTTER;
        int perfWidth=Math.min(76, contentWidth/5);
        int available = contentWidth - 4 * gap - perfWidth;
        int doneWidth = available / 5;
        int keysWidth = (available - doneWidth) / 3;
        int backupWidth = available - doneWidth - 2 * keysWidth;
        addButton(new MenuButton(CONTROLS, panelX + PADDING, panelY + footerTop,
            keysWidth, 20, nav(tiny?"keysShort":"keys"), tr("detail.2"), ItemStack.EMPTY, false));
        addButton(new MenuButton(BACKUP, panelX + PADDING + keysWidth + gap, panelY + footerTop,
            backupWidth, 20, nav(tiny?"backupsShort":"BACKUPS"), nav("BACKUPS.tip"), ItemStack.EMPTY, false));
        addButton(new MenuButton(COMPATIBILITY, panelX + PADDING + keysWidth + backupWidth + 2 * gap,
            panelY + footerTop, keysWidth, 20, tiny?nav("compatShort"):tr("entry.21"),tr("detail.21"),ItemStack.EMPTY,false));
        addButton(new MenuButton(PERFORMANCE,panelX+panelWidth-PADDING-doneWidth-gap-perfWidth,panelY+footerTop,
            perfWidth,20,nav(perfWidth<61?"perfShort":"PERFORMANCE"),nav("PERFORMANCE.tip"),ItemStack.EMPTY,false));
        addButton(new MenuButton(DONE, panelX + panelWidth - PADDING - doneWidth, panelY + footerTop,
            doneWidth, 20, I18n.format("gui.done"), "", ItemStack.EMPTY, true));
        header=fit(fontRenderer, twoColumns ? tr("title") : "CE QoL", panelWidth - 2 * PADDING - guideWidth - toolsWidth - shortcutWidth - 12);
        sectionHint=fit(fontRenderer,nav("hint"),panelWidth-2*PADDING);
        searchHint=fit(fontRenderer,tr("search.hint"),search.width-8);
        noMatches=fit(fontRenderer,tr("search.empty"),panelWidth-24);
        if(showResults) resultCount=fit(fontRenderer,I18n.format(PREFIX+"search.count",
                results.size(),resultPage+1,resultPages()),panelWidth-70);
    }

    private int resultPages() { return Math.max(1, (results.size() + RESULTS_PER_PAGE - 1) / RESULTS_PER_PAGE); }

    private void addResults(int contentWidth) {
        int start = resultPage * RESULTS_PER_PAGE;
        for (int i = start; i < Math.min(start + RESULTS_PER_PAGE, results.size()); i++) {
            Result result = results.get(i);
            int y = panelY + rowsTop + (i - start) * (cardHeight + 4);
            ItemStack image = icon(result.entry.screen);
            int available = contentWidth - (image.isEmpty() || cardHeight < 20 ? 8 : 45);
            String source = result.entry.source();
            String title = SettingLabel.inline(fontRenderer, available, result.title, source);
            String detail = !source.isEmpty() && !source.equalsIgnoreCase(result.title) && title.equals(result.title)
                    ? SettingLabel.full(result.location, source) : result.location;
            addButton(new MenuButton(FIRST_RESULT + i, panelX + PADDING, y, contentWidth, cardHeight,
                    title, detail, image, false));
        }
        if (resultPages() > 1) {
            int right = panelX + panelWidth - PADDING;
            addButton(new MenuButton(PREVIOUS_RESULT_PAGE, right - 43, panelY + 53,
                    20, 16, "<", "", ItemStack.EMPTY, false)).enabled = resultPage > 0;
            addButton(new MenuButton(NEXT_RESULT_PAGE, right - 20, panelY + 53,
                    20, 16, ">", "", ItemStack.EMPTY, false)).enabled = resultPage + 1 < resultPages();
        }
    }

    private int columnX(int group) {
        return panelX + PADDING + group * (columnWidth + GUTTER);
    }

    private void addGroup(int group, int x, int y, int cardHeight) {
        for (int id : GROUPS[group]) {
            Category groupEntry = Category.values()[id - FIRST_CATEGORY];
            addButton(new MenuButton(id, x, y, columnWidth, cardHeight, I18n.format(groupEntry.key()),
                    I18n.format(groupEntry.key()+".tip"),icon(id),navigation.last==groupEntry));
            y += cardHeight + 4;
        }
    }

    private static ItemStack icon(int id) {
        switch (id) {
            case 30: return new ItemStack(Items.COMPASS);
            case 31: return new ItemStack(Blocks.CRAFTING_TABLE);
            case 32: return new ItemStack(Blocks.ANVIL);
            case 33: return new ItemStack(Items.MAP);
            case 34: return new ItemStack(Items.FISHING_ROD);
            case 35: return new ItemStack(Items.BOOK);
            case 36: return new ItemStack(Blocks.JUKEBOX);
            case 37: return new ItemStack(Items.WRITABLE_BOOK);
            case TEMPERATURE: return new ItemStack(Items.BLAZE_POWDER);
            case THIRST: return new ItemStack(Items.WATER_BUCKET);
            case HUD_EDITOR: return new ItemStack(Items.COMPASS);
            case QUALITY: return new ItemStack(Blocks.ANVIL);
            case SHORTCUTS:
            case CONTROLS: return new ItemStack(Items.REPEATER);
            case AUTO_FISH: return new ItemStack(Blocks.TRIPWIRE_HOOK);
            case FISHING_SETTINGS: return new ItemStack(Items.FISHING_ROD);
            case PRESETS: return new ItemStack(Items.WRITABLE_BOOK);
            case FEATURES: return new ItemStack(Items.BOOK);
            case TOOLS: return new ItemStack(Blocks.CHEST);
            case BACKUP: return new ItemStack(Items.WRITTEN_BOOK);
            case SHARED_SETTINGS: return new ItemStack(Items.WRITABLE_BOOK);
            default: return ItemStack.EMPTY;
        }
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (!button.enabled) return;
        switch (button.id) {
            case PERFORMANCE: mc.displayGuiScreen(new CategoryScreen(this,Category.PERFORMANCE,null)); break;
            case RECENT: mc.displayGuiScreen(new CategoryScreen(this,Category.RECENT,null)); break;
            case CLEAR_SEARCH: setQuery(""); break;
            case PREVIOUS_RESULT_PAGE: turnResults(-1); break;
            case NEXT_RESULT_PAGE: turnResults(1); break;
            case FIRST_TAB:
            case FIRST_TAB + 1:
                tab = button.id - FIRST_TAB;
                rebuildButtons();
                break;
            default:
                if (button.id >= FIRST_RESULT) {
                    openSetting(results.get(button.id-FIRST_RESULT).entry);
                } else if(button.id>=QUICK && button.id<QUICK+quick.size()) {
                    openSetting(quick.get(button.id-QUICK));
                } else if (button.id>=FIRST_CATEGORY && button.id<FIRST_CATEGORY+8) {
                    mc.displayGuiScreen(new CategoryScreen(this,Category.values()[button.id-FIRST_CATEGORY],null));
                } else if (button.id==FAVORITES || button.id==BACKUP) {
                    mc.displayGuiScreen(new CategoryScreen(this,button.id==BACKUP?Category.BACKUPS:Category.FAVORITES,null));
                } else if (button.id==DONE) mc.displayGuiScreen(parent);
                else if (button.id==GUIDE) mc.displayGuiScreen(new WelcomeScreen(this,false));
                else openEntry(this,button.id,-1,null);
                break;
        }
    }

    private void openSetting(SettingsSearch.Entry entry) {
        if(entry.feature!=null || entry==SettingsSearch.Entry.PLAN_BOOKS || entry==SettingsSearch.Entry.QUICK_POINT
                || entry==SettingsSearch.Entry.ENCHANT_OFFERS) {
            mc.displayGuiScreen(new CategoryScreen(this,Category.of(entry),entry));
        } else if(entry==SettingsSearch.Entry.FISHING_KEY && com.northwestwind.forgeautofish.keybind.KeyBinds.autofish!=null) {
            mc.displayGuiScreen(new ShortcutScreen(this,com.northwestwind.forgeautofish.keybind.KeyBinds.autofish));
        } else if(entry.screen==TOOLS) mc.displayGuiScreen(toolPage(this,entry,CategoryDraft.tool(entry)!=null));
        else openEntry(this,entry.screen,entry.control,entry.feature);
    }

    static void openEntry(GuiScreen from,int id,int control,Feature feature) {
        Minecraft mc=Minecraft.getMinecraft();
        switch (id) {
            case TEMPERATURE: mc.displayGuiScreen(new GuiHudConfig(from, control)); break;
            case CONTROLS: mc.displayGuiScreen(new VisualControlsScreen(from)); break;
            case SHORTCUTS: mc.displayGuiScreen(new ShortcutScreen(from,null)); break;
            case THIRST: mc.displayGuiScreen(new ThirstPreviewConfigScreen(from, control)); break;
            case QUALITY: mc.displayGuiScreen(new FeatureConfigScreen(from, Feature.QUALITY_PANEL)); break;
            case AUTO_FISH:
                mc.displayGuiScreen(new VisualControlsScreen(from, I18n.format("key.categories.forgeautofish")));
                break;
            case FISHING_SETTINGS: mc.displayGuiScreen(new AutoFishConfigScreen(from, control)); break;
            case PRESETS: mc.displayGuiScreen(new PresetConfigScreen(from)); break;
            case HUD_EDITOR: mc.displayGuiScreen(new UnifiedHudEditor(from)); break;
            case FEATURES: mc.displayGuiScreen(new FeatureConfigScreen(from, feature)); break;
            case TOOLS: mc.displayGuiScreen(new dev.rlcraftceaddons.ceqol.client.tools.ClientToolsScreen(from,control)); break;
            case COMPATIBILITY: mc.displayGuiScreen(CompatibilityReport.open(from,mc)); break;
            case BACKUP: mc.displayGuiScreen(new PersonalBackupScreen(from)); break;
            case SHARED_SETTINGS: mc.displayGuiScreen(new SharedSettingsScreen(from)); break;
            default: break;
        }
    }

    static String nav(String key,Object... args) { return I18n.format("ceqol.nav."+key,args); }

    void openGuide() {
        List<Line> content = new ArrayList<>();
        content.add(new Line(tr("guide.search"), 0xCCCCCC));
        content.add(new Line(nav("guide"), 0xCCCCCC));
        for (int id : new int[]{TEMPERATURE, THIRST, HUD_EDITOR, CONTROLS, FISHING_SETTINGS, QUALITY, TOOLS}) {
            content.add(new Line(tr("entry." + id), 0xFFFFFF));
            content.add(new Line(tr("guide." + id), 0xCCCCCC));
        }
        content.add(new Line(tr("guide.drops_title"), 0xFFFFFF));
        content.add(new Line(tr("guide.drops"), 0xCCCCCC));
        content.add(new Line(tr("guide.rs_title"), 0xFFFFFF));
        content.add(new Line(tr("guide.rs"), 0xCCCCCC));
        content.add(new Line(I18n.format("ceqolbackup.home_title"), 0xFFFFFF));
        content.add(new Line(tr("guide.backups"), 0xCCCCCC));
        mc.displayGuiScreen(SettingsChangesScreen.guide(this, content, tr("guide.title")));
    }

    @Override protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (!compact && !query.isEmpty()) setQuery("");
            else mc.displayGuiScreen(parent);
        } else if (!compact && keyCode == Keyboard.KEY_F && GuiScreen.isCtrlKeyDown()) {
            search.setFocused(true);
            keyboardFocus = -1;
        } else if (!compact && keyCode == Keyboard.KEY_TAB) {
            search.setFocused(false);
            tabToButton(GuiScreen.isShiftKeyDown() ? -1 : 1);
        } else if (!compact && showResults && (keyCode == Keyboard.KEY_DOWN || keyCode == Keyboard.KEY_UP)) {
            focusResult(keyCode == Keyboard.KEY_DOWN ? 1 : -1);
        } else if (!compact && showResults && (keyCode == Keyboard.KEY_NEXT || keyCode == Keyboard.KEY_PRIOR)) {
            turnResults(keyCode == Keyboard.KEY_NEXT ? 1 : -1);
        } else if (!compact && (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER)) {
            int chosen = keyboardFocus;
            if (chosen < 0 && showResults && !results.isEmpty()) chosen = FIRST_RESULT + resultPage * RESULTS_PER_PAGE;
            for (GuiButton button : buttonList) {
                if (button.id == chosen && button.visible && button.enabled) {
                    button.playPressSound(mc.getSoundHandler());
                    actionPerformed(button);
                    return;
                }
            }
        } else if (!compact && search.textboxKeyTyped(typedChar, keyCode)) {
            if (!query.equals(search.getText())) updateQuery(search.getText());
        } else {
            super.keyTyped(typedChar, keyCode);
        }
    }

    @Override protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0) keyboardFocus = -1;
        if (search != null) search.mouseClicked(mouseX, mouseY, mouseButton);
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    private void setQuery(String value) {
        search.setText(value);
        updateQuery(value);
    }

    private void updateQuery(String value) {
        query = value;
        resultPage = 0;
        keyboardFocus = -1;
        refreshResults();
    }

    private void turnResults(int direction) {
        int next = Math.max(0, Math.min(resultPages() - 1, resultPage + direction));
        if (next == resultPage) return;
        resultPage = next;
        keyboardFocus = -1;
        rebuildButtons();
    }

    private void focusResult(int direction) {
        int first = resultPage * RESULTS_PER_PAGE, last = Math.min(first + RESULTS_PER_PAGE, results.size()) - 1;
        if (last < first) return;
        int selected = keyboardFocus - FIRST_RESULT;
        if (selected < first || selected > last) selected = direction > 0 ? first : last;
        else selected = Math.max(first, Math.min(last, selected + direction));
        keyboardFocus = FIRST_RESULT + selected;
    }

    @Override public void updateScreen() {
        if (!compact && mc.currentScreen==this && navigation.firstVisit() && query.isEmpty()) {
            navigation.dismiss();
            mc.displayGuiScreen(new WelcomeScreen(this,true));
            return;
        }
        if (search != null) search.updateCursorCounter();
    }

    @Override public void onGuiClosed() {
        if (search != null) search.setFocused(false);
        if (repeatCaptured) {
            Keyboard.enableRepeatEvents(previousRepeat);
            repeatCaptured = false;
        }
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        if (!compact && showResults && Mouse.getEventDWheel() != 0) turnResults(Mouse.getEventDWheel() > 0 ? -1 : 1);
    }

    private void tabToButton(int direction) {
        int size = buttonList.size();
        int index = direction > 0 ? -1 : 0;
        for (int position = 0; position < size; position++) {
            if (buttonList.get(position).id == keyboardFocus) index = position;
        }
        for (int attempt = 0; attempt < size; attempt++) {
            index = Math.floorMod(index + direction, size);
            GuiButton next = buttonList.get(index);
            if (next.visible && next.enabled) {
                keyboardFocus = next.id;
                return;
            }
        }
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        if (compact) {
            if (height >= 44) drawCenteredString(fontRenderer, fit(fontRenderer, tr("title"), width - 8),
                width / 2, 10, 0xFFFFFF);
            if (height >= 70) drawCenteredString(fontRenderer,
                fit(fontRenderer, I18n.format("ceqol.config.window_small"), width - 8),
                width / 2, height / 2 - 6, 0xDDDDDD);
        } else {
            drawHeadings();
            search.drawTextBox();
            if (query.isEmpty() && !search.isFocused()) {
                fontRenderer.drawString(searchHint,
                        search.x + 4, search.y + (search.height - fontRenderer.FONT_HEIGHT) / 2, MUTED_INK);
            }
            if (showResults) {
                drawString(fontRenderer, resultCount,
                        panelX + PADDING, panelY + 57, INK);
                if (results.isEmpty()) {
                    drawCenteredString(fontRenderer, noMatches,
                            width / 2, panelY + rowsTop + 18, INK);
                }
            }
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (!compact) {
            for (GuiButton button : buttonList) {
                if (!(button instanceof MenuButton)) continue;
                MenuButton entry = (MenuButton)button;
                if ((entry.isMouseOver() || entry.hasKeyboardFocus()) && entry.hasTip) {
                    if (detailLine && !showResults && !entry.detail.isEmpty()
                            && entry.inlineTip) {
                        drawCenteredString(fontRenderer, entry.detail, width / 2, panelY + footerTop - 17, 0xCCCCCC);
                        break;
                    }
                    GuiUtils.drawHoveringText(ItemStack.EMPTY, entry.detail.isEmpty()
                        ? Collections.singletonList(entry.displayString) : Arrays.asList(entry.displayString, entry.detail),
                        mouseX, mouseY, width, height, Math.min(210, width - 16), fontRenderer);
                    break;
                }
            }
        }
    }

    private void drawHeadings() {
        drawString(fontRenderer, header,
                panelX + PADDING, panelY + 10, 0xFFFFFF);
        if (twoColumns && !showResults && !quickRow) {
            drawString(fontRenderer,sectionHint,panelX+PADDING,panelY+57,MUTED_INK);
        }
        int dividerY = panelY + footerTop - 4;
        drawRect(panelX + PADDING, dividerY, panelX + panelWidth - PADDING, dividerY + 1, 0xAA808080);
    }

    private static String tr(String key) {
        return I18n.format(PREFIX + key);
    }

    private final class MenuButton extends ConfigButton {
        private final String detail;
        private final ItemStack icon;
        private boolean hasTip, inlineTip, unicode, bidi, hints;
        private FontRenderer measured;
        private int space, lineHeight;
        private String title, hint, source;

        private void measure(FontRenderer font, int available, boolean showHint) {
            if (measured == font && lineHeight == font.FONT_HEIGHT && unicode == font.getUnicodeFlag()
                    && bidi == font.getBidiFlag() && space == available && hints == showHint
                    && displayString.equals(source)) return;
            measured = font;
            lineHeight = font.FONT_HEIGHT;
            unicode = font.getUnicodeFlag();
            bidi = font.getBidiFlag();
            space = available;
            hints = showHint;
            source = displayString;
            title = fit(font, source, space);
            hint = showHint ? fit(font, detail, space) : "";
            hasTip = !title.equals(source) || !hint.equals(detail);
            inlineTip = !detail.isEmpty() && font.getStringWidth(detail) <= panelWidth - 2 * PADDING
                    && font.getStringWidth(source) <= width - (icon.isEmpty() ? 8 : 45);
        }

        MenuButton(int id, int x, int y, int width, int height, String title, String detail, ItemStack icon, boolean activeTab) {
            super(id, x, y, width, height, title);
            this.detail = detail;
            this.icon = icon;
            if (id == DONE) primary();
            else selected(activeTab);
        }

        @Override protected boolean hasKeyboardFocus() {
            return keyboardFocus == id;
        }

        @Override protected void drawContents(Minecraft minecraft, int labelColor) {
            FontRenderer font = minecraft.fontRenderer;
            if (icon.isEmpty() || height < 20) {
                measure(font, width - 8, false);
                super.drawContents(minecraft, labelColor);
                return;
            }
            int iconY = y + (height - 20) / 2;
            drawRect(x + 5, iconY, x + 25, iconY + 20, 0xFF303030);
            drawRect(x + 6, iconY + 1, x + 24, iconY + 19, 0xFF777777);
            GlStateManager.enableDepth();
            RenderHelper.enableGUIStandardItemLighting();
            try {
                minecraft.getRenderItem().renderItemIntoGUI(icon, x + 7, iconY + 2);
            } finally {
                RenderHelper.disableStandardItemLighting();
                GlStateManager.disableDepth();
                GlStateManager.color(1F, 1F, 1F, 1F);
            }
            int available = width - (enabled ? 45 : 36);
            int centerY = y + height / 2;
            boolean showHint = showResults && height >= 25;
            measure(font, available, showHint);
            font.drawStringWithShadow(title, x + 31,
                    centerY - (showHint ? font.FONT_HEIGHT + 1 : font.FONT_HEIGHT / 2), labelColor);
            if (showHint) font.drawStringWithShadow(hint, x + 31, centerY + 2, 0xD0D0D0);
            if (enabled) {
                int arrow = x + width - 9;
                int color = 0xFF000000 | labelColor;
                drawRect(arrow, centerY - 2, arrow + 1, centerY - 1, color);
                drawRect(arrow + 1, centerY - 1, arrow + 2, centerY + 2, color);
                drawRect(arrow, centerY + 2, arrow + 1, centerY + 3, color);
            }
        }
    }

    static GuiScreen toolPage(GuiScreen parent,SettingsSearch.Entry entry,boolean category) {
        if(category && dev.rlcraftceaddons.ceqol.client.tools.ToolBasics.supports(CategoryDraft.tool(entry)))
            return new dev.rlcraftceaddons.ceqol.client.tools.ToolBasics(parent,CategoryDraft.tool(entry),entry.control,entry.titleKey);
        switch(entry) {
            case ITEM_LOCK:return new dev.rlcraftceaddons.ceqol.client.tools.LockSettingsScreen(parent);
            case CAMERA:return new dev.rlcraftceaddons.ceqol.client.tools.CameraSettingsScreen(parent);
            case DROP_HIGHLIGHT:return new dev.rlcraftceaddons.ceqol.client.tools.DropScreen(parent);
            default:
                if(category) return new dev.rlcraftceaddons.ceqol.client.tools.ClientToolsScreen(parent,entry.control,CategoryDraft.tool(entry));
                dev.rlcraftceaddons.ceqol.client.tools.ClientToolsScreen page=
                        new dev.rlcraftceaddons.ceqol.client.tools.ClientToolsScreen(parent,Math.max(0,entry.control));
                return entry.toolButton()<0?page:page.highlightOption(entry.toolButton());
        }
    }
}
