package dev.rlcraftceaddons.sdtemperaturehud.client.config;

import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import dev.rlcraftceaddons.ceqol.client.SettingsChangesScreen;
import dev.rlcraftceaddons.sdtemperaturehud.client.map.MapIntegrationController;
import java.io.IOException;
import java.util.Arrays;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;

/** A child of the existing transaction: Back/Escape never applies or discards the parent's draft. */
public final class GuiMapIntegration extends GuiScreen {
    private static final int BACK = 2, GUIDE = 3;
    private final GuiScreen parent;
    private final SettingsWorkingCopy draft;
    private int panelWidth, left, firstY, rowGap, footerY;

    public GuiMapIntegration(GuiScreen parent, SettingsWorkingCopy draft) {
        this.parent = parent;
        this.draft = draft;
    }

    @Override public void initGui() {
        buttonList.clear();
        panelWidth = Math.max(1, Math.min(300, width - 24));
        left = (width - panelWidth) / 2;
        footerY = height - 27;
        firstY = Math.min(42, Math.max(24, footerY - 46));
        rowGap = Math.min(57, Math.max(22, (footerY - firstY - 2) / 2));
        for (int index = 0; index < 2; index++) {
            boolean mini = index == 0;
            boolean enabled = draft.worldMapEnabled;
            String label = tr(mini ? "minimap" : "worldmap") + " · "
                + (mini ? tr("managed_short") : I18n.format(enabled ? "options.on" : "options.off"));
            ConfigButton button = new ConfigButton(index, left, firstY + index * rowGap, panelWidth, 20, label);
            if (mini) button.readout();
            else button.toggle(enabled).enabled = ready(false);
            buttonList.add(button);
        }
        int footerWidth = (panelWidth - 6) / 2;
        buttonList.add(new ConfigButton(GUIDE, left, footerY, footerWidth, 20, tr("guide")));
        buttonList.add(new ConfigButton(BACK, left + panelWidth - footerWidth, footerY, footerWidth, 20,
            I18n.format("gui.back")).primary());
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (button.id == BACK) {
            mc.displayGuiScreen(parent);
        } else if (button.id == GUIDE) {
            mc.displayGuiScreen(SettingsChangesScreen.guide(this, Arrays.asList(
                new SettingsChangesScreen.Line(tr("guide.minimap"), 0xDDDDDD),
                new SettingsChangesScreen.Line(tr("guide.worldmap"), 0xDDDDDD),
                new SettingsChangesScreen.Line(tr("guide.reference"), 0xF0D193)), tr("title")));
        } else if (button.id == 1 && ready(false)) {
            draft.worldMapEnabled = !draft.worldMapEnabled;
            initGui();
        }
    }

    @Override protected void keyTyped(char character, int code) throws IOException {
        if (code == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else super.keyTyped(character, code);
    }

    @Override public void drawScreen(int mouseX, int mouseY, float ticks) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer, fontRenderer.trimStringToWidth(tr("title"), panelWidth), width / 2, 11, 0xFFFFFF);
        for (int index = 0; index < 2; index++) {
            int y = firstY + index * rowGap + 24;
            int bottom = index == 0 ? firstY + rowGap - 3 : footerY - 4;
            for (String line : fontRenderer.listFormattedStringToWidth(caption(index == 0), panelWidth)) {
                if (y + fontRenderer.FONT_HEIGHT > bottom) break;
                drawString(fontRenderer, line, left, y, 0xCCCCCC);
                y += fontRenderer.FONT_HEIGHT + 2;
            }
        }
        super.drawScreen(mouseX, mouseY, ticks);
        for (GuiButton button : buttonList) {
            if (button.id >= BACK || mouseX < button.x || mouseX >= button.x + button.width
                || mouseY < button.y || mouseY >= button.y + button.height) continue;
            boolean mini = button.id == 0;
            drawHoveringText(fontRenderer.listFormattedStringToWidth(ready(mini)
                ? tr(mini ? "guide.minimap" : "guide.worldmap") : caption(mini), Math.min(240, panelWidth)), mouseX, mouseY);
            break;
        }
    }

    private static boolean ready(boolean mini) { return "ready".equals(MapIntegrationController.availability(mini)); }

    private static String caption(boolean mini) {
        String state = MapIntegrationController.availability(mini);
        return tr("ready".equals(state) ? mini ? "caption.minimap" : "caption.worldmap" : state);
    }

    private static String tr(String key) { return I18n.format("sdtemperaturehud.map." + key); }
}
