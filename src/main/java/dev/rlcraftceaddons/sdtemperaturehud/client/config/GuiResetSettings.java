package dev.rlcraftceaddons.sdtemperaturehud.client.config;

import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import dev.rlcraftceaddons.ceqol.client.ConfigConfirmScreen;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiYesNoCallback;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;

public final class GuiResetSettings extends GuiScreen implements GuiYesNoCallback {
    private final GuiHudConfig parent;
    private int panelWidth, firstY;
    GuiResetSettings(GuiHudConfig parent) { this.parent = parent; }

    @Override public void initGui() {
        buttonList.clear();
        panelWidth = Math.max(1, Math.min(300, width - 24));
        int left = (width - panelWidth) / 2;
        int footer = height - 27;
        firstY = Math.min(68, Math.max(22, footer - 70));
        for (int index = 0; index < 3; index++)
            buttonList.add(new ConfigButton(index, left, firstY + index * 23, panelWidth, 20,
                I18n.format("sdtemperaturehud.settings.reset." + index)));
        buttonList.add(new ConfigButton(3, left, footer, panelWidth, 20, I18n.format("gui.back")));
    }
    @Override protected void actionPerformed(GuiButton button) {
        if (button.id == 3) { mc.displayGuiScreen(parent); return; }
        if (button.id >= 0 && button.id < 3)
            mc.displayGuiScreen(new ConfigConfirmScreen(this,
                I18n.format("sdtemperaturehud.config.reset.confirm.title"),
                I18n.format("sdtemperaturehud.settings.reset.confirm." + button.id), button.id));
    }
    @Override public void confirmClicked(boolean confirmed, int id) {
        if (confirmed) {
            parent.resetDraft(id);
            mc.displayGuiScreen(parent);
        } else mc.displayGuiScreen(this);
    }
    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer, fontRenderer.trimStringToWidth(
            I18n.format("sdtemperaturehud.settings.reset.title"), panelWidth), width / 2, 14, 0xFFFFFF);
        int y = 34;
        for (String line : fontRenderer.listFormattedStringToWidth(
            I18n.format("sdtemperaturehud.settings.reset.notice"), panelWidth)) {
            if (y + fontRenderer.FONT_HEIGHT > firstY - 3) break;
            drawString(fontRenderer, line, (width - panelWidth) / 2, y, 0xCCCCCC);
            y += fontRenderer.FONT_HEIGHT + 2;
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
    @Override protected void keyTyped(char typedChar, int keyCode) throws java.io.IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(parent); return; }
        super.keyTyped(typedChar, keyCode);
    }
}

