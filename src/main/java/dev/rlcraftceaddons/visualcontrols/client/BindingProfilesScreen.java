package dev.rlcraftceaddons.visualcontrols.client;

import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import dev.rlcraftceaddons.ceqol.client.ConfigConfirmScreen;
import dev.rlcraftceaddons.ceqol.client.SettingsChangesScreen;
import dev.rlcraftceaddons.ceqol.client.SettingsChangesScreen.Line;
import dev.rlcraftceaddons.visualcontrols.binding.BindingEditor;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfile;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfilePlan;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfileStore;
import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** Lists local profiles and keeps importing separate from applying a binding change. */
final class BindingProfilesScreen extends GuiScreen {
    private static final Logger LOG = LogManager.getLogger(BindingProfilesScreen.class);
    private static final int DONE = 0, SAVED_TAB = 1, IMPORT_TAB = 2, SAVE = 3, PREVIEW = 4, EXPORT = 5,
            IMPORT = 6, OPEN_FOLDER = 7, PREVIOUS = 8, NEXT = 9, REFRESH = 10, GUIDE = 11, FIRST_ROW = 20;
    private static final int LIST_TOP = 75, ROW_HEIGHT = 20;
    private static final int NORMAL = 0xEEEEEE, MUTED = 0xC0C0C0, WARNING = 0xFFD180;

    private final GuiScreen parent;
    private final BindingEditor editor;
    private final BindingProfileStore store;
    private GuiTextField name;
    private String draftName = "", selected, message = "";
    private boolean imports, small, typing, previousRepeat;
    private List<String> entries = Collections.emptyList();
    private List<String> instructions = Collections.emptyList();
    private int left, panelWidth, rows, page, listTop, guideY, guideWidth;
    private WriteProfile pending;
    private boolean dispatchingClick;
    private GuiButton clicked;

    BindingProfilesScreen(GuiScreen parent, BindingEditor editor, BindingProfileStore store) {
        this.parent = parent;
        this.editor = editor;
        this.store = store;
    }

    @Override public void initGui() {
        if (name != null) draftName = name.getText();
        if (!typing) {
            previousRepeat = Keyboard.areRepeatEventsEnabled();
            Keyboard.enableRepeatEvents(true);
            typing = true;
        }
        panelWidth = Math.max(1, Math.min(384, width - 24));
        left = (width - panelWidth) / 2;
        small = width < 164 || height < 170;
        guideWidth = width < 148 || height < 90 ? 0 : Math.max(56, fontRenderer.getStringWidth(VisualControlsScreen.tr("guide")) + 10);
        guideY = imports ? 51 : 72;
        int lineHeight = fontRenderer.FONT_HEIGHT + 2;
        int available = Math.max(0, (height - 72 - ROW_HEIGHT - guideY - 3) / lineHeight);
        instructions = small ? Collections.emptyList()
                : fontRenderer.listFormattedStringToWidth(tr(imports ? "import_hint" : "selection_hint"), panelWidth - 4);
        if (instructions.size() > available) {
            instructions = imports ? Collections.singletonList(tr("import_short")) : Collections.emptyList();
        }
        listTop = Math.max(LIST_TOP, guideY + instructions.size() * lineHeight + 3);
        rows = Math.max(1, (height - 72 - listTop) / ROW_HEIGHT);
        name = null;
        if (!small && !imports) {
            int saveWidth = Math.min(116, panelWidth / 2);
            name = new GuiTextField(0, fontRenderer, left + 1, 50, panelWidth - saveWidth - 6, 18);
            name.setMaxStringLength(32);
            name.setText(draftName);
        }
        reload();
    }

    private static String tr(String key, Object... args) {
        return VisualControlsScreen.tr("profiles." + key, args);
    }

    private void reload() {
        try {
            entries = imports ? store.importNames() : store.names();
        } catch (IOException failure) {
            entries = Collections.emptyList();
            showFailure("read_failed", failure);
        }
        if (selected != null && !entries.contains(selected)) {
            String requested = selected;
            selected = entries.stream().filter(requested::equalsIgnoreCase).findFirst().orElse(null);
        }
        setPage(page);
    }

    private int pageCount() {
        return Math.max(1, (entries.size() + rows - 1) / rows);
    }

    private void setPage(int next) {
        page = Math.max(0, Math.min(pageCount() - 1, next));
        rebuildButtons();
    }

    private void rebuildButtons() {
        buttonList.clear();
        int footer = Math.max(0, height - 24);
        if (guideWidth > 0) addButton(new ConfigButton(GUIDE, left + panelWidth - guideWidth, 5,
                guideWidth, 16, VisualControlsScreen.tr("guide")));
        if (small) {
            addButton(new ConfigButton(DONE, left, footer, panelWidth, Math.min(height, 20), I18n.format("gui.back")));
            return;
        }
        int half = (panelWidth - 4) / 2;
        int right = left + panelWidth - half;
        addButton(new ConfigButton(SAVED_TAB, left, 25, half, 20, tr("saved_tab")).selected(!imports));
        addButton(new ConfigButton(IMPORT_TAB, right, 25, half, 20, tr("import_tab")).selected(imports));
        if (name != null) {
            int x = name.x + name.width + 5;
            addButton(new ConfigButton(SAVE, x, 49, left + panelWidth - x, 20, tr("save")));
        }
        for (int row = 0; row < rows && page * rows + row < entries.size(); row++) {
            String entry = entries.get(page * rows + row);
            addButton(new ConfigButton(FIRST_ROW + row, left, listTop + row * ROW_HEIGHT,
                    panelWidth, ROW_HEIGHT - 2, entry).selected(entry.equals(selected)));
        }
        if (pageCount() > 1) {
            addButton(new ConfigButton(PREVIOUS, left, height - 69, 24, 16, "<")).enabled = page > 0;
            addButton(new ConfigButton(NEXT, left + panelWidth - 24, height - 69, 24, 16, ">"))
                    .enabled = page + 1 < pageCount();
        }
        if (imports) {
            addButton(new ConfigButton(IMPORT, left, height - 46, half, 20, tr("import_selected")).primary())
                    .enabled = selected != null;
            addButton(new ConfigButton(REFRESH, right, height - 46, half, 20, tr("refresh")));
        } else {
            addButton(new ConfigButton(PREVIEW, left, height - 46, half, 20, tr("preview")).primary())
                    .enabled = selected != null;
            addButton(new ConfigButton(EXPORT, right, height - 46, half, 20, tr("export")))
                    .enabled = selected != null;
        }
        addButton(new ConfigButton(OPEN_FOLDER, left, footer, half, 20,
                tr(imports ? "open_imports" : "open_exports")));
        addButton(new ConfigButton(DONE, right, footer, half, 20, I18n.format("gui.back")));
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (!button.enabled) return;
        if (dispatchingClick) {
            if (clicked == null) clicked = button;
            return;
        }
        try {
            switch (button.id) {
                case DONE: mc.displayGuiScreen(parent); break;
                case SAVED_TAB: switchTab(false); break;
                case IMPORT_TAB: switchTab(true); break;
                case SAVE: captureProfile(); break;
                case PREVIEW: preview(store.load(selected)); break;
                case EXPORT: exportProfile(store.load(selected)); break;
                case IMPORT: saveProfile(store.loadImport(selected), 0, true); break;
                case OPEN_FOLDER: openFolder(); break;
                case PREVIOUS: setPage(page - 1); break;
                case NEXT: setPage(page + 1); break;
                case REFRESH: reload(); break;
                case GUIDE:
                    VisualControlsScreen.openGuide(this, "profiles.guide.title", "profiles.guide.save",
                            "profiles.guide.apply", "profiles.guide.export", "profiles.guide.import");
                    break;
                default:
                    if (button.id >= FIRST_ROW) {
                        selected = entries.get(page * rows + button.id - FIRST_ROW);
                        message = "";
                        rebuildButtons();
                    }
            }
        } catch (IOException failure) {
            showFailure("read_failed", failure);
        }
    }

    private void switchTab(boolean importTab) {
        if (imports == importTab) return;
        if (name != null) draftName = name.getText();
        imports = importTab;
        selected = null;
        page = 0;
        message = "";
        initGui();
    }

    private void captureProfile() {
        try {
            saveProfile(editor.captureProfile(name.getText()), editor.countUnexportableBindings(), false);
        } catch (IllegalArgumentException failure) {
            message = tr("invalid_name");
        }
    }

    private void saveProfile(BindingProfile profile, int skipped, boolean imported) {
        String status = imported ? tr("imported") : skipped == 0 ? tr("saved") : tr("saved_some_skipped", skipped);
        writeProfile(profile, replace -> {
            store.save(profile, replace);
            imports = false;
            selected = profile.name();
            message = status;
            initGui();
            if (entries.contains(selected)) setPage(entries.indexOf(selected) / rows);
        });
    }

    private void exportProfile(BindingProfile profile) {
        writeProfile(profile, replace -> {
            store.export(profile, replace);
            message = tr("exported");
        });
    }

    private void writeProfile(BindingProfile profile, WriteProfile action) {
        try {
            action.write(false);
        } catch (FileAlreadyExistsException exists) {
            pending = action;
            mc.displayGuiScreen(new ConfigConfirmScreen(this, tr("overwrite_title"),
                    tr("overwrite_detail", profile.name()), 0));
        } catch (IOException failure) {
            showFailure("write_failed", failure);
        }
    }

    @Override public void confirmClicked(boolean confirmed, int id) {
        WriteProfile action = pending;
        pending = null;
        mc.displayGuiScreen(this);
        if (confirmed && action != null) {
            try {
                action.write(true);
            } catch (IOException failure) {
                showFailure("write_failed", failure);
            }
        }
    }

    private void openFolder() {
        try {
            Path folder = imports ? store.importsDirectory() : store.exportsDirectory();
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                message = tr("folder_unavailable");
                return;
            }
            Desktop.getDesktop().open(folder.toFile());
        } catch (IOException | SecurityException failure) {
            showFailure("folder_unavailable", failure);
        }
    }

    private void preview(BindingProfile profile) {
        BindingProfilePlan plan = editor.previewProfile(profile);
        List<Line> content = new ArrayList<>();
        if (!plan.conflicts.isEmpty()) content.add(new Line(tr("review.conflict_hint"), MUTED));
        for (BindingProfilePlan.Conflict conflict : plan.conflicts) {
            content.add(new Line(tr("review.conflict", bindingName(conflict.first), bindingName(conflict.second)), WARNING));
        }
        for (String key : plan.missing) content.add(new Line(tr("review.missing", key), MUTED));
        for (String key : plan.ambiguous) content.add(new Line(tr("review.ambiguous", key), WARNING));
        for (BindingProfilePlan.Change change : plan.changes) {
            content.add(new Line(tr("review.change", bindingName(change.binding),
                    change.previousModifier.getLocalizedComboName(change.previousCode),
                    change.nextModifier.getLocalizedComboName(change.nextCode)), NORMAL));
        }
        Runnable confirm = plan.changes.isEmpty() ? null : () -> apply(plan);
        Runnable resolve = plan.conflicts.isEmpty() ? null : () ->
                mc.displayGuiScreen(new BindingProfileConflictsScreen(profile, plan, this::preview));
        mc.displayGuiScreen(new SettingsChangesScreen(this, content, tr("review.title", profile.name()),
                tr("review.summary", plan.changes.size(), plan.conflicts.size(), plan.missing.size() + plan.ambiguous.size()),
                tr("review.apply"), I18n.format("gui.back"), tr("review.empty"), confirm, tr("resolve.open"), resolve));
    }

    private static String bindingName(KeyBinding binding) {
        return I18n.format(binding.getKeyDescription());
    }

    private void apply(BindingProfilePlan plan) {
        try {
            message = tr(editor.applyProfile(plan) ? "applied" : "stale");
        } catch (RuntimeException failure) {
            showFailure("apply_failed", failure);
        }
        mc.displayGuiScreen(this);
    }

    private void showFailure(String key, Exception failure) {
        LOG.warn("Keyboard profile operation failed", failure);
        message = tr(key);
    }

    @Override public void drawScreen(int x, int y, float partialTicks) {
        drawDefaultBackground();
        if (height >= 40) drawString(fontRenderer,
                fontRenderer.trimStringToWidth(tr("title"), Math.max(0, panelWidth - guideWidth - 6)), left, 9, NORMAL);
        if (small) {
            if (height >= 70) drawCenteredString(fontRenderer, fit(tr("window_small")), width / 2, 30, MUTED);
        } else {
            if (name != null) {
                name.drawTextBox();
                if (name.getText().isEmpty() && !name.isFocused()) {
                    drawString(fontRenderer, fontRenderer.trimStringToWidth(tr("name"), name.width - 8),
                            name.x + 4, name.y + 5, MUTED);
                }
            }
            int lineHeight = fontRenderer.FONT_HEIGHT + 2;
            for (int i = 0; i < instructions.size(); i++) {
                drawCenteredString(fontRenderer, fit(instructions.get(i)), width / 2, guideY + i * lineHeight, MUTED);
            }
            if (entries.isEmpty()) {
                drawCenteredString(fontRenderer, fit(tr(imports ? "imports_empty" : "empty")),
                        width / 2, listTop + 6, MUTED);
            }
            String status = message.isEmpty() && pageCount() > 1
                    ? I18n.format("ceqol.presets.preview.page", page + 1, pageCount()) : message;
            int statusWidth = pageCount() > 1 ? panelWidth - 54 : panelWidth;
            drawCenteredString(fontRenderer, fontRenderer.trimStringToWidth(status, statusWidth),
                    width / 2, height - 65, MUTED);
            if (!message.isEmpty() && fontRenderer.getStringWidth(message) > statusWidth
                    && y >= height - 70 && y < height - 49 && Math.abs(x - width / 2) <= statusWidth / 2) {
                drawHoveringText(Collections.singletonList(message), x, y);
            }
        }
        super.drawScreen(x, y, partialTicks);
    }

    private String fit(String text) {
        return fontRenderer.trimStringToWidth(text, panelWidth);
    }

    @Override public void updateScreen() {
        if (name != null) name.updateCursorCounter();
    }

    @Override protected void keyTyped(char character, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else if (name != null && name.textboxKeyTyped(character, key)) return;
        else if (key == Keyboard.KEY_NEXT) setPage(page + 1);
        else if (key == Keyboard.KEY_PRIOR) setPage(page - 1);
        else super.keyTyped(character, key);
    }

    @Override protected void mouseClicked(int x, int y, int button) throws IOException {
        if (name != null) name.mouseClicked(x, y, button);
        // Forge still iterates the button list after actionPerformed. An import
        // rebuilds the footer in place, so handle the click after that iteration.
        dispatchingClick = true;
        try {
            super.mouseClicked(x, y, button);
        } finally {
            dispatchingClick = false;
        }
        GuiButton action = clicked;
        clicked = null;
        if (action != null) actionPerformed(action);
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (!small && wheel != 0) setPage(page + (wheel < 0 ? 1 : -1));
    }

    @Override public void onGuiClosed() {
        if (typing) Keyboard.enableRepeatEvents(previousRepeat);
        typing = false;
    }

    @FunctionalInterface
    private interface WriteProfile {
        void write(boolean replace) throws IOException;
    }
}
