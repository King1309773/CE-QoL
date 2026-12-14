package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.function.Consumer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import org.lwjgl.opengl.GL11;

final class OutlineBatch {
    final double x, y, z;
    private final BufferBuilder buffer;

    private OutlineBatch(Entity eye, double a, BufferBuilder buffer) {
        this.buffer = buffer;
        x = eye.lastTickPosX + (eye.posX - eye.lastTickPosX) * a;
        y = eye.lastTickPosY + (eye.posY - eye.lastTickPosY) * a;
        z = eye.lastTickPosZ + (eye.posZ - eye.lastTickPosZ) * a;
    }

    void box(AxisAlignedBB box, int rgb, float alpha) {
        RenderGlobal.drawBoundingBox(buffer, box.minX-x, box.minY-y, box.minZ-z,
                box.maxX-x, box.maxY-y, box.maxZ-z, (rgb >> 16 & 255) / 255f,
                (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha);
    }

    static void draw(Entity eye, float partial, Consumer<OutlineBatch> emit) {
        // Pair raw GL changes with a complete restore, leaving GlStateManager's cache untouched.
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_LINE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glLineWidth(2f);
            Tessellator tess = Tessellator.getInstance();
            BufferBuilder buffer = tess.getBuffer();
            buffer.begin(GL11.GL_LINE_STRIP, DefaultVertexFormats.POSITION_COLOR);
            emit.accept(new OutlineBatch(eye, partial, buffer));
            tess.draw();
        } finally {
            GL11.glPopAttrib();
        }
    }
}
