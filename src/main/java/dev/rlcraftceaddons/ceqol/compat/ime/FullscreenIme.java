package dev.rlcraftceaddons.ceqol.compat.ime;

import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.thirstpreview.client.PreviewRenderState;
import java.lang.reflect.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.Util;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.Display;

/** Shows the operating system's candidate list near a focused, visible text field. */
public final class FullscreenIme {
    private static final long SAMPLE_INTERVAL_NS = 50_000_000L;
    private static FullscreenIme instance;

    private WindowsIme ime;
    private Field scrollOffset;
    private GuiScreen screen;
    private GuiTextField drawnField;
    private GuiTextField lastField;
    private long sampledAt;
    private ImeCandidates candidates = ImeCandidates.EMPTY;
    private boolean unavailable;

    public static void register() {
        if (Util.getOSType() == Util.EnumOS.WINDOWS && Loader.isModLoaded("cleanroom")
                && !Loader.isModLoaded("ingameime")) {
            instance = new FullscreenIme();
            MinecraftForge.EVENT_BUS.register(instance);
        }
    }

    public static void observeTextField(GuiTextField field) {
        dev.rlcraftceaddons.ceqol.client.tools.ItemLocks.observe(field);
        FullscreenIme observer = instance;
        if (observer != null && observer.screen != null && field.isFocused() && field.getVisible()) {
            observer.drawnField = field;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void begin(GuiScreenEvent.DrawScreenEvent.Pre event) {
        screen = !unavailable && Feature.FULLSCREEN_IME.enabled() && Display.isFullscreen()
                && supported(event.getGui()) ? event.getGui() : null;
        drawnField = null;
        if (screen == null) clearPage();
    }

    private static boolean supported(GuiScreen screen) {
        String name = screen.getClass().getName();
        return screen instanceof GuiChat || screen instanceof dev.rlcraftceaddons.ceqol.client.tools.DropPicker
                || screen instanceof dev.rlcraftceaddons.ceqol.client.tools.DropScreen || name.startsWith("xaero.")
                || name.equals("net.blay09.mods.waystones.client.gui.GuiEditWaystone")
                || name.equals("com.raoulvdberge.refinedstorage.gui.grid.GuiGrid");
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void render(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (screen == null || event.getGui() != screen) return;
        screen = null;
        GuiTextField input = drawnField;
        drawnField = null;
        if (input == null || !input.isFocused()) {
            clearPage();
            return;
        }
        try {
            if (ime == null) {
                scrollOffset = ObfuscationReflectionHelper.findField(GuiTextField.class, "field_146225_q");
                ime = new WindowsIme();
            }
            long now = System.nanoTime();
            if (lastField != input || now - sampledAt >= SAMPLE_INTERVAL_NS) {
                sampledAt = now;
                lastField = input;
                candidates = ime.currentPage();
            }
            if (candidates.entries.isEmpty()) return;
            FontRenderer font = Minecraft.getMinecraft().fontRenderer;
            String value = input.getText();
            int end = Math.min(input.getCursorPosition(), value.length());
            int start = Math.max(0, Math.min(end, scrollOffset.getInt(input)));
            int cursorX = input.x + (input.getEnableBackgroundDrawing() ? 4 : 0)
                    + font.getStringWidth(value.substring(start, end));
            GuiScreen gui = event.getGui();
            try (PreviewRenderState ignored = PreviewRenderState.capture()) {
                GlStateManager.disableDepth();
                GlStateManager.disableLighting();
                GlStateManager.enableTexture2D();
                drawCandidates(font, candidates, cursorX, input.y, input.height, gui.width, gui.height);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            disable(failure);
        }
    }

    static void drawCandidates(FontRenderer font, ImeCandidates page, int x, int y, int height,
                               int screenWidth, int screenHeight) {
        int rowHeight = font.FONT_HEIGHT + 3;
        int above = Math.max(0, (y - 6) / rowHeight);
        int below = Math.max(0, (screenHeight - y - height - 6) / rowHeight);
        boolean placeBelow = above < page.entries.size() && below > above;
        int rows = Math.min(page.entries.size(), placeBelow ? below : above);
        if (rows == 0 || screenWidth <= 16) return;
        int first = Math.max(0, page.selected - rows + 1);
        String[] labels = new String[rows];
        int width = 0;
        for (int row = 0; row < rows; row++) {
            int index = first + row;
            String text = ((index + 1) % 10) + ". " + page.entries.get(index);
            labels[row] = font.trimStringToWidth(text, screenWidth - 16);
            width = Math.max(width, font.getStringWidth(labels[row]));
        }
        int left = Math.max(2, Math.min(x, screenWidth - width - 14));
        int top = placeBelow ? y + height + 2 : y - rows * rowHeight - 6;
        int right = left + width + 12;
        Gui.drawRect(left, top, right, top + rows * rowHeight + 4, 0xED171717);
        for (int row = 0; row < rows; row++) {
            int rowY = top + 2 + row * rowHeight;
            boolean selected = first + row == page.selected;
            if (selected) Gui.drawRect(left + 1, rowY, right - 1, rowY + rowHeight, 0xFF3C5146);
            font.drawStringWithShadow(labels[row], left + 6, rowY + 1, selected ? 0xE4F6E8 : 0xE0E0E0);
        }
    }

    private void disable(Throwable failure) {
        unavailable = true;
        screen = null;
        clearPage();
        LogManager.getLogger("CEQoL").warn("Could not display Windows IME candidates", failure);
    }

    private void clearPage() {
        lastField = null;
        candidates = ImeCandidates.EMPTY;
    }
}
