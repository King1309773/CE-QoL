package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.presets.PresetService;
import dev.rlcraftceaddons.ceqol.presets.PresetService.HistoryEntry;
import dev.rlcraftceaddons.ceqol.presets.PresetService.UndoPreview;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;
import static dev.rlcraftceaddons.ceqol.client.PresetConfigScreen.tr;

final class PresetHistoryScreen extends GuiScreen {
    private static final int FIRST_ENTRY = 100;
    private final GuiScreen parent;
    private final PresetService service;
    private List<HistoryEntry> entries = Collections.emptyList();
    private int panelWidth;
    private boolean small;
    private String message = "";

    PresetHistoryScreen(GuiScreen parent, PresetService service) {
        this.parent = parent;
        this.service = service;
    }

    @Override public void initGui() {
        buttonList.clear();
        panelWidth = Math.max(1, Math.min(380, width - 24));
        int left = (width - panelWidth) / 2;
        addButton(new ConfigButton(0, left, Math.max(0, height - 24), panelWidth, 20, I18n.format("gui.done")));
        small = width < 160 || height < 165;
        if (small) return;
        try {
            entries = service.history();
        } catch (IOException failure) {
            entries = Collections.emptyList();
            message = tr("failed");
        }
        int spacing = Math.min(23, (height - 87) / 5);
        for (int i = 0; i < entries.size(); i++) {
            HistoryEntry entry = entries.get(i);
            String text = tr("history.row", label(entry), entry.changes().size());
            addButton(new ConfigButton(FIRST_ENTRY + i, left, 42 + i * spacing, panelWidth,
                    Math.min(20, spacing - 1), text));
        }
    }

    private String label(HistoryEntry entry) {
        if (entry.isHudLayout()) return tr("history.hud");
        return entry.name().isEmpty() ? tr("history.legacy") : entry.name();
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (button.id == 0) {
            mc.displayGuiScreen(parent);
            return;
        }
        int index = button.id - FIRST_ENTRY;
        if (index < 0 || index >= entries.size()) return;
        HistoryEntry selected = entries.get(index);
        if (index > 0) {
            mc.displayGuiScreen(new PresetChangesScreen(this, selected.changes(), label(selected),
                    tr("history.older"), tr("history.undo"), "", null));
            return;
        }
        try {
            UndoPreview preview = service.previewHistoryUndo(selected);
            boolean skip = preview.fieldCount() == 0;
            String subtitle = tr("history.count", preview.fieldCount(), selected.changes().size());
            mc.displayGuiScreen(new PresetChangesScreen(this, preview.changes(), label(selected),
                    subtitle, tr(skip ? "history.skip" : "history.undo"), tr("history.protected"),
                    () -> undo(preview)));
        } catch (IOException failure) {
            message = tr("history.changed");
            initGui();
        }
    }

    private void undo(UndoPreview preview) {
        try {
            service.undo(preview);
            message = tr(preview.fieldCount() == 0 ? "history.skipped" : "history.undone");
        } catch (IOException | RuntimeException failure) {
            message = tr("history.undo_failed");
        }
        mc.displayGuiScreen(this);
    }

    @Override protected void keyTyped(char character, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else super.keyTyped(character, key);
    }

    @Override public void drawScreen(int x, int y, float ticks) {
        drawDefaultBackground();
        if (height >= 40) center(tr("history"), 9, 0xFFFFFF);
        if (small) {
            if (height >= 80) center(I18n.format("ceqol.config.window_small"), 32, 0xCCCCCC);
        } else {
            center(tr("history.order"), 27, 0xCCCCCC);
            if (entries.isEmpty() && message.isEmpty()) center(tr("history.empty"), 54, 0xDDDDDD);
            center(message, height - 39, 0xDDDD99);
        }
        super.drawScreen(x, y, ticks);
        for (GuiButton button : buttonList) {
            if (button.isMouseOver() && fontRenderer.getStringWidth(button.displayString) > button.width - 8) {
                drawHoveringText(Collections.singletonList(button.displayString), x, y);
                break;
            }
        }
    }

    private void center(String text, int y, int color) {
        drawCenteredString(fontRenderer, ConfigButton.fit(fontRenderer, text, panelWidth), width / 2, y, color);
    }
}
