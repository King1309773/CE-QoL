package dev.rlcraftceaddons.sdtemperaturehud.client.config;

import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import dev.rlcraftceaddons.ceqol.client.ConfigSlider;
import dev.rlcraftceaddons.ceqol.client.SettingsChangesScreen;
import dev.rlcraftceaddons.sdtemperaturehud.client.AnalysisDisplayMode;
import dev.rlcraftceaddons.sdtemperaturehud.client.TemperatureAnalysisKey;
import dev.rlcraftceaddons.sdtemperaturehud.client.editor.HudEditorLauncher;
import dev.rlcraftceaddons.sdtemperaturehud.client.editor.HudLayoutDefaults;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.config.GuiSlider;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** A single, draft-based settings surface with four predictable pages. */
public final class GuiHudConfig extends GuiScreen {
    private static final int FIELD_HEIGHT = 18;
    private static final int PREVIOUS_PAGE = 901;
    private static final int NEXT_PAGE = 902;
    private static final int SCROLL_UP = 903;
    private static final int SCROLL_DOWN = 904;
    private static final int GUIDE = 905;
    private static final String LANG = "sdtemperaturehud.settings.";
    private final GuiScreen parent;
    private final int searchTarget;
    private final SettingsWorkingCopy draft = SettingsWorkingCopy.fromConfig();
    private final Map<Integer, GuiSlider> sliders = new LinkedHashMap<Integer, GuiSlider>();
    private final Map<ThemeColorField, GuiTextField> colorFields =
        new EnumMap<ThemeColorField, GuiTextField>(ThemeColorField.class);
    private final Map<Integer, GuiTextField> positionFields = new LinkedHashMap<Integer, GuiTextField>();
    private final Map<GuiButton, String> tooltips = new LinkedHashMap<GuiButton, String>();
    private final List<GuiButton> contentButtons = new ArrayList<GuiButton>();
    private final List<GuiTextField> textFields = new ArrayList<GuiTextField>();
    private final String[] positionText = new String[4];
    private final boolean[] positionEdited = new boolean[4];
    private SettingsScreenLayout layout;
    private HudPreviewRenderer preview;
    private int page, section, listPage, scene = 1;
    private int scroll, maxScroll;
    private int guideWidth;
    private GuiButton scrollUp, scrollDown;
    private ThemeColorField invalidColor;
    private int invalidPosition = -1;
    private String error;
    private boolean applied;
    private boolean revealSearchTarget;
    private String currentAnalysisAction;

    public GuiHudConfig(GuiScreen parentScreen) { this(parentScreen, -1); }
    public GuiHudConfig(GuiScreen parentScreen, int searchTarget) {
        this.parent = parentScreen;
        this.searchTarget = searchTarget;
        revealSearchTarget = searchTarget >= 0;
        if (searchTarget >= 700 && searchTarget <= 704) page = 2;
    }

    @Override public void initGui() {
        syncControls();
        clearBindings();
        Keyboard.enableRepeatEvents(true);
        int oldRows = layout == null ? 1 : layout.rows();
        layout = SettingsScreenLayout.forScreen(width, height);
        listPage = listPage * oldRows / layout.rows();
        preview = new HudPreviewRenderer(mc);
        preview.initializePositions(draft, width, height);
        currentAnalysisAction = analysisAction();
        if (positionText[0] == null) refreshPositionText(-1);
        int tabWidth = (layout.width - 6) / 4;
        for (int index = 0; index < 4; index++) {
            ConfigButton tab = button(100 + index, layout.left + index * (tabWidth + 2),
                layout.tabsY, tabWidth, tr("page." + index), LANG + "intro." + index).selected(index == page);
            tab.enabled = index != page;
        }
        if (page == 0) buildCommon();
        else if (page == 1) buildAppearance();
        else if (page == 2) buildHints();
        else buildAdvanced();
        initContentScroll();
        ConfigButton.highlight(buttonList, searchTarget);
        if (revealSearchTarget) {
            for (GuiButton button : contentButtons) {
                if (button.id == searchTarget) {
                    if (button.y + button.height > layout.contentBottom) {
                        setContentScroll(scroll + button.y + button.height - layout.contentBottom);
                    }
                    revealSearchTarget = false;
                    break;
                }
            }
        }
        int size = Math.min(100, (layout.width - 16) / 3);
        int left = width / 2 - (size * 3 + 16) / 2;
        button(1, left, layout.footerY, size, tr("apply"), LANG + "apply.tooltip");
        button(2, left + size + 8, layout.footerY, size, tr("done"), LANG + "done.tooltip").primary();
        button(3, left + (size + 8) * 2, layout.footerY, size, tr("cancel"), LANG + "cancel.tooltip");
        String guideLabel = tr("guide");
        guideWidth = Math.min(fontRenderer.getStringWidth(guideLabel) + 12, layout.width / 2);
        buttonList.add(new ConfigButton(GUIDE, layout.left + layout.width - guideWidth,
            layout.compactHeader ? 1 : 5, guideWidth, layout.compactHeader ? 13 : 16, guideLabel));
    }

    private void buildCommon() {
        int top = layout.rowY(0);
        toggle(300, top, "temperature_analysis", draft.analysisEnabled);
        GuiButton mode = button(301, layout.left, top + 30, layout.controlWidth,
            tr("mode") + ": " + I18n.format(draft.analysisDisplayMode.getLanguageKey()),
            "sdtemperaturehud.config.analysis_display_mode.tooltip");
        mode.enabled = draft.analysisEnabled;
        button(302, layout.left, top + 60, layout.controlWidth,
            I18n.format("sdtemperaturehud.map.title"), "sdtemperaturehud.map.title.tooltip");
    }

    private void buildAppearance() {
        subTabs(3, "appearance.");
        button(900, layout.previewLeft, layout.subTabsY, layout.previewWidth,
            I18n.format("sdtemperaturehud.preview.scene." + scene), LANG + "scene.tooltip");
        int top = layout.rowY(0);
        if (section == 0) {
            slider(400, top, draft.appearance().getCompactScale(), .5, 2, true, "compact_scale");
            slider(401, top + 30, draft.appearance().getAnalysisScale(), .5, 2, true, "analysis_scale");
            slider(402, top + 60, draft.appearance().getBackgroundAlpha(), 0, 255, false, "background_alpha");
            GuiButton editor = button(403, layout.left, top + 90, layout.controlWidth,
                tr("edit_position"), editorAvailable() ? "sdtemperaturehud.settings.edit_position.tooltip" :
                "sdtemperaturehud.config.editor.unavailable");
            editor.enabled = editorAvailable();
        } else if (section == 1) {
            AppearanceItem[] items = AppearanceItem.values();
            listPage = layout.clampPage(listPage, items.length);
            for (int index = listPage * layout.rows();
                index < Math.min(items.length, (listPage + 1) * layout.rows()); index++) {
                AppearanceItem item = items[index];
                button(500 + index, layout.left, layout.rowY(index % layout.rows()), layout.controlWidth,
                    I18n.format(item.getLanguageKey()) + ": " + onOff(draft.appearance().isVisible(item)),
                    item.getLanguageKey() + ".tooltip").toggle(draft.appearance().isVisible(item));
            }
            pagination(items.length);
        } else {
            button(600, layout.left, top, layout.controlWidth, presetText(),
                "sdtemperaturehud.config.theme_preset.tooltip");
            button(601, layout.left, top + 30, layout.controlWidth, tr("custom_colors"),
                "sdtemperaturehud.settings.custom_colors.tooltip");
        }
    }

    private void buildHints() {
        toggle(700, layout.rowY(0), "warning_flash", draft.warningFlashEnabled);
        toggle(701, layout.rowY(1), "warning_sound", draft.warningSoundEnabled);
        toggle(702, layout.rowY(2), "change_hints", draft.changeHintsEnabled);
        slider(703, layout.rowY(3), draft.changeHintThreshold, 1, 25, false, "change_hint_threshold");
        slider(704, layout.rowY(4), draft.changeHintDurationSeconds, 1, 10, false, "change_hint_duration");
        sliders.get(703).enabled = sliders.get(704).enabled = draft.changeHintsEnabled;
    }

    private void buildAdvanced() {
        subTabs(2, "advanced.");
        if (section == 0) {
            for (int index = 0; index < 4; index++) {
                GuiTextField field = textField(index, layout.rowY(index));
                field.setMaxStringLength(18);
                field.setText(positionText[index]);
                field.setFocused(index == invalidPosition);
                positionFields.put(index, field);
            }
            button(800, layout.left, layout.rowY(0) + 90, layout.controlWidth, tr("reset"),
                "sdtemperaturehud.settings.reset.tooltip");
        } else {
            ThemeColorField[] fields = ThemeColorField.values();
            listPage = layout.clampPage(listPage, fields.length);
            for (int index = listPage * layout.rows();
                index < Math.min(fields.length, (listPage + 1) * layout.rows()); index++) {
                ThemeColorField color = fields[index];
                GuiTextField field = textField(index, layout.rowY(index % layout.rows()));
                field.setMaxStringLength(7);
                field.setText(draft.appearance().theme().get(color));
                field.setFocused(color == invalidColor);
                colorFields.put(color, field);
            }
            pagination(fields.length);
        }
    }

    private GuiTextField textField(int index, int y) {
        GuiTextField field = new GuiTextField(index, fontRenderer, layout.left + layout.labelWidth,
            y + 1, layout.controlWidth - layout.labelWidth - 2, FIELD_HEIGHT);
        textFields.add(field);
        return field;
    }

    private void subTabs(int count, String prefix) {
        int size = (layout.controlWidth - (count - 1) * 2) / count;
        for (int index = 0; index < count; index++) {
            ConfigButton button = button(200 + index, layout.left + index * (size + 2), layout.subTabsY,
                size, tr(prefix + index), null).selected(section == index);
            button.enabled = section != index;
        }
    }

    private void pagination(int count) {
        if (layout.pageCount(count) <= 1) return;
        int size = Math.min(28, layout.controlWidth / 4);
        button(PREVIOUS_PAGE, layout.left, layout.pagerY, size, "<", null).enabled = listPage > 0;
        button(NEXT_PAGE, layout.left + layout.controlWidth - size, layout.pagerY, size, ">", null)
            .enabled = listPage + 1 < layout.pageCount(count);
    }

    private void toggle(int id, int y, String key, boolean value) {
        button(id, layout.left, y, layout.controlWidth,
            I18n.format("sdtemperaturehud.config." + key) + ": " + onOff(value),
            "sdtemperaturehud.config." + key + ".tooltip").toggle(value);
    }

    private void slider(int id, int y, double value, double min, double max,
        boolean decimal, String tooltip) {
        GuiSlider slider = new ConfigSlider(id, layout.left + layout.labelWidth, y,
            layout.controlWidth - layout.labelWidth, min, max, value, decimal);
        sliders.put(id, slider);
        buttonList.add(slider);
        tooltips.put(slider, "sdtemperaturehud.config." + tooltip + ".tooltip");
    }

    private ConfigButton button(int id, int x, int y, int size, String text, String tooltip) {
        ConfigButton button = new ConfigButton(id, x, y, size, 20, text);
        buttonList.add(button);
        if (tooltip != null) tooltips.put(button, tooltip);
        return button;
    }

    @Override protected void actionPerformed(GuiButton button) {
        int id = button.id;
        if (id == SCROLL_UP || id == SCROLL_DOWN) {
            moveContent(id == SCROLL_UP ? -1 : 1, false);
            return;
        }
        syncControls();
        int oldPage = page, oldSection = section, oldListPage = listPage;
        if (id == 3) { mc.displayGuiScreen(parent); return; }
        if (id == GUIDE) { openGuide(); return; }
        if (id == 1 || id == 2) { save(id == 2); return; }
        if (id >= 100 && id < 104) { page = id - 100; section = listPage = 0; }
        else if (id >= 200 && id < 203) { section = id - 200; listPage = 0; }
        else if (id == 300) draft.analysisEnabled = !draft.analysisEnabled;
        else if (id == 302) { mc.displayGuiScreen(new GuiMapIntegration(this, draft)); return; }
        else if (id == 301) {
            AnalysisDisplayMode[] modes = AnalysisDisplayMode.values();
            draft.analysisDisplayMode = modes[(draft.analysisDisplayMode.ordinal() + 1) % modes.length];
        } else if (id >= 500 && id < 509) {
            AppearanceItem item = AppearanceItem.values()[id - 500];
            draft.appearance().setVisible(item, !draft.appearance().isVisible(item));
        } else if (id == 600) { draft.appearance().theme().selectNextPreset(); invalidColor = null; error = null; }
        else if (id == 601) { page = 3; section = 1; listPage = 0; }
        else if (id == 700) draft.warningFlashEnabled = !draft.warningFlashEnabled;
        else if (id == 701) draft.warningSoundEnabled = !draft.warningSoundEnabled;
        else if (id == 702) draft.changeHintsEnabled = !draft.changeHintsEnabled;
        else if (id == 403) {
            if (editorAvailable() && save(false)) {
                HudEditorLauncher.request();
                mc.displayGuiScreen(null);
            }
            return;
        } else if (id == 800) { mc.displayGuiScreen(new GuiResetSettings(this)); return; }
        else if (id == 900) scene = (scene + 1) % 3;
        else if (id == PREVIOUS_PAGE) listPage--;
        else if (id == NEXT_PAGE) listPage++;
        else return;
        if (page != oldPage || section != oldSection || listPage != oldListPage) scroll = 0;
        rebuild();
    }

    private boolean save(boolean close) {
        if (!parsePositions()) {
            page = 3; section = 0; listPage = scroll = 0; rebuild(); return false;
        }
        if (dirty()) {
            ThemeApplyResult result = draft.apply();
            if (!result.isSuccess()) {
                invalidColor = result.getInvalidField();
                error = I18n.format("sdtemperaturehud.theme.invalid_color",
                    I18n.format(invalidColor.getLanguageKey()));
                page = 3; section = 1; listPage = invalidColor.ordinal() / layout.rows(); scroll = 0;
                rebuild();
                return false;
            }
            if(result.isChanged()) dev.rlcraftceaddons.ceqol.client.NavigationState.changed("TEMPERATURE_PAGE");
            ConfigChangeNotifier.finish(result.isChanged(), mc.world != null, false);
            Arrays.fill(positionEdited, false);
            refreshPositionText(-1);
            invalidColor = null;
            error = null;
            applied = true;
        }
        if (close) mc.displayGuiScreen(parent);
        else rebuild();
        return true;
    }

    void resetDraft(int scope) {
        HudLayoutDefaults defaults = preview.defaults(width, height);
        draft.resetAppearance(scope, defaults.compact(), defaults.analysis());
        refreshPositionText(scope);
        invalidPosition = -1;
        invalidColor = null;
        error = null;
        rebuild();
    }

    private boolean parsePositions() {
        double[] values = {draft.getX(true), draft.getY(true), draft.getX(false), draft.getY(false)};
        for (int index = 0; index < 4; index++) {
            if (!positionEdited[index]) continue;
            try {
                double value = Double.parseDouble(positionText[index]) / 100;
                if (!Double.isFinite(value) || value < -2 || value > 3) throw new NumberFormatException();
                values[index] = value;
            } catch (NumberFormatException failure) {
                invalidPosition = index; error = tr("invalid_position"); return false;
            }
        }
        draft.setPosition(true, values[0], values[1]);
        draft.setPosition(false, values[2], values[3]);
        invalidPosition = -1;
        return true;
    }

    private void refreshPositionText(int scope) {
        for (int index = 0; index < 4; index++) {
            if (scope == 0 && index >= 2 || scope == 1 && index < 2) continue;
            boolean compact = index < 2;
            positionText[index] = String.format(java.util.Locale.ROOT, "%.3f",
                (index % 2 == 0 ? draft.getX(compact) : draft.getY(compact)) * 100);
            positionEdited[index] = false;
        }
    }

    private void syncControls() {
        for (Map.Entry<ThemeColorField, GuiTextField> entry : colorFields.entrySet())
            draft.appearance().theme().set(entry.getKey(), entry.getValue().getText());
        for (Map.Entry<Integer, GuiTextField> entry : positionFields.entrySet())
            positionText[entry.getKey()] = entry.getValue().getText();
        for (Map.Entry<Integer, GuiSlider> entry : sliders.entrySet()) {
            double value = entry.getValue().getValue();
            switch (entry.getKey()) {
                case 400: draft.appearance().setCompactScale(value); break;
                case 401: draft.appearance().setAnalysisScale(value); break;
                case 402: draft.appearance().setBackgroundAlpha((int)Math.round(value)); break;
                case 703: draft.changeHintThreshold = (int)Math.round(value); break;
                case 704: draft.changeHintDurationSeconds = (int)Math.round(value); break;
                default: break;
            }
        }
    }

    private void clearBindings() {
        sliders.clear(); colorFields.clear(); positionFields.clear(); tooltips.clear(); buttonList.clear();
        contentButtons.clear();
        textFields.clear();
        scrollUp = scrollDown = null;
    }

    private void initContentScroll() {
        int bottom = layout.contentBottom;
        for (GuiButton button : buttonList) {
            if (button.y < layout.contentTop) continue;
            contentButtons.add(button);
            bottom = Math.max(bottom, button.y + button.height);
        }
        for (GuiTextField field : textFields) bottom = Math.max(bottom, field.y + FIELD_HEIGHT);
        maxScroll = layout.maxScroll(bottom);
        int arrowHeight = Math.min(16, (layout.contentBottom - layout.contentTop) / 2);
        if (maxScroll > 0 && arrowHeight >= 12) {
            int x = layout.left + layout.controlWidth + 1;
            scrollUp = new ConfigButton(SCROLL_UP, x, layout.contentTop, 14, arrowHeight, "^");
            scrollDown = new ConfigButton(SCROLL_DOWN, x, layout.contentBottom - arrowHeight, 14, arrowHeight, "v");
            buttonList.add(scrollUp);
            buttonList.add(scrollDown);
        }
        int oldScroll = scroll;
        scroll = 0;
        setContentScroll(oldScroll);
        for (GuiTextField field : textFields) if (field.isFocused()) reveal(field);
    }

    private void setContentScroll(int requested) {
        int offset = Math.max(0, Math.min(maxScroll, requested));
        int moveY = scroll - offset;
        scroll = offset;
        // Only complete rows are interactive, so no control can receive input over the tabs or footer.
        for (GuiButton button : contentButtons) {
            button.y += moveY;
            button.visible = layout.showsControl(button.y, button.height);
        }
        for (GuiTextField field : textFields) {
            field.y += moveY;
            field.setVisible(layout.showsControl(field.y, FIELD_HEIGHT));
        }
        if (scrollUp != null) scrollUp.enabled = scroll > 0;
        if (scrollDown != null) scrollDown.enabled = scroll < maxScroll;
    }

    private int scrollPageSize() {
        // Keep a row shared between successive views, even when the window is very short.
        return Math.max(1, layout.contentBottom - layout.contentTop - 20);
    }

    private void moveContent(int direction, boolean wholePage) {
        int distance = scrollPageSize();
        if (distance >= 30) {
            setContentScroll(scroll + direction * (wholePage ? distance : 30));
            return;
        }
        // In a one-row viewport, advance directly to the next complete control.
        int next = direction < 0 ? 0 : maxScroll;
        for (GuiButton button : contentButtons) next = nearestRow(next, direction, button.y, button.height);
        for (GuiTextField field : textFields) next = nearestRow(next, direction, field.y, FIELD_HEIGHT);
        setContentScroll(next);
    }

    private int nearestRow(int next, int direction, int y, int rowHeight) {
        if (direction < 0 && y < layout.contentTop)
            return Math.max(next, scroll + y - layout.contentTop);
        if (direction > 0 && y + rowHeight > layout.contentBottom)
            return Math.min(next, scroll + y + rowHeight - layout.contentBottom);
        return next;
    }

    private void reveal(GuiTextField field) {
        if (field.y < layout.contentTop) setContentScroll(scroll + field.y - layout.contentTop);
        else if (field.y + FIELD_HEIGHT > layout.contentBottom)
            setContentScroll(scroll + field.y + FIELD_HEIGHT - layout.contentBottom);
    }

    private void rebuild() { clearBindings(); initGui(); }
    private boolean dirty() {
        for (boolean value : positionEdited) if (value) return true;
        return draft.hasChanges();
    }
    private boolean editorAvailable() {
        return mc != null && EditorAvailabilityPolicy.isAvailable(mc.world != null, mc.player != null);
    }
    private String presetText() {
        return tr("preset") + ": " + I18n.format(draft.appearance().theme().isCustom()
            ? "sdtemperaturehud.theme.custom" : draft.appearance().theme().getSelectedPreset().getLanguageKey());
    }

    private String analysisAction() {
        if (!draft.analysisEnabled) return tr("guide.analysis.off");
        if (draft.analysisDisplayMode == AnalysisDisplayMode.ALWAYS) return tr("guide.analysis.always");
        for (KeyBinding binding : mc.gameSettings.keyBindings) {
            if (TemperatureAnalysisKey.DESCRIPTION_KEY.equals(binding.getKeyDescription()) && binding.getKeyCode() != 0) {
                return tr(draft.analysisDisplayMode == AnalysisDisplayMode.TOGGLE ? "guide.analysis.toggle"
                    : "guide.analysis.hold", binding.getDisplayName());
            }
        }
        return tr("guide.analysis.unbound");
    }

    private void openGuide() {
        List<SettingsChangesScreen.Line> lines = new ArrayList<>();
        if (page == 0) {
            lines.add(new SettingsChangesScreen.Line(currentAnalysisAction, 0xFFFFFF));
            lines.add(new SettingsChangesScreen.Line(tr("help.0"), 0xDDDDDD));
        } else if (page == 1) {
            lines.add(new SettingsChangesScreen.Line(tr("guide.appearance"), 0xDDDDDD));
        } else {
            lines.add(new SettingsChangesScreen.Line(tabHelp(), 0xDDDDDD));
        }
        lines.add(new SettingsChangesScreen.Line(tr("guide.save"), 0xF0D193));
        mc.displayGuiScreen(SettingsChangesScreen.guide(this, lines, tr("guide.title", tr("page." + page))));
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        syncControls();
        drawDefaultBackground();
        drawString(fontRenderer, fontRenderer.trimStringToWidth(tr("title"), Math.max(0, layout.width - guideWidth - 6)),
            layout.left, layout.compactHeader ? 3 : 9, 0xFFFFFF);
        if (!layout.compactHeader) {
            String status = tr(dirty() ? "unsaved" : applied ? "saved" : "unchanged");
            int statusWidth = fontRenderer.getStringWidth(status);
            int introWidth = Math.max(0, layout.width - Math.max(65, statusWidth + 8));
            fontRenderer.drawString(fontRenderer.trimStringToWidth(tr("intro." + page), introWidth),
                layout.left, 26, 0xBBBBBB);
            fontRenderer.drawString(status, layout.left + layout.width - statusWidth,
                26, dirty() ? 0xFFD064 : 0x8FF0AD);
        }
        if (page == 1) preview.drawPreview(layout, width, height, draft, scene);
        boolean helpClipped = page != 1 && drawHelp();
        if (page == 1 && section == 0) {
            sliderLabel(400, "size.compact");
            sliderLabel(401, "size.analysis");
            sliderLabel(402, "size.alpha");
        } else if (page == 2) {
            sliderLabel(703, "hint.threshold");
            sliderLabel(704, "hint.duration");
        }
        for (GuiButton button : buttonList) if (button.id == 1) button.enabled = dirty();
        super.drawScreen(mouseX, mouseY, partialTicks);
        for (Map.Entry<ThemeColorField, GuiTextField> entry : colorFields.entrySet()) {
            GuiTextField field = entry.getValue();
            drawField(field, I18n.format(entry.getKey().getLanguageKey()), entry.getKey() == invalidColor);
        }
        for (Map.Entry<Integer, GuiTextField> entry : positionFields.entrySet()) {
            GuiTextField field = entry.getValue();
            drawField(field, tr("position." + entry.getKey()), entry.getKey() == invalidPosition);
        }
        int count = pageItemCount();
        int pagerY = layout.pagerY - scroll;
        if (layout.pageCount(count) > 1 && layout.showsControl(pagerY, 20))
            drawCenteredString(fontRenderer, (listPage + 1) + "/" + layout.pageCount(count),
                layout.left + layout.controlWidth / 2, pagerY + 6, 0xCCCCCC);
        for (Map.Entry<GuiButton, String> entry : tooltips.entrySet()) {
            GuiButton button = entry.getKey();
            if (button.visible && mouseX >= button.x && mouseX < button.x + button.width
                && mouseY >= button.y && mouseY < button.y + button.height)
                drawTooltip(I18n.format(entry.getValue()), mouseX, mouseY);
        }
        if (helpClipped && mouseX >= layout.previewLeft && mouseX < layout.previewLeft + layout.previewWidth
            && mouseY >= layout.subTabsY && mouseY < layout.asideBottom) drawTooltip(helpText(), mouseX, mouseY);
    }

    private int pageItemCount() {
        if (section != 1) return 0;
        if (page == 1) return AppearanceItem.values().length;
        return page == 3 ? ThemeColorField.values().length : 0;
    }

    private String helpText() {
        if (error != null) return error;
        if (page == 0) return currentAnalysisAction + "\n\n" + tr("help.0");
        return tabHelp();
    }

    private String tabHelp() { return tr(page == 3 && section == 1 ? "help.colors" : "help." + page); }

    private boolean drawHelp() {
        int left = layout.previewLeft, size = layout.previewWidth;
        if (layout.asideBottom <= layout.subTabsY || size <= 0) return false;
        drawRect(left, layout.subTabsY, left + size, layout.asideBottom, 0x55101418);
        int margin = layout.compactHeader ? 4 : 8;
        if (size < margin * 2 + 12) return true;
        int y = layout.subTabsY + margin + 2;
        for (String line : fontRenderer.listFormattedStringToWidth(helpText(), size - margin * 2)) {
            if (y + fontRenderer.FONT_HEIGHT > layout.asideBottom) return true;
            fontRenderer.drawString(line, left + margin, y, error == null ? 0xC3C7CC : 0xFF7777);
            y += fontRenderer.FONT_HEIGHT;
        }
        return false;
    }

    private void drawTooltip(String text, int mouseX, int mouseY) {
        drawHoveringText(fontRenderer.listFormattedStringToWidth(text, Math.max(12, Math.min(240, width - 24))),
            mouseX, mouseY);
    }

    private void drawField(GuiTextField field, String label, boolean invalid) {
        if (!field.getVisible()) return;
        drawControlLabel(label, field.y + 5, invalid ? 0xFF6666 : 0xDDDDDD);
        field.drawTextBox();
    }

    private void sliderLabel(int id, String key) {
        GuiSlider slider = sliders.get(id);
        if (slider.visible) drawControlLabel(tr(key), slider.y + 6, slider.enabled ? 0xDDDDDD : 0x777777);
    }

    private void drawControlLabel(String label, int y, int color) {
        fontRenderer.drawString(fontRenderer.trimStringToWidth(label, Math.max(0, layout.labelWidth - 4)),
            layout.left, y, color);
    }
    private static String tr(String key, Object... args) {
        return I18n.format(LANG + key, args).replace("\\n", "\n");
    }
    private static String onOff(boolean on) { return I18n.format(on ? "options.on" : "options.off"); }

    @Override protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(parent); return; }
        if (keyCode == Keyboard.KEY_PRIOR || keyCode == Keyboard.KEY_NEXT) {
            int direction = keyCode == Keyboard.KEY_PRIOR ? -1 : 1;
            if (maxScroll > 0) moveContent(direction, true);
            else if (layout.clampPage(listPage + direction, pageItemCount()) != listPage) {
                for (GuiButton button : contentButtons) {
                    if (button.id == (direction < 0 ? PREVIOUS_PAGE : NEXT_PAGE)) {
                        actionPerformed(button);
                        break;
                    }
                }
            }
            return;
        }
        if (keyCode == Keyboard.KEY_TAB) {
            if (!textFields.isEmpty()) {
                int next = 0;
                for (int index = 0; index < textFields.size(); index++)
                    if (textFields.get(index).isFocused()) next = (index + 1) % textFields.size();
                for (int index = 0; index < textFields.size(); index++) textFields.get(index).setFocused(index == next);
                reveal(textFields.get(next));
            }
            return;
        }
        for (Map.Entry<ThemeColorField, GuiTextField> entry : colorFields.entrySet())
            if (entry.getValue().textboxKeyTyped(typedChar, keyCode)) {
                reveal(entry.getValue());
                invalidColor = null; error = null; return;
            }
        for (Map.Entry<Integer, GuiTextField> entry : positionFields.entrySet()) {
            String before = entry.getValue().getText();
            if (entry.getValue().textboxKeyTyped(typedChar, keyCode)) {
                reveal(entry.getValue());
                if (!before.equals(entry.getValue().getText())) positionEdited[entry.getKey()] = true;
                invalidPosition = -1; error = null; return;
            }
        }
        super.keyTyped(typedChar, keyCode);
    }
    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0 || maxScroll == 0 || mc.currentScreen != this) return;
        int x = Mouse.getEventX() * width / mc.displayWidth;
        int y = height - 1 - Mouse.getEventY() * height / mc.displayHeight;
        if (x >= layout.left && x < layout.left + layout.width
            && y >= layout.contentTop && y < layout.contentBottom) moveContent(wheel > 0 ? -1 : 1, false);
    }
    @Override protected void mouseClicked(int x, int y, int button) throws IOException {
        for (GuiTextField field : textFields) {
            if (field.getVisible()) field.mouseClicked(x, y, button);
            else field.setFocused(false);
        }
        super.mouseClicked(x, y, button);
    }
    @Override public void updateScreen() {
        for (GuiTextField field : textFields) field.updateCursorCounter();
    }
    @Override public void onGuiClosed() { Keyboard.enableRepeatEvents(false); }
}
