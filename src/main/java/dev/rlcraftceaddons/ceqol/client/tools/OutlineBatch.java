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
    private final net.minecraft.client.renderer.culling.Frustum view;

    private OutlineBatch(Entity eye, double a, BufferBuilder buffer) {
        this.buffer = buffer;
        x = eye.lastTickPosX + (eye.posX - eye.lastTickPosX) * a;
        y = eye.lastTickPosY + (eye.posY - eye.lastTickPosY) * a;
        z = eye.lastTickPosZ + (eye.posZ - eye.lastTickPosZ) * a;
        view = new net.minecraft.client.renderer.culling.Frustum();
        view.setPosition(x,y,z);
    }

    void box(AxisAlignedBB box, int rgb, float alpha) {
        if (!view.isBoundingBoxInFrustum(box)) return;
        double dx=(box.minX+box.maxX)*.5-x, dz=(box.minZ+box.maxZ)*.5-z;
        if (compact(dx,dz,box.maxX-box.minX,box.maxZ-box.minZ)) {
            // At long range draw the two silhouette edges and the top/bottom in one strip.
            double x1=box.minX-x, x2=box.maxX-x, y1=box.minY-y, y2=box.maxY-y;
            double z1=(dx*dz>=0 ? box.maxZ : box.minZ)-z;
            double z2=(dx*dz>=0 ? box.minZ : box.maxZ)-z;
            vertex(x1,y1,z1,rgb,0);
            vertex(x1,y1,z1,rgb,alpha);
            vertex(x2,y1,z2,rgb,alpha);
            vertex(x2,y2,z2,rgb,alpha);
            vertex(x1,y2,z1,rgb,alpha);
            vertex(x1,y1,z1,rgb,alpha);
            vertex(x1,y1,z1,rgb,0);
            return;
        }
        RenderGlobal.drawBoundingBox(buffer, box.minX-x, box.minY-y, box.minZ-z,
                box.maxX-x, box.maxY-y, box.maxZ-z, (rgb >> 16 & 255) / 255f,
                (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha);
    }

    static boolean compact(double x,double z,double width,double depth) {
        return x*x+z*z >= 64*64 && width<=2 && depth<=2;
    }

    private void vertex(double x,double y,double z,int rgb,float alpha) {
        buffer.pos(x,y,z).color((rgb>>16)&255,(rgb>>8)&255,rgb&255,Math.round(255*alpha)).endVertex();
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
