package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.presets.PresetJson;
import dev.rlcraftceaddons.ceqol.presets.PresetService.LibraryEntry;
import java.io.IOException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;

import static dev.rlcraftceaddons.ceqol.client.PresetConfigScreen.tr;

/** Rename a specific row without changing the input used to capture new presets. */
final class PresetRenameScreen extends GuiScreen {
    private final PresetConfigScreen parent;
    private final LibraryEntry entry;
    private GuiTextField name;
    private GuiButton submit;
    private String input, message = "";
    private int panelWidth, fieldY;
    private boolean compact, repeatCaptured, previousRepeat;

    PresetRenameScreen(PresetConfigScreen parent, LibraryEntry entry) {
        this.parent = parent;
        this.entry = entry;
        input = entry.fileName();
    }

    @Override public void initGui() {
        if (name != null) input = name.getText();
        if (!repeatCaptured) {
            previousRepeat = Keyboard.areRepeatEventsEnabled();
            repeatCaptured = true;
        }
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        name = null;
        submit = null;
        compact = width < 150 || height < 112;
        panelWidth = Math.max(1, Math.min(300, width - 24));
        int left = (width - panelWidth) / 2;
        if (compact) {
            addButton(new ConfigButton(1, left, Math.max(0, height - 24), panelWidth, 20, I18n.format("gui.cancel")));
            return;
        }
        fieldY = height / 2 - 10;
        int half = (panelWidth - 6) / 2;
        name = new GuiTextField(0, fontRenderer, left, fieldY, panelWidth, 18);
        name.setMaxStringLength(32);
        name.setText(input);
        name.setFocused(true);
        name.setCursorPositionEnd();
        name.setSelectionPos(0);
        submit = addButton(new ConfigButton(0, left, fieldY + 38, half, 20, tr("rename")).primary());
        addButton(new ConfigButton(1, left + panelWidth - half, fieldY + 38, half, 20, I18n.format("gui.cancel")));
        validateInput();
    }

    private void validateInput() {
        String proposed = name.getText();
        try {
            PresetJson.name(proposed);
            submit.enabled = !proposed.equals(entry.fileName()) || !proposed.equals(entry.documentName());
        } catch (IOException invalid) {
            submit.enabled = false;
            message = tr("rename_invalid");
        }
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (!button.enabled) return;
        if (button.id == 1) mc.displayGuiScreen(parent);
        else if (button.id == 0) message = parent.rename(entry, name.getText());
    }

    @Override protected void keyTyped(char character, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else if (submit != null && (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER)) actionPerformed(submit);
        else if (name != null && name.textboxKeyTyped(character, key)) {
            if (!input.equals(name.getText())) {
                input = name.getText();
                message = "";
                validateInput();
            }
        } else super.keyTyped(character, key);
    }

    @Override protected void mouseClicked(int x, int y, int button) throws IOException {
        if (name != null) name.mouseClicked(x, y, button);
        super.mouseClicked(x, y, button);
    }

    @Override public void updateScreen() {
        if (name != null) name.updateCursorCounter();
    }

    @Override public void onGuiClosed() {
        if (repeatCaptured) Keyboard.enableRepeatEvents(previousRepeat);
        repeatCaptured = false;
    }

    @Override public void drawScreen(int x, int y, float ticks) {
        drawDefaultBackground();
        if (width >= 80 && height >= 30) {
            int titleY = compact ? 8 : fieldY - 21;
            drawCenteredString(fontRenderer, ConfigButton.fit(fontRenderer, tr("rename_title", entry.fileName()), panelWidth),
                    width / 2, titleY, 0xFFFFFF);
        }
        if (compact) {
            if (height >= 70) drawCenteredString(fontRenderer,
                    ConfigButton.fit(fontRenderer, I18n.format("ceqol.config.window_small"), panelWidth),
                    width / 2, height / 2 - 10, 0xCCCCCC);
        } else {
            name.drawTextBox();
            drawCenteredString(fontRenderer, ConfigButton.fit(fontRenderer, message, panelWidth),
                    width / 2, fieldY + 24, 0xDDDD99);
        }
        super.drawScreen(x, y, ticks);
    }
}
