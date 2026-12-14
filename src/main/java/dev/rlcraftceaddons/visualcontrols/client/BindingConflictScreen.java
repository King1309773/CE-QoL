package dev.rlcraftceaddons.visualcontrols.client;

import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import dev.rlcraftceaddons.visualcontrols.binding.BindingIndex;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** The proposed assignment stays local to this screen until the player confirms. */
final class BindingConflictScreen extends GuiScreen {
    private final VisualControlsScreen parent;
    private final BindingIndex index;
    final KeyBinding target;
    final int oldCode, code;
    final KeyModifier oldModifier, modifier;
    final List<KeyBinding> conflicts;
    private final List<String> lines = new ArrayList<>();
    private int left, panelWidth, rows, page;
    private GuiButton previous, next;

    BindingConflictScreen(VisualControlsScreen parent, BindingIndex index, KeyBinding target,
                          int code, KeyModifier modifier, List<KeyBinding> conflicts) {
        this.parent = parent;
        this.index = index;
        this.target = target;
        this.oldCode = target.getKeyCode();
        this.oldModifier = target.getKeyModifier();
        this.code = code;
        this.modifier = modifier;
        this.conflicts = conflicts;
    }

    @Override public void initGui() {
        buttonList.clear();
        lines.clear();
        int footer = Math.max(0, height - 25);
        panelWidth = Math.max(1, Math.min(420, width - 16));
        left = (width - panelWidth) / 2;
        if (width < 240 || height < 130) {
            rows = 0;
            addButton(new ConfigButton(2, left, footer, panelWidth, Math.min(height, 20), I18n.format("gui.cancel")));
            return;
        }
        rows = Math.max(1, (height - 87) / (fontRenderer.FONT_HEIGHT + 3));
        addLine(VisualControlsScreen.tr("proposed", index.name(target), oldModifier.getLocalizedComboName(oldCode),
                modifier.getLocalizedComboName(code)));
        addLine(VisualControlsScreen.tr("conflict_choose"));
        addLine(VisualControlsScreen.tr("affected", conflicts.size()));
        for (KeyBinding other : conflicts) addLine("• " + index.name(other) + " — " + index.category(other));
        int slot = (panelWidth - 8) / 3;
        addButton(new ConfigButton(0, left, footer, slot, 20, VisualControlsScreen.tr("retry")).primary());
        addButton(new ConfigButton(1, left + slot + 4, footer, slot, 20, VisualControlsScreen.tr("confirm_bind")));
        addButton(new ConfigButton(2, left + (slot + 4) * 2, footer, slot, 20, I18n.format("gui.cancel")));
        previous = addButton(new ConfigButton(3, left, footer - 22, 24, 18, "<"));
        next = addButton(new ConfigButton(4, left + panelWidth - 24, footer - 22, 24, 18, ">"));
        setPage(page);
    }

    private void addLine(String text) {
        lines.addAll(fontRenderer.listFormattedStringToWidth(text, panelWidth - 12));
    }

    @Override public void drawScreen(int x, int y, float partialTicks) {
        drawDefaultBackground();
        if (height > 40) drawCenteredString(fontRenderer, VisualControlsScreen.tr("conflict_title"), width / 2, 10, 0xFFD180);
        if (rows > 0) {
            drawRect(left, 29, left + panelWidth, height - 50, 0xA0101010);
            for (int i = 0; i < rows && page * rows + i < lines.size(); i++)
                drawString(fontRenderer, lines.get(page * rows + i), left + 6, 34 + i * (fontRenderer.FONT_HEIGHT + 3), 0xEEEEEE);
            if (next.visible) drawCenteredString(fontRenderer, (page + 1) + " / " + pageCount(), width / 2, height - 42, 0xCCCCCC);
        }
        super.drawScreen(x, y, partialTicks);
    }

    private int pageCount() { return (lines.size() + rows - 1) / rows; }

    private void setPage(int requested) {
        if (rows == 0) return;
        int count = pageCount();
        page = Math.max(0, Math.min(requested, count - 1));
        previous.visible = next.visible = count > 1;
        previous.enabled = page > 0;
        next.enabled = page + 1 < count;
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (!button.enabled) return;
        switch (button.id) {
            case 0: parent.retryBinding(target); break;
            case 1: parent.confirmBinding(this); break;
            case 2: mc.displayGuiScreen(parent); break;
            case 3: setPage(page - 1); break;
            case 4: setPage(page + 1); break;
            default: break;
        }
    }

    @Override protected void keyTyped(char character, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else if (key == Keyboard.KEY_NEXT || key == Keyboard.KEY_DOWN) setPage(page + 1);
        else if (key == Keyboard.KEY_PRIOR || key == Keyboard.KEY_UP) setPage(page - 1);
        else super.keyTyped(character, key);
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) setPage(page + (wheel < 0 ? 1 : -1));
    }
}
