package dev.rlcraftceaddons.ceqol.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.fml.client.config.GuiUtils;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class ConfigButton extends GuiButton {
    public static final int INK = 0xE0E0E0;
    public static final int MUTED_INK = 0xA0A0A0;
    public static final int HIGHLIGHT_INK = 0xFFFFA0;
    private boolean primary, selected, readout;
    private Boolean toggle;

    public ConfigButton(int id, int x, int y, int width, int height, String label) {
        super(id, x, y, width, height, label);
    }

    public ConfigButton primary() {
        primary = true;
        return this;
    }

    public ConfigButton selected(boolean value) {
        selected = value;
        return this;
    }

    public static void highlight(List<GuiButton> buttons, int id) {
        if (id < 0) return;
        for (GuiButton button : buttons) {
            if (button.id == id && button instanceof ConfigButton) {
                ((ConfigButton) button).selected(true);
                return;
            }
        }
    }

    public ConfigButton toggle(boolean value) {
        toggle = value;
        return this;
    }

    public ConfigButton readout() {
        readout = true;
        enabled = false;
        return this;
    }

    protected boolean hasKeyboardFocus() {
        return false;
    }

    @Override public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
        if (!visible) return;
        hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        if (width < 5 || height < 6) return;
        boolean highlight = selected || enabled && (hovered || hasKeyboardFocus());
        drawWidget(x, y, width, height, selected ? 2 : getHoverState(highlight), zLevel);
        int labelColor = highlight ? HIGHLIGHT_INK : enabled && primary ? 0xFFFFFF
                : enabled || readout ? INK : MUTED_INK;
        drawContents(mc, packedFGColour != 0 ? packedFGColour : labelColor);
    }

    public static void drawSecondaryFrame(int x, int y, int width, int height, boolean enabled, boolean hovered) {
        if (width < 5 || height < 6) return;
        drawWidget(x, y, width, height, enabled ? hovered ? 2 : 1 : 0, 0);
    }

    private static void drawWidget(int x, int y, int width, int height, int state, float depth) {
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.blendFunc(770, 771);
        GuiUtils.drawContinuousTexturedBox(BUTTON_TEXTURES, x, y, 0, 46 + state * 20,
                width, height, 200, 20, 2, 3, 2, 2, depth);
    }

    protected void drawContents(Minecraft mc, int labelColor) {
        FontRenderer font = mc.fontRenderer;
        boolean showToggle = toggle != null && width >= 40 && height >= 12;
        int textWidth = width - (showToggle ? 18 : 0);
        if (height >= font.FONT_HEIGHT + 2) {
            String label = fit(font, displayString, textWidth - 8);
            font.drawStringWithShadow(label, x + (textWidth - font.getStringWidth(label)) / 2,
                y + (height - font.FONT_HEIGHT) / 2, labelColor);
        }
        if (showToggle) {
            int left = x + width - 14;
            int top = y + (height - 8) / 2;
            drawRect(left, top, left + 8, top + 8, 0xFF202020);
            drawRect(left + 1, top + 1, left + 7, top + 7, 0xFF606060);
            if (toggle) {
                drawRect(left + 2, top + 2, left + 6, top + 6, enabled ? 0xFFE0E0E0 : 0xFFA0A0A0);
            }
        }
    }

    public static String fit(FontRenderer font, String text, int width) {
        if (width <= 0) return "";
        if (font.getStringWidth(text) <= width) return text;
        int ellipsisWidth = font.getStringWidth("...");
        if (width < ellipsisWidth) return font.trimStringToWidth(text, width);
        return font.trimStringToWidth(text, width - ellipsisWidth) + "...";
    }
}
