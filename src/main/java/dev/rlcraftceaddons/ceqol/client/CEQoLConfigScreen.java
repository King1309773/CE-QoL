package dev.rlcraftceaddons.ceqol.client;

import static dev.rlcraftceaddons.ceqol.client.ConfigButton.INK;
import static dev.rlcraftceaddons.ceqol.client.ConfigButton.MUTED_INK;
import static dev.rlcraftceaddons.ceqol.client.ConfigButton.fit;

import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.client.SettingsChangesScreen.Line;
import dev.rlcraftceaddons.ceqol.client.SettingsSearch.Result;
import dev.rlcraftceaddons.sdtemperaturehud.client.config.GuiHudConfig;
import dev.rlcraftceaddons.visualcontrols.client.VisualControlsScreen;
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
            SHARED_SETTINGS = 16, TOOLS = 18;
    private static final int FIRST_TAB = 10;
    private static final int CLEAR_SEARCH = 12, PREVIOUS_RESULT_PAGE = 13, NEXT_RESULT_PAGE = 14;
    private static final int GUIDE = 17;
    private static final int FIRST_RESULT = 100, RESULTS_PER_PAGE = 4;
    private static final int[][] GROUPS = {
        {TEMPERATURE, THIRST, HUD_EDITOR, QUALITY},
        {CONTROLS, AUTO_FISH, FISHING_SETTINGS, PRESETS}
    };
    private static final String[] GROUP_KEYS = {"display", "play"};
    private static final String PREFIX = "ceqol.config.home.";
    private static final int PADDING = 10;
    private static final int GUTTER = 8;

    private final GuiScreen parent;
    private boolean compact, twoColumns, showResults, repeatCaptured, previousRepeat, detailLine;
    private int panelX, panelY, panelWidth, panelHeight, columnWidth;
    private int tab, keyboardFocus = -1;
    private int rowsTop, cardHeight, footerTop, resultPage, guideWidth, toolsWidth;
    private GuiTextField search;
    private String query = "";
    private List<Result> index = Collections.emptyList(), results = Collections.emptyList();

    public CEQoLConfigScreen(GuiScreen parent) {
        this.parent = parent;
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

        twoColumns = width >= 320 && height >= 224;
        panelWidth = Math.min(twoColumns ? 404 : 286, width - 16);
        rowsTop = twoColumns ? 70 : 77;
        detailLine = twoColumns && height >= 240;
        int detailSpace = detailLine ? 15 : 0;
        cardHeight = Math.min(26, (height - rowsTop - 52 - detailSpace) / 4);
        footerTop = rowsTop + 4 * cardHeight + 3 * 4 + 9 + detailSpace;
        panelHeight = footerTop + 28;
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
        index = SettingsSearch.index(key -> I18n.format(key));
        refreshResults();
    }

    private void refreshResults() {
        showResults = !SettingsSearch.normalizedQuery(query).isEmpty();
        results = SettingsSearch.find(index, query);
        resultPage = Math.min(resultPage, resultPages() - 1);
        rebuildButtons();
    }

    private void rebuildButtons() {
        buttonList.clear();
        int contentWidth = panelWidth - 2 * PADDING;
        if (showResults) {
            addResults(contentWidth);
        } else if (twoColumns) {
            for (int group = 0; group < GROUPS.length; group++) {
                addGroup(group, columnX(group), panelY + rowsTop, cardHeight);
            }
        } else {
            int tabWidth = (contentWidth - 4) / 2;
            for (int group = 0; group < GROUPS.length; group++) {
                addButton(new MenuButton(FIRST_TAB + group, panelX + PADDING + group * (tabWidth + 4),
                    panelY + 55, tabWidth, 18, tr(GROUP_KEYS[group]), "", ItemStack.EMPTY, tab == group));
            }
            addGroup(tab, panelX + PADDING, panelY + rowsTop, cardHeight);
        }
        String guide = tr("guide.button");
        guideWidth = Math.min((contentWidth - GUTTER) / 2, Math.max(46, fontRenderer.getStringWidth(guide) + 12));
        addButton(new MenuButton(GUIDE, panelX + panelWidth - PADDING - guideWidth, panelY + 5,
                guideWidth, 18, guide, tr("guide.tooltip"), ItemStack.EMPTY, false));
        toolsWidth = Math.min((contentWidth - guideWidth - 8) / 2,
                Math.max(46, fontRenderer.getStringWidth(tr("entry.18")) + 14));
        addButton(new MenuButton(TOOLS, panelX+panelWidth-PADDING-guideWidth-4-toolsWidth, panelY+5,
                toolsWidth, 18, tr("entry.18"), tr("detail.18"), ItemStack.EMPTY, false));
        addButton(new MenuButton(CLEAR_SEARCH, panelX + panelWidth - PADDING - 20, panelY + 33,
                20, 20, "\u00d7", tr("search.clear"), ItemStack.EMPTY, false)).enabled = !query.isEmpty();
        int available = contentWidth - 2 * GUTTER;
        int doneWidth = Math.min(92, available / 3);
        int featureWidth = (available - doneWidth) / 2;
        int backupWidth = available - doneWidth - featureWidth;
        addButton(new MenuButton(FEATURES, panelX + PADDING, panelY + footerTop,
            featureWidth, 20, tr("entry.9"), tr("detail.9"), ItemStack.EMPTY, false));
        addButton(new MenuButton(BACKUP, panelX + PADDING + featureWidth + GUTTER, panelY + footerTop,
            backupWidth, 20, I18n.format("ceqolbackup.home_title"), I18n.format("ceqolbackup.home_detail"),
            ItemStack.EMPTY, false));
        addButton(new MenuButton(DONE, panelX + panelWidth - PADDING - doneWidth, panelY + footerTop,
            doneWidth, 20, I18n.format("gui.done"), "", ItemStack.EMPTY, true));
    }

    private int resultPages() { return Math.max(1, (results.size() + RESULTS_PER_PAGE - 1) / RESULTS_PER_PAGE); }

    private void addResults(int contentWidth) {
        int start = resultPage * RESULTS_PER_PAGE;
        for (int i = start; i < Math.min(start + RESULTS_PER_PAGE, results.size()); i++) {
            Result result = results.get(i);
            int y = panelY + rowsTop + (i - start) * (cardHeight + 4);
            addButton(new MenuButton(FIRST_RESULT + i, panelX + PADDING, y, contentWidth, cardHeight,
                    result.title, result.location, icon(result.entry.screen), false));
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
            addButton(new MenuButton(id, x, y, columnWidth, cardHeight,
                tr("entry." + id), tr("detail." + id), icon(id), false));
            y += cardHeight + 4;
        }
    }

    private static ItemStack icon(int id) {
        switch (id) {
            case TEMPERATURE: return new ItemStack(Items.BLAZE_POWDER);
            case THIRST: return new ItemStack(Items.WATER_BUCKET);
            case HUD_EDITOR: return new ItemStack(Items.COMPASS);
            case QUALITY: return new ItemStack(Blocks.ANVIL);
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
                    Result result = results.get(button.id - FIRST_RESULT);
                    openEntry(result.entry.screen, result.entry.control, result.entry.feature);
                } else {
                    openEntry(button.id, -1, null);
                }
                break;
        }
    }

    private void openEntry(int id, int control, Feature feature) {
        switch (id) {
            case DONE: mc.displayGuiScreen(parent); break;
            case TEMPERATURE: mc.displayGuiScreen(new GuiHudConfig(this, control)); break;
            case CONTROLS: mc.displayGuiScreen(new VisualControlsScreen(this)); break;
            case THIRST: mc.displayGuiScreen(new ThirstPreviewConfigScreen(this, control)); break;
            case QUALITY: mc.displayGuiScreen(new FeatureConfigScreen(this, Feature.QUALITY_PANEL)); break;
            case AUTO_FISH:
                mc.displayGuiScreen(new VisualControlsScreen(this, I18n.format("key.categories.forgeautofish")));
                break;
            case FISHING_SETTINGS: mc.displayGuiScreen(new AutoFishConfigScreen(this, control)); break;
            case PRESETS: mc.displayGuiScreen(new PresetConfigScreen(this)); break;
            case HUD_EDITOR: mc.displayGuiScreen(new UnifiedHudEditor(this)); break;
            case FEATURES: mc.displayGuiScreen(new FeatureConfigScreen(this, feature)); break;
            case TOOLS: mc.displayGuiScreen(new dev.rlcraftceaddons.ceqol.client.tools.ClientToolsScreen(this,control)); break;
            case BACKUP: mc.displayGuiScreen(new PersonalBackupScreen(this)); break;
            case SHARED_SETTINGS: mc.displayGuiScreen(new SharedSettingsScreen(this)); break;
            case GUIDE: openGuide(); break;
            default: break;
        }
    }

    private void openGuide() {
        List<Line> content = new ArrayList<>();
        content.add(new Line(tr("guide.search"), 0xCCCCCC));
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
                fontRenderer.drawString(fit(fontRenderer, tr("search.hint"), search.width - 8),
                        search.x + 4, search.y + (search.height - fontRenderer.FONT_HEIGHT) / 2, MUTED_INK);
            }
            if (showResults) {
                String count = I18n.format(PREFIX + "search.count", results.size(), resultPage + 1, resultPages());
                drawString(fontRenderer, fit(fontRenderer, count, panelWidth - 70),
                        panelX + PADDING, panelY + 57, INK);
                if (results.isEmpty()) {
                    drawCenteredString(fontRenderer, fit(fontRenderer, tr("search.empty"), panelWidth - 24),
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
                            && fontRenderer.getStringWidth(entry.detail) <= panelWidth - 2 * PADDING
                            && fontRenderer.getStringWidth(entry.displayString) <= entry.width - (entry.icon.isEmpty() ? 8 : 45)) {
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
        drawString(fontRenderer, fit(fontRenderer, tr("title"), panelWidth - 2 * PADDING - guideWidth - toolsWidth - 4 - GUTTER),
                panelX + PADDING, panelY + 10, 0xFFFFFF);
        if (twoColumns && !showResults) {
            for (int group = 0; group < GROUPS.length; group++) {
                int x = columnX(group);
                drawString(fontRenderer, fit(fontRenderer, tr(GROUP_KEYS[group]), columnWidth),
                    x, panelY + 57, INK);
                drawRect(x, panelY + 67, x + columnWidth, panelY + 68, 0xAA808080);
            }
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
        private boolean hasTip;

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
            if (icon.isEmpty() || height < 23) {
                hasTip = !detail.isEmpty() || font.getStringWidth(displayString) > width - 8;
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
            String title = fit(font, displayString, available);
            boolean showHint = showResults && height >= 25;
            font.drawStringWithShadow(title, x + 31,
                    centerY - (showHint ? font.FONT_HEIGHT + 1 : font.FONT_HEIGHT / 2), labelColor);
            String hint = showHint ? fit(font, detail, available) : "";
            if (showHint) font.drawStringWithShadow(hint, x + 31, centerY + 2, 0xD0D0D0);
            hasTip = !title.equals(displayString) || !hint.equals(detail);
            if (enabled) {
                int arrow = x + width - 9;
                int color = 0xFF000000 | labelColor;
                drawRect(arrow, centerY - 2, arrow + 1, centerY - 1, color);
                drawRect(arrow + 1, centerY - 1, arrow + 2, centerY + 2, color);
                drawRect(arrow, centerY + 2, arrow + 1, centerY + 3, color);
            }
        }
    }
}
