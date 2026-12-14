package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.client.SettingsChangesScreen.Line;
import dev.rlcraftceaddons.ceqol.presets.SharedSettingsService;
import dev.rlcraftceaddons.ceqol.presets.SharedSettingsService.Change;
import dev.rlcraftceaddons.ceqol.presets.SharedSettingsService.Preview;
import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** Reviews shared client settings and queues them for the destination's next launch. */
final class SharedSettingsScreen extends GuiScreen {
    private static final Logger LOG = LogManager.getLogger(SharedSettingsScreen.class);
    private static final String PREFIX = "ceqol.shared.";
    private static final int BACK = 0, SAVE = 1, FOLDER = 2, CANCEL = 3, PREVIOUS = 4, NEXT = 5, UNDO = 6,
            GUIDE = 7, FILE = 10;
    private static final int GUIDE_TOP = 27, ROW = 22;
    private final GuiScreen parent;
    private final SharedSettingsService service;
    private List<Path> profiles = Collections.emptyList();
    private List<String> instructions = Collections.emptyList();
    private String status = "", feedback = "";
    private int page, pages, rows, contentWidth, fileTop, lineHeight;
    private boolean small, canUndo;

    SharedSettingsScreen(GuiScreen parent) {
        this.parent = parent;
        Path config = Loader.instance().getConfigDir().toPath();
        service = new SharedSettingsService(config, SharedSettingsService.sharedDirectory(config), Loader::isModLoaded);
    }

    @Override public void initGui() {
        canUndo = false;
        try {
            profiles = service.profiles();
            status = service.status();
            canUndo = !"pending".equals(status) && service.hasUndo();
        } catch (IOException failure) {
            fail(failure);
        }
        rebuild();
    }

    private void rebuild() {
        buttonList.clear();
        contentWidth = Math.max(1, Math.min(382, width - 24));
        int left = (width - contentWidth) / 2;
        int footer = Math.max(0, height - 24);
        small = width < 170 || height < 143;
        if (small) {
            addButton(new ConfigButton(BACK, left, footer, contentWidth, 20, I18n.format("gui.back")));
            return;
        }
        lineHeight = fontRenderer.FONT_HEIGHT + 3;
        instructions = instructions(Math.max(0, (height - 147) / lineHeight));
        int actionTop = GUIDE_TOP + (instructions.isEmpty() ? 0 : instructions.size() * lineHeight + 4);
        int guideWidth = Math.max(62, contentWidth / 3);
        addButton(new ConfigButton(SAVE, left, actionTop, contentWidth - guideWidth - 4, 20, tr("save")).primary());
        addButton(new ConfigButton(GUIDE, left + contentWidth - guideWidth, actionTop, guideWidth, 20, tr("guide")));
        fileTop = actionTop + 28;

        int buttonWidth = (contentWidth - 8) / 3;
        addButton(new ConfigButton(FOLDER, left, footer, buttonWidth, 20, tr("folder")));
        boolean pending = "pending".equals(status);
        int actionX = left + buttonWidth + 4;
        if (pending) {
            addButton(new ConfigButton(CANCEL, actionX, footer, buttonWidth, 20, tr("cancel")));
        } else {
            addButton(new ConfigButton(UNDO, actionX, footer, buttonWidth, 20, tr("undo"))).enabled = canUndo;
        }
        addButton(new ConfigButton(BACK, left + contentWidth - buttonWidth, footer, buttonWidth, 20,
                I18n.format("gui.back")));
        rows = Math.max(1, (height - fileTop - 64) / ROW);
        pages = Math.max(1, (profiles.size() + rows - 1) / rows);
        page = Math.min(page, pages - 1);
        if (pages > 1) {
            addButton(new ConfigButton(PREVIOUS, left, height - 66, 24, 18, "<")).enabled = page > 0;
            addButton(new ConfigButton(NEXT, left + contentWidth - 24, height - 66, 24, 18, ">")).enabled = page + 1 < pages;
        }
        for (int index = page * rows; index < Math.min(profiles.size(), (page + 1) * rows); index++) {
            addButton(new ConfigButton(FILE + index, left, fileTop + (index % rows) * ROW, contentWidth, 20,
                    profiles.get(index).getFileName().toString())).enabled = !pending;
        }
    }

    private List<String> instructions(int availableLines) {
        List<String> lines = new ArrayList<>(fontRenderer.listFormattedStringToWidth(tr("description"), contentWidth - 2));
        lines.addAll(fontRenderer.listFormattedStringToWidth(tr("restore_hint"), contentWidth - 2));
        if (lines.size() <= availableLines) return lines;
        List<String> compact = fontRenderer.listFormattedStringToWidth(tr("compact_hint"), contentWidth - 2);
        return compact.size() <= availableLines ? compact : Collections.emptyList();
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (!button.enabled) return;
        try {
            switch (button.id) {
                case BACK: mc.displayGuiScreen(parent); return;
                case SAVE:
                    Path exported = service.exportCurrent();
                    page = 0;
                    feedback = tr("saved", exported.getFileName());
                    initGui();
                    return;
                case GUIDE: openGuide(); return;
                case FOLDER:
                    if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                        feedback = service.directory().toString();
                    } else {
                        Desktop.getDesktop().open(service.directory().toFile());
                    }
                    return;
                case CANCEL:
                    service.cancel();
                    feedback = tr("cancelled");
                    initGui();
                    return;
                case PREVIOUS: changePage(-1); return;
                case NEXT: changePage(1); return;
                case UNDO: review(service.previewUndo(), true); break;
                default: review(service.preview(profiles.get(button.id - FILE)), false); break;
            }
        } catch (IOException | RuntimeException failure) {
            fail(failure);
        }
    }

    private void openGuide() {
        List<Line> lines = Arrays.asList(
                new Line(tr("guide.scope"), 0xF0F0F0),
                new Line(tr("guide.mods"), 0xCCCCCC),
                new Line(tr("guide.export"), 0xF0F0F0),
                new Line(tr("guide.export_steps"), 0xCCCCCC),
                new Line(tr("guide.restore"), 0xF0F0F0),
                new Line(tr("guide.restore_steps"), 0xCCCCCC),
                new Line(tr("guide.move"), 0xCCCCCC));
        mc.displayGuiScreen(SettingsChangesScreen.guide(this, lines, tr("guide.title")));
    }

    private void review(Preview preview, boolean undo) {
        if (preview == null) {
            feedback = tr("undo_empty");
            initGui();
            return;
        }
        List<Line> lines = new ArrayList<>();
        for (Change change : preview.changes) {
            if (change.missing) {
                lines.add(new Line(tr("missing", change.mod), 0xFFD184));
                continue;
            }
            String heading = tr("changes", change.path, change.keys.size());
            lines.add(new Line(heading, 0xF0F0F0));
            if (change.skipped != 0) {
                lines.add(new Line(tr(undo ? "undo_skipped" : "skipped", change.skipped), 0xFFD184));
            }
            for (String key : change.keys) lines.add(new Line("  " + key, 0xBBBBBB));
        }
        mc.displayGuiScreen(new SettingsChangesScreen(this, lines, tr(undo ? "undo_review" : "review"),
                undo ? tr("undo_hint") : tr("from", preview.source), tr(undo ? "undo_queue" : "queue"),
                I18n.format("gui.back"), tr(undo ? "undo_empty" : "no_changes"),
                preview.hasChanges() ? () -> schedule(preview) : null));
    }

    private void schedule(Preview preview) {
        try {
            service.schedule(preview);
            feedback = "";
        } catch (IOException failure) {
            fail(failure);
        }
        mc.displayGuiScreen(this);
    }

    private void fail(Exception failure) {
        LOG.warn("Could not read or save shared helper settings", failure);
        feedback = tr("error");
    }

    @Override public void drawScreen(int mouseX, int mouseY, float ticks) {
        drawDefaultBackground();
        if (height > 38) centered(tr("title"), 10, 0xFFFFFF);
        if (small) {
            if (height > 80) centered(I18n.format("ceqol.config.window_small"), 31, 0xCCCCCC);
        } else {
            int left = (width - contentWidth) / 2;
            for (int i = 0; i < instructions.size(); i++) {
                drawString(fontRenderer, instructions.get(i), left + 1, GUIDE_TOP + i * lineHeight, 0xCCCCCC);
            }
            if (profiles.isEmpty()) centered(tr("empty"), fileTop + 5, 0xCCCCCC);
            if (pages > 1) centered(I18n.format("ceqol.presets.preview.page", page + 1, pages), height - 62, 0xCCCCCC);
            if (!feedback.isEmpty()) centered(feedback, height - 41, 0xFFD184);
            else if (!status.isEmpty()) centered(tr("status." + status), height - 41, 0xFFD184);
        }
        super.drawScreen(mouseX, mouseY, ticks);
        for (GuiButton button : buttonList) {
            if (button.visible && button.isMouseOver()
                    && fontRenderer.getStringWidth(button.displayString) > button.width - 8) {
                drawHoveringText(Collections.singletonList(button.displayString), mouseX, mouseY);
                return;
            }
        }
    }

    private void centered(String message, int y, int color) {
        drawCenteredString(fontRenderer, ConfigButton.fit(fontRenderer, message, contentWidth), width / 2, y, color);
    }

    private void changePage(int delta) {
        if (small) return;
        page = Math.max(0, Math.min(pages - 1, page + delta));
        rebuild();
    }

    @Override protected void keyTyped(char character, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else if (key == Keyboard.KEY_PRIOR) changePage(-1);
        else if (key == Keyboard.KEY_NEXT) changePage(1);
        else super.keyTyped(character, key);
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) changePage(wheel < 0 ? 1 : -1);
    }

    private static String tr(String name, Object... values) {
        return I18n.format(PREFIX + name, values);
    }
}
