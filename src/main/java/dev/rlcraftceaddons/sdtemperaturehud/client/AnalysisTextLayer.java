package dev.rlcraftceaddons.sdtemperaturehud.client;

import java.nio.FloatBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/** One screen-resolution text layer, owned only by the live temperature HUD. */
final class AnalysisTextLayer {
    private static final int FRAMEBUFFER_BINDING = 0x8CA6;
    private Framebuffer buffer;
    private Object content;
    private int factor, screenWidth, screenHeight;
    private boolean disabled;
    private double left, top, right, bottom;

    boolean draw(Minecraft mc, TemperatureHudRenderer.AnalysisPanel panel, int guiScale,
                 double x, double y, double scale, Runnable paint) {
        if (disabled || !OpenGlHelper.isFramebufferEnabled() || mc.entityRenderer.isShaderActive()) return false;
        if (content != panel || factor != guiScale || screenWidth != mc.displayWidth || screenHeight != mc.displayHeight) {
            double pixels = scale * guiScale;
            int width = (int)Math.ceil(panel.getWidth() * pixels) + 2;
            int height = (int)Math.ceil(panel.getHeight() * pixels) + 2;
            if (!fits(width, height) || GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)
                    || GL11.glGetInteger(FRAMEBUFFER_BINDING) != mc.getFramebuffer().framebufferObject) {
                return false;
            }
            // Preserve the original projection, including the fractional origin used by SmoothFont.
            int px = (int)Math.floor(x * guiScale) - 1;
            int py = (int)Math.floor(y * guiScale) - 1;
            if (!rebuild(mc, px, py, width, height, paint)) return false;
            left = (px - x * guiScale) / pixels;
            top = (py - y * guiScale) / pixels;
            right = left + width / pixels;
            bottom = top + height / pixels;
            content = panel;
            factor = guiScale;
            screenWidth = mc.displayWidth;
            screenHeight = mc.displayHeight;
        }
        // The transparent layer already contains premultiplied text and shadows.
        GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.color(1, 1, 1, 1);
        buffer.bindFramebufferTexture();
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder vertices = tessellator.getBuffer();
        vertices.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        vertices.pos(left, bottom, 0).tex(0, 0).endVertex();
        vertices.pos(right, bottom, 0).tex(1, 0).endVertex();
        vertices.pos(right, top, 0).tex(1, 1).endVertex();
        vertices.pos(left, top, 0).tex(0, 1).endVertex();
        tessellator.draw();
        return true;
    }

    static boolean fits(int width, int height) {
        return width > 2 && height > 2 && width <= 2048 && height <= 2048 && width * height <= 1024 * 1024;
    }

    private boolean rebuild(Minecraft mc, int x, int y, int width, int height, Runnable paint) {
        FloatBuffer clear = BufferUtils.createFloatBuffer(16);
        GL11.glGetFloat(GL11.GL_COLOR_CLEAR_VALUE, clear);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        content = null;
        try {
            if (buffer == null) buffer = new Framebuffer(width, height, false);
            else if (buffer.framebufferWidth != width || buffer.framebufferHeight != height) {
                buffer.createBindFramebuffer(width, height);
            }
            buffer.setFramebufferColor(0, 0, 0, 0);
            buffer.framebufferClear();
            buffer.bindFramebuffer(false);
            GlStateManager.viewport(-x, y + height - mc.displayHeight, mc.displayWidth, mc.displayHeight);
            GlStateManager.disableDepth();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            paint.run();
            return true;
        } catch (RuntimeException | LinkageError error) {
            disabled = true;
            LogManager.getLogger("CE QoL").warn("Using ordinary temperature text rendering", error);
            return false;
        } finally {
            mc.getFramebuffer().bindFramebuffer(true);
            GlStateManager.bindTexture(texture);
            GlStateManager.clearColor(clear.get(0), clear.get(1), clear.get(2), clear.get(3));
            if (depth) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        }
    }

    void release() {
        content = null;
        if (buffer == null || !OpenGlHelper.isFramebufferEnabled()) return;
        int previous = GL11.glGetInteger(FRAMEBUFFER_BINDING);
        buffer.deleteFramebuffer();
        buffer = null;
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previous);
    }
}
