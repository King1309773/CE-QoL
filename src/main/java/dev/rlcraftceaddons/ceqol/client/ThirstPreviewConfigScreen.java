package dev.rlcraftceaddons.ceqol.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

@SideOnly(Side.CLIENT)
public final class ThirstPreviewConfigScreen extends GuiScreen {
    public static final int DONE = 0, TOOLTIP = 1, HUD = 2, SHIFT_DETAILS = 3, CANCEL = 4;
    private static final int GUIDE = 5, SETTINGS_TOP = 27, ROW_GAP = 5;
    private static final String[] OPTION_KEYS = {"tooltip", "hud", "shift"};
    private final GuiScreen parent;
    private final int searchTarget;
    private final ThirstSettingsDraft draft = new ThirstSettingsDraft();
    private int panelWidth, panelLeft, top, footerY;
    private boolean compact;
    private boolean saveFailed;

    public ThirstPreviewConfigScreen(GuiScreen parent) { this(parent, -1); }
    ThirstPreviewConfigScreen(GuiScreen parent, int searchTarget) {
        this.parent = parent;
        this.searchTarget = searchTarget;
    }

    @Override public void initGui() {
        buttonList.clear();
        compact = width < 160 || height < 110;
        panelWidth = Math.max(1, Math.min(344, width - 24));
        panelLeft = (width - panelWidth) / 2;
        int footerHeight = Math.max(1, Math.min(20, height));
        top = Math.max(0, (height - 154) / 2);
        footerY = Math.max(0, height - top - footerHeight - 4);
        if (compact) {
            addButton(new ConfigButton(CANCEL, panelLeft, footerY, panelWidth, footerHeight, I18n.format("gui.cancel")));
            return;
        }
        int remaining = footerY - top - SETTINGS_TOP - 3 - (OPTION_KEYS.length - 1) * ROW_GAP;
        int buttonHeight = Math.min(20, Math.max(14, remaining / OPTION_KEYS.length));
        boolean[] values = {draft.showTooltip(), draft.showHud(), draft.showDetailsWithShift()};
        int y = top + SETTINGS_TOP;
        for (int i = 0; i < OPTION_KEYS.length; i++) {
            addButton(new ConfigButton(TOOLTIP + i, panelLeft, y, panelWidth, buttonHeight,
                    label(OPTION_KEYS[i], values[i])).toggle(values[i]));
            y += buttonHeight + ROW_GAP;
        }
        int third = (panelWidth - 8) / 3;
        addButton(new ConfigButton(DONE, panelLeft, footerY, third, footerHeight,
                I18n.format("ceqol.config.save")).primary());
        addButton(new ConfigButton(GUIDE, panelLeft + third + 4, footerY, third, footerHeight, tr("guide")));
        int cancelX = panelLeft + 2 * (third + 4);
        addButton(new ConfigButton(CANCEL, cancelX, footerY, panelLeft + panelWidth - cancelX, footerHeight,
                I18n.format("gui.cancel")));
        ConfigButton.highlight(buttonList, searchTarget);
    }

    private static String tr(String key, Object... args) {
        return I18n.format("ceqol.config.thirst." + key, args);
    }

    private String label(String key, boolean value) {
        return tr(key, I18n.format(value ? "options.on" : "options.off"));
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (!button.enabled) return;
        if (button.id == DONE) {
            try {draft.apply();}
            catch(IOException failure) {saveFailed=true;return;}
            mc.displayGuiScreen(parent);
            return;
        }
        if (button.id == CANCEL) { mc.displayGuiScreen(parent); return; }
        if (button.id == GUIDE) {
            List<SettingsChangesScreen.Line> instructions = new ArrayList<>();
            for (String option : OPTION_KEYS) {
                instructions.add(new SettingsChangesScreen.Line(tr(option + ".hint"), 0xDDDDDD));
            }
            instructions.add(new SettingsChangesScreen.Line(tr("footer"), 0xDDDDDD));
            mc.displayGuiScreen(SettingsChangesScreen.guide(this, instructions, tr("guide.title")));
            return;
        }
        if (button.id == TOOLTIP) draft.toggleTooltip();
        else if (button.id == HUD) draft.toggleHud();
        else if (button.id == SHIFT_DETAILS) draft.toggleDetails();
        else return;
        initGui();
    }

    @Override protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else super.keyTyped(typedChar, keyCode);
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        if (width >= 80 && height >= 30) {
            drawCenteredString(fontRenderer, fontRenderer.trimStringToWidth(
                    I18n.format(saveFailed?"ceqol.config.save_failed":"ceqol.config.thirst"), Math.max(1, width - 16)),
                    width / 2, top + 10, saveFailed?0xFF7777:0xFFFFFF);
        }
        if (compact && height >= 70) {
            drawCenteredString(fontRenderer, fontRenderer.trimStringToWidth(
                    I18n.format("ceqol.config.window_small"), Math.max(1, width - 16)),
                    width / 2, height / 2 - 10, 0xCCCCCC);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (!compact) {
            for (GuiButton button : buttonList) {
                if (!button.isMouseOver()) continue;
                String hint = button.id == TOOLTIP ? "tooltip" : button.id == HUD ? "hud"
                        : button.id == SHIFT_DETAILS ? "shift" : button.id == DONE ? "save"
                        : button.id == CANCEL ? "cancel" : "guide";
                drawHoveringText(fontRenderer.listFormattedStringToWidth(tr(hint + ".hint"),
                        Math.max(1, Math.min(240, width - 20))), mouseX, mouseY);
                break;
            }
        }
    }
}
