package dev.rlcraftceaddons.ceqol.client.tools;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;

/** Reuse the label projection. Keep directions in clip space until the scaled HUD is drawn. */
final class DropArrows {
    private static final int MAX=6;
    private final double[] x=new double[MAX], y=new double[MAX];
    private final int[] colors=new int[MAX];
    int size;

    void clear() { size=0; }
    void offer(LabelLayout layout,double dx,double dy,double dz,int color) {
        if(size>=MAX || layout.onScreen(dx,dy,dz)) return;
        double u=layout.dot(0,dx,dy,dz), v=-layout.dot(1,dx,dy,dz);
        // Do not divide by negative w: that would mirror targets behind the camera.
        double length=Math.max(Math.abs(u),Math.abs(v));
        if(!Double.isFinite(length)) return;
        if(length<1e-6) { u=0;v=1; }
        else { u/=length;v/=length; }
        for(int i=0;i<size;i++) if(Math.abs(x[i]-u)<.16 && Math.abs(y[i]-v)<.16) return;
        x[size]=u; y[size]=v; colors[size++]=color;
    }
    double horizontal(int index) { return x[index]; }
    double vertical(int index) { return y[index]; }

    void draw(ScaledResolution screen) {
        if(size==0) return;
        int cx=screen.getScaledWidth()/2, cy=screen.getScaledHeight()/2;
        Tessellator batch=Tessellator.getInstance();
        BufferBuilder buffer=batch.getBuffer();
        GlStateManager.disableTexture2D();
        try {
            buffer.begin(GL11.GL_TRIANGLES,DefaultVertexFormats.POSITION_COLOR);
            for(int i=0;i<size;i++) {
                double px=cx+x[i]*(cx-12), py=cy+y[i]*(cy-12);
                double dx=x[i]*cx, dy=y[i]*cy, length=Math.hypot(dx,dy);
                if(length<1) continue;
                triangle(buffer,px,py,dx/length,dy/length,7,0x111111);
                triangle(buffer,px,py,dx/length,dy/length,5,colors[i]);
            }
            batch.draw();
        } finally {
            GlStateManager.enableTexture2D();
            GlStateManager.color(1,1,1,1);
        }
    }
    private static void triangle(BufferBuilder b,double x,double y,double dx,double dy,int size,int color) {
        int r=color>>16&255, g=color>>8&255, blue=color&255;
        double baseX=x-dx*size*.65, baseY=y-dy*size*.65;
        b.pos(x+dx*size,y+dy*size,0).color(r,g,blue,255).endVertex();
        b.pos(baseX+dy*size*.8,baseY-dx*size*.8,0).color(r,g,blue,255).endVertex();
        b.pos(baseX-dy*size*.8,baseY+dx*size*.8,0).color(r,g,blue,255).endVertex();
    }
}
