package dev.rlcraftceaddons.ceqol.client;

import com.google.gson.JsonObject;
import dev.rlcraftceaddons.ceqol.CEQoL;
import dev.rlcraftceaddons.ceqol.presets.PresetSchema;
import dev.rlcraftceaddons.ceqol.presets.PresetService;
import dev.rlcraftceaddons.ceqol.presets.PresetService.Library;
import dev.rlcraftceaddons.ceqol.presets.PresetService.LibraryEntry;
import dev.rlcraftceaddons.ceqol.presets.PresetService.Overwrite;
import dev.rlcraftceaddons.ceqol.presets.PresetService.StaleFileException;
import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** The library reads files on entry or refresh, and changes them only on explicit actions. */
public final class PresetConfigScreen extends GuiScreen {
    private static final int DONE = 0, PREVIOUS = 1, NEXT = 2, SCOPE = 3, SAVE = 4, APPLY = 5, EXPORT = 6,
            IMPORTS = 7, DEFAULTS = 8, UNDO = 9, FOLDER = 10, PRESETS = 11, ARCHIVED = 12, REFRESH = 13,
            RENAME = 15, ARCHIVE = 16, RESTORE = 17, HISTORY = 18, GUIDE = 19, FIRST_ROW = 100;
    private static final int INTRO_Y = 23;
    private final GuiScreen parent;
    private final PresetService service;
    private final List<EntryButton> rows = new ArrayList<>();
    private final List<GuiButton> fileActions = new ArrayList<>();
    private GuiTextField search, name;
    private GuiButton previous, next;
    private Library library = Library.PRESETS;
    private List<LibraryEntry> entries = Collections.emptyList();
    private List<LibraryEntry> matches = Collections.emptyList();
    private List<String> introLines = Collections.emptyList(), hintLines = Collections.emptyList();
    private String searchText = "", nameText = "", message = "";
    private String selectedId, preferredSelection;
    private LibraryEntry applySource;
    private Action pending;
    private int left, panelWidth, listTop, pagerY, rowHeight, page, scope, guideWidth;
    private boolean compact, repeatCaptured, previousRepeat;

    private interface Action { void run() throws IOException; }
    private interface Replacement { void run(Overwrite target) throws IOException; }

    public PresetConfigScreen(GuiScreen parent) {
        this.parent = parent;
        service = CEQoL.presets();
    }

    static String tr(String key, Object... args) {
        return I18n.format("ceqol.presets." + key, args);
    }

    private String scopeKey() {
        return scope == 0 ? "all" : PresetSchema.GROUPS.get(scope - 1);
    }

    @Override public void initGui() {
        rememberInput();
        if (!repeatCaptured) {
            previousRepeat = Keyboard.areRepeatEventsEnabled();
            repeatCaptured = true;
        }
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        rows.clear();
        fileActions.clear();
        search = name = null;
        panelWidth = Math.max(1, Math.min(390, width - 24));
        left = (width - panelWidth) / 2;
        boolean active = library == Library.PRESETS;
        String section = active ? "presets" : library == Library.IMPORTS ? "imports" : "archive";
        introLines = fontRenderer.listFormattedStringToWidth(tr("intro." + section), panelWidth);
        hintLines = fontRenderer.listFormattedStringToWidth(tr("hint." + section), panelWidth);
        rowHeight = fontRenderer.FONT_HEIGHT * 2 + 6;
        int actionsY = height - (active ? 108 : 88);
        pagerY = actionsY - 20;
        int tabsY = Math.min(INTRO_Y + introLines.size() * (fontRenderer.FONT_HEIGHT + 1) + 3,
                pagerY - rowHeight - 42);
        int searchY = tabsY + 21;
        listTop = searchY + 21;
        compact = width < 250 || height < 228 || tabsY < INTRO_Y;
        int half = (panelWidth - 6) / 2;
        if (compact) {
            int footer = Math.max(0, height - 24);
            boolean helpFits = width >= 148 && height >= 90;
            if (helpFits) addButton(new ConfigButton(GUIDE, left, footer, half, 20, tr("guide.button")));
            addButton(new ConfigButton(DONE, helpFits ? left + panelWidth - half : left, footer,
                    helpFits ? half : panelWidth, 20, I18n.format("gui.done")));
            return;
        }

        guideWidth = Math.min(half, Math.max(54, fontRenderer.getStringWidth(tr("guide.button")) + 12));
        addButton(new ConfigButton(GUIDE, left + panelWidth - guideWidth, 4, guideWidth, 16, tr("guide.button")));
        int tabWidth = (panelWidth - 12) / 3;
        addButton(new ConfigButton(PRESETS, left, tabsY, tabWidth, 18, tr("library_presets")).selected(active));
        addButton(new ConfigButton(IMPORTS, left + tabWidth + 6, tabsY, tabWidth, 18, tr("library_imports"))
                .selected(library == Library.IMPORTS));
        addButton(new ConfigButton(ARCHIVED, left + 2 * (tabWidth + 6), tabsY, panelWidth - 2 * (tabWidth + 6),
                18, tr("library_archive")).selected(library == Library.ARCHIVE));
        int refreshWidth = Math.max(48, fontRenderer.getStringWidth(tr("refresh")) + 12);
        search = new GuiTextField(0, fontRenderer, left, searchY, panelWidth - refreshWidth - 6, 18);
        search.setMaxStringLength(80);
        search.setText(searchText);
        addButton(new ConfigButton(REFRESH, left + panelWidth - refreshWidth, searchY, refreshWidth, 18, tr("refresh")));

        for (int i = 0; i < (pagerY - listTop) / rowHeight; i++) {
            rows.add(addButton(new EntryButton(FIRST_ROW + i, listTop + i * rowHeight)));
        }
        previous = addButton(new ConfigButton(PREVIOUS, left, pagerY, 26, 18, "<"));
        next = addButton(new ConfigButton(NEXT, left + panelWidth - 26, pagerY, 26, 18, ">"));

        if (active) {
            int quarter = (panelWidth - 12) / 4;
            addFileAction(new ConfigButton(APPLY, left, actionsY, quarter, 20, tr("apply")).primary());
            addFileAction(new ConfigButton(EXPORT, left + quarter + 4, actionsY, quarter, 20, tr("export")));
            addFileAction(new ConfigButton(RENAME, left + 2 * (quarter + 4), actionsY, quarter, 20, tr("rename")));
            addFileAction(new ConfigButton(ARCHIVE, left + 3 * (quarter + 4), actionsY,
                    panelWidth - 3 * (quarter + 4), 20, tr("archive")));
            int nameY = actionsY + 22;
            addButton(new ConfigButton(SCOPE, left, nameY, half, 20, tr("scope", tr("scope." + scopeKey()))));
            name = new GuiTextField(1, fontRenderer, left + panelWidth - half, nameY + 1, half, 18);
            name.setMaxStringLength(32);
            name.setText(nameText);
            addButton(new ConfigButton(SAVE, left, actionsY + 44, half, 20, tr("save_current")).primary());
            addButton(new ConfigButton(DEFAULTS, left + panelWidth - half, actionsY + 44, half, 20, tr("defaults")));
        } else {
            String action = library == Library.IMPORTS ? "import_selected" : "restore";
            addFileAction(new ConfigButton(library == Library.IMPORTS ? APPLY : RESTORE,
                    left, actionsY, panelWidth, 20, tr(action)).primary());
        }
        int footerY = height - 42;
        if (active) {
            int quarter = (panelWidth - 12) / 4;
            GuiButton undo = addButton(new ConfigButton(UNDO, left, footerY, quarter, 20, tr("undo")));
            try {
                undo.enabled = service.hasUndo();
            } catch (IOException e) {
                undo.enabled = false;
            }
            addButton(new ConfigButton(HISTORY, left + quarter + 4, footerY, quarter, 20, tr("history")));
            addButton(new ConfigButton(FOLDER, left + 2 * (quarter + 4), footerY, quarter, 20, tr("folder")));
            addButton(new ConfigButton(DONE, left + 3 * (quarter + 4), footerY, panelWidth - 3 * (quarter + 4),
                    20, I18n.format("gui.done")));
        } else {
            addButton(new ConfigButton(FOLDER, left, footerY, half, 20, tr("folder")));
            addButton(new ConfigButton(DONE, left + panelWidth - half, footerY, half, 20, I18n.format("gui.done")));
        }
        reloadEntries();
    }

    private void addFileAction(GuiButton button) {
        fileActions.add(addButton(button));
    }

    private void openGuide() {
        List<SettingsChangesScreen.Line> lines = new ArrayList<>();
        for (String topic : new String[] {"scope", "save", "apply", "export", "import", "migrate"}) {
            lines.add(new SettingsChangesScreen.Line(tr("guide." + topic), 0xE0E0E0));
        }
        mc.displayGuiScreen(SettingsChangesScreen.guide(this, lines, tr("guide.title")));
    }

    private void rememberInput() {
        if (name != null) nameText = name.getText();
        if (search != null) searchText = search.getText();
    }

    private void reloadEntries() {
        try {
            entries = service.entries(library);
        } catch (IOException e) {
            entries = Collections.emptyList();
            message = tr("failed");
        }
        if (preferredSelection != null) {
            selectedId = preferredSelection;
            preferredSelection = null;
            for (LibraryEntry entry : entries) {
                if (entry.fileId().equals(selectedId) && !matchesSearch(entry, normalized(searchText))) {
                    search.setText("");
                    searchText = "";
                    break;
                }
            }
        }
        refilter();
    }

    private void refilter() {
        String query = normalized(searchText);
        matches = new ArrayList<>();
        int selectedIndex = -1;
        for (LibraryEntry entry : entries) {
            if (!matchesSearch(entry, query)) continue;
            if (entry.valid() && entry.fileId().equals(selectedId)) selectedIndex = matches.size();
            matches.add(entry);
        }
        if (selectedIndex < 0) selectedId = null;
        setPage(selectedIndex >= 0 ? selectedIndex / rows.size() : page);
    }

    private static boolean matchesSearch(LibraryEntry entry, String query) {
        return query.isEmpty() || normalized(entry.fileName()).contains(query)
                || normalized(entry.documentName()).contains(query) || normalized(groupLabel(entry)).contains(query);
    }

    private static String normalized(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static String groupLabel(LibraryEntry entry) {
        if (!entry.valid()) return tr("invalid_group");
        List<String> labels = new ArrayList<>();
        for (String group : entry.groups()) labels.add(tr("scope." + group));
        return String.join(" · ", labels);
    }

    private int pageCount() {
        return Math.max(1, (matches.size() + rows.size() - 1) / rows.size());
    }

    private void setPage(int number) {
        page = Math.max(0, Math.min(number, pageCount() - 1));
        int start = page * rows.size();
        boolean selectionVisible = false;
        for (int i = 0; i < rows.size(); i++) {
            LibraryEntry entry = start + i < matches.size() ? matches.get(start + i) : null;
            boolean selected = entry != null && entry.valid() && entry.fileId().equals(selectedId);
            rows.get(i).setEntry(entry, selected);
            selectionVisible |= selected;
        }
        if (!selectionVisible) selectedId = null;
        for (GuiButton action : fileActions) action.enabled = selectionVisible;
        previous.visible = next.visible = pageCount() > 1;
        previous.enabled = page > 0;
        next.enabled = page + 1 < pageCount();
    }

    private LibraryEntry selectedEntry() {
        if (selectedId == null) return null;
        for (EntryButton row : rows) {
            if (row.entry != null && row.entry.fileId().equals(selectedId)) return row.entry;
        }
        return null;
    }

    private void switchLibrary(Library target) {
        if (library == target) return;
        library = target;
        page = 0;
        selectedId = null;
        message = "";
        search.setText("");
        initGui();
    }

    private void selectSaved(String fileId) {
        library = Library.PRESETS;
        preferredSelection = fileId;
    }

    private void confirm(String title, String detail, Action action) {
        pending = action;
        mc.displayGuiScreen(new ConfigConfirmScreen(this, title, detail, 1));
    }

    private void confirmApply(JsonObject document, LibraryEntry source) throws IOException {
        PresetService.ApplyPreview preview = service.previewApply(document);
        applySource = source;
        mc.displayGuiScreen(new PresetChangesScreen(this, preview, source == null));
    }

    void applyConfirmed(PresetService.ApplyPreview preview) {
        try {
            if (applySource != null) service.read(applySource);
            message = tr(service.applyConfirmed(preview) ? "success" : "preview.stale");
        } catch (IOException | RuntimeException failure) {
            reportFailure(failure);
        } finally {
            applySource = null;
        }
        mc.displayGuiScreen(this);
    }

    @Override public void confirmClicked(boolean yes, int id) {
        Action action = pending;
        pending = null;
        if (yes && action != null) {
            try {
                action.run();
            } catch (IOException | RuntimeException failure) {
                reportFailure(failure);
            }
        }
        mc.displayGuiScreen(this);
    }

    private void reportFailure(Exception failure) {
        if (failure instanceof StaleFileException) {
            selectedId = null;
            message = tr("stale_file");
        } else {
            message = tr(failure instanceof FileAlreadyExistsException ? "name_conflict" : "failed");
        }
    }

    private void writeOrConfirm(String folder, String name, Action first, Replacement replacement) throws IOException {
        try {
            first.run();
        } catch (FileAlreadyExistsException exists) {
            Overwrite overwrite = service.previewOverwrite(folder, name);
            confirm(tr("overwrite"), tr("overwrite_detail", overwrite.fileName()), () -> replacement.run(overwrite));
        }
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (!button.enabled) return;
        if (button instanceof EntryButton) {
            selectedId = ((EntryButton) button).entry.fileId();
            message = "";
            setPage(page);
            return;
        }
        LibraryEntry chosen = selectedEntry();
        try {
            switch (button.id) {
                case DONE: mc.displayGuiScreen(parent); return;
                case GUIDE: openGuide(); return;
                case PREVIOUS: setPage(page - 1); return;
                case NEXT: setPage(page + 1); return;
                case SCOPE:
                    scope = (scope + 1) % (1 + PresetSchema.GROUPS.size());
                    button.displayString = tr("scope", tr("scope." + scopeKey()));
                    return;
                case SAVE:
                    saveCurrent();
                    break;
                case APPLY:
                    if (chosen == null) return;
                    if (library == Library.IMPORTS) {
                        JsonObject doc = service.read(chosen);
                        writeOrConfirm("presets", doc.get("name").getAsString(), () -> save(doc, null, true),
                                overwrite -> save(service.read(chosen), overwrite, true));
                        break;
                    }
                    confirmApply(service.read(chosen), chosen);
                    return;
                case EXPORT:
                    if (chosen == null) return;
                    writeOrConfirm("exports", chosen.fileName(), () -> export(chosen, null),
                            overwrite -> export(chosen, overwrite));
                    return;
                case IMPORTS: switchLibrary(Library.IMPORTS); return;
                case PRESETS: switchLibrary(Library.PRESETS); return;
                case ARCHIVED: switchLibrary(Library.ARCHIVE); return;
                case REFRESH: message = ""; reloadEntries(); return;
                case DEFAULTS: confirmApply(service.defaults(scopeKey()), null); return;
                case UNDO: confirmUndo(); return;
                case HISTORY: mc.displayGuiScreen(new PresetHistoryScreen(this, service)); return;
                case FOLDER:
                    Desktop.getDesktop().open((library == Library.PRESETS
                            ? service.directory(library).getParent() : service.directory(library)).toFile());
                    return;
                case RENAME:
                    if (chosen != null) mc.displayGuiScreen(new PresetRenameScreen(this, chosen));
                    return;
                case ARCHIVE:
                    if (chosen != null) {
                        confirm(tr("archive_confirm"), tr("archive_detail", chosen.fileName()), () -> {
                            service.archive(chosen);
                            selectedId = null;
                            message = tr("archived");
                        });
                    }
                    return;
                case RESTORE:
                    if (chosen == null) return;
                    service.restore(chosen);
                    selectSaved(chosen.fileId());
                    message = tr("restored");
                    break;
                default: return;
            }
            if (mc.currentScreen == this) initGui();
        } catch (IOException | RuntimeException failure) {
            reportFailure(failure);
            if (failure instanceof StaleFileException) reloadEntries();
        }
    }

    private void saveCurrent() throws IOException {
        JsonObject document = service.capture(name.getText(), scopeKey());
        writeOrConfirm("presets", document.get("name").getAsString(), () -> save(document, null, false),
                overwrite -> save(document, overwrite, false));
    }

    private void save(JsonObject document, Overwrite overwrite, boolean imported) throws IOException {
        if (overwrite == null) service.save(document, false);
        else service.save(document, overwrite);
        selectSaved(overwrite == null ? document.get("name").getAsString() + ".json" : overwrite.fileId());
        message = tr(imported ? "imported" : "saved");
    }

    private void export(LibraryEntry entry, Overwrite overwrite) throws IOException {
        if (overwrite == null) service.export(entry, false);
        else service.export(entry, overwrite);
        message = tr("exported");
    }

    String rename(LibraryEntry entry, String replacement) {
        try {
            service.rename(entry, replacement);
            selectSaved(replacement.equals(entry.fileName()) && replacement.equals(entry.documentName())
                    ? entry.fileId() : replacement + ".json");
            message = tr("renamed");
        } catch (StaleFileException stale) {
            reportFailure(stale);
        } catch (IOException | RuntimeException failure) {
            return tr(failure instanceof FileAlreadyExistsException ? "name_conflict" : "failed");
        }
        mc.displayGuiScreen(this);
        return "";
    }

    private void confirmUndo() throws IOException {
        PresetService.UndoPreview undo = service.previewUndo();
        if (undo == null) {
            message = tr("failed");
            return;
        }
        confirm(tr(undo.isHudLayout() ? "undo_layout" : "undo"),
                undo.isHudLayout() ? layoutUndoDetail(undo) : tr("undo_detail", undo.fieldCount()), () -> {
                    service.undo(undo);
                    message = tr("success");
                });
    }

    private String layoutUndoDetail(PresetService.UndoPreview undo) {
        List<String> panels = new ArrayList<>();
        addLayoutPanel(panels, undo, "compact", "temperature", "layout.compactX", "layout.compactY", "layout.compactScale");
        addLayoutPanel(panels, undo, "analysis", "temperature", "layout.analysisX", "layout.analysisY", "layout.analysisScale");
        addLayoutPanel(panels, undo, "fishing", "fishing", "hudX", "hudBottom", "hudScale");
        if (undo.affects("temperature", "layout.version")) panels.add(tr("undo_layout_legacy"));
        return tr("undo_layout_detail", joinLayoutLabels(panels));
    }

    private void addLayoutPanel(List<String> panels, PresetService.UndoPreview undo, String panel, String group,
            String x, String y, String scale) {
        List<String> fields = new ArrayList<>();
        if (undo.affects(group, x)) fields.add(tr("undo_layout_x"));
        if (undo.affects(group, y)) fields.add(tr("undo_layout_y"));
        if (undo.affects(group, scale)) fields.add(tr("undo_layout_scale"));
        if (!fields.isEmpty()) panels.add(tr("undo_layout_" + panel, joinLayoutLabels(fields)));
    }

    private String joinLayoutLabels(List<String> labels) {
        return labels.stream().reduce((left, right) -> tr("undo_layout_join", left, right)).orElse("");
    }

    @Override public void updateScreen() {
        if (search != null) search.updateCursorCounter();
        if (name != null) name.updateCursorCounter();
    }

    @Override protected void mouseClicked(int x, int y, int button) throws IOException {
        if (search != null) search.mouseClicked(x, y, button);
        if (name != null) name.mouseClicked(x, y, button);
        super.mouseClicked(x, y, button);
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        if (compact || mc.currentScreen != this) return;
        int wheel = Mouse.getEventDWheel();
        int x = Mouse.getEventX() * width / mc.displayWidth;
        int y = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        if (wheel != 0 && x >= left && x < left + panelWidth && y >= listTop && y < pagerY) {
            setPage(page + (wheel < 0 ? 1 : -1));
        }
    }

    @Override protected void keyTyped(char character, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parent);
            return;
        }
        if (!compact && (key == Keyboard.KEY_PRIOR || key == Keyboard.KEY_NEXT)) {
            setPage(page + (key == Keyboard.KEY_NEXT ? 1 : -1));
            return;
        }
        if (!compact && key == Keyboard.KEY_TAB) {
            boolean focusName = name != null && search.isFocused();
            search.setFocused(!focusName);
            if (name != null) name.setFocused(focusName);
            return;
        }
        if (search != null && search.textboxKeyTyped(character, key)) {
            if (!searchText.equals(search.getText())) {
                searchText = search.getText();
                page = 0;
                message = "";
                refilter();
            }
        } else if (name == null || !name.textboxKeyTyped(character, key)) {
            super.keyTyped(character, key);
        }
    }

    @Override public void onGuiClosed() {
        rememberInput();
        if (repeatCaptured) Keyboard.enableRepeatEvents(previousRepeat);
        repeatCaptured = false;
    }

    @Override public void drawScreen(int x, int y, float ticks) {
        drawDefaultBackground();
        String title = tr(library == Library.IMPORTS ? "import_title" : library == Library.ARCHIVE ? "archive_title" : "title");
        if (compact) {
            if (width >= 80 && height >= 30) center(title, 8, 0xFFFFFF);
            drawGuideLines(introLines, INTRO_Y, height - 56);
            if (height >= 70) center(I18n.format("ceqol.config.window_small"), height - 43, 0xCCCCCC);
        } else {
            drawString(fontRenderer, ConfigButton.fit(fontRenderer, title, panelWidth - guideWidth - 8), left, 8, 0xFFFFFF);
            int introBottom = listTop - 45;
            if (INTRO_Y + introLines.size() * (fontRenderer.FONT_HEIGHT + 1) <= introBottom) {
                drawGuideLines(introLines, INTRO_Y, introBottom);
            }
            drawField(search, tr(library == Library.PRESETS ? "search" : "search_files"));
            if (name != null) drawField(name, tr("name"));
            drawRect(left, listTop, left + panelWidth, pagerY, 0xB0101010);
            if (matches.isEmpty()) center(tr(searchText.trim().isEmpty() ? "empty" : "no_matches"), listTop + 6, 0xCCCCCC);
            if (pageCount() > 1) center(tr("preview.page", page + 1, pageCount()), pagerY + 5, 0xCCCCCC);
            if (message.isEmpty()) drawGuideLines(hintLines, height - 19, height);
            else center(message, height - 16, 0xDDDD99);
        }
        super.drawScreen(x, y, ticks);
        if (!compact) drawTooltip(x, y);
    }

    private void drawGuideLines(List<String> lines, int y, int bottom) {
        for (String line : lines) {
            if (y + fontRenderer.FONT_HEIGHT > bottom) break;
            center(line, y, 0xCCCCCC);
            y += fontRenderer.FONT_HEIGHT + 1;
        }
    }

    private void center(String text, int y, int color) {
        drawCenteredString(fontRenderer, ConfigButton.fit(fontRenderer, text, panelWidth), width / 2, y, color);
    }

    private void drawField(GuiTextField field, String placeholder) {
        field.drawTextBox();
        if (field.getText().isEmpty() && !field.isFocused()) {
            drawString(fontRenderer, ConfigButton.fit(fontRenderer, placeholder, field.width - 8),
                    field.x + 4, field.y + 5, 0xA0A0A0);
        }
    }

    private void drawTooltip(int x, int y) {
        for (GuiButton button : buttonList) {
            if (!button.visible || x < button.x || x >= button.x + button.width
                    || y < button.y || y >= button.y + button.height) continue;
            if (button instanceof EntryButton) {
                EntryButton row = (EntryButton) button;
                if (row.entry != null) drawHoveringText(row.details(), x, y);
            } else if (fontRenderer.getStringWidth(button.displayString) > button.width - 8) {
                drawHoveringText(Collections.singletonList(button.displayString), x, y);
            }
            return;
        }
    }

    private final class EntryButton extends ConfigButton {
        private LibraryEntry entry;
        private String groups;

        EntryButton(int id, int y) {
            super(id, left, y, panelWidth, rowHeight, "");
        }

        void setEntry(LibraryEntry row, boolean selected) {
            entry = row;
            visible = row != null;
            enabled = row != null && row.valid();
            displayString = row == null ? "" : row.fileName();
            groups = row == null ? "" : groupLabel(row);
            selected(selected);
        }

        @Override protected void drawContents(Minecraft mc, int labelColor) {
            FontRenderer font = mc.fontRenderer;
            font.drawStringWithShadow(ConfigButton.fit(font, displayString, width - 14), x + 7, y + 2, labelColor);
            font.drawStringWithShadow(ConfigButton.fit(font, groups, width - 14), x + 7, y + 3 + font.FONT_HEIGHT,
                    enabled ? 0xD0D0D0 : ConfigButton.MUTED_INK);
        }

        List<String> details() {
            List<String> lines = new ArrayList<>();
            lines.add(entry.fileId());
            if (!entry.fileName().equals(entry.documentName())) lines.add(entry.documentName());
            for (String group : entry.groups()) lines.add(tr("scope." + group));
            if (!entry.valid()) lines.add(groups);
            return lines;
        }
    }
}
