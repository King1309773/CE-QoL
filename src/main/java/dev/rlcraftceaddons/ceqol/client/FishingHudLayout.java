package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.sdtemperaturehud.client.layout.HudBounds;
import dev.rlcraftceaddons.sdtemperaturehud.client.layout.HudLayoutMath;

/** Existing config coordinates locate the text; the background has three pixels of padding. */
public final class FishingHudLayout {
    private final int x,bottom;
    private final double scale;
    public FishingHudLayout(int x,int bottom) {this(x,bottom,1.0);}
    public FishingHudLayout(int x, int bottom, double scale) {
        this.x = clamp(x,0,4096);
        this.bottom = clamp(bottom,0,4096);
        this.scale = HudLayoutMath.clampScale(scale);
    }
    public int x(){return x;}
    public int bottom(){return bottom;}
    public double scale() {return scale;}
    public FishingHudLayout withScale(double value) {return new FishingHudLayout(x,bottom,value);}
    public HudBounds bounds(int width,int height,int textWidth,int fontHeight) {
        int scaledWidth = scaleSize(textWidth);
        int scaledHeight = scaleSize(fontHeight);
        int textX = clamp(x,4,Math.max(4,width-scaledWidth-4));
        int textY = clamp(height-bottom,4,Math.max(4,height-scaledHeight-4));
        return new HudBounds(textX-3,textY-3,scaledWidth+6,scaledHeight+6);
    }
    public FishingHudLayout moveTo(int outerX,int outerY,int width,int height,int textWidth,int fontHeight) {
        int textX=clamp(outerX+3,4,Math.max(4,width-scaleSize(textWidth)-4));
        int textY=clamp(outerY+3,4,Math.max(4,height-scaleSize(fontHeight)-4));
        return new FishingHudLayout(textX,height-textY,scale);
    }
    public FishingHudLayout moveBy(int dx, int dy, int width, int height, int textWidth, int fontHeight) {
        HudBounds current = bounds(width, height, textWidth, fontHeight);
        FishingHudLayout proposed = moveTo(current.getX() + dx, current.getY() + dy,
            width, height, textWidth, fontHeight);
        HudBounds constrained = proposed.bounds(width, height, textWidth, fontHeight);
        return new FishingHudLayout(
            current.getX() == constrained.getX() ? x : proposed.x,
            current.getY() == constrained.getY() ? bottom : proposed.bottom, scale);
    }
    private int scaleSize(int size) { return Math.max(1, (int)Math.ceil(size * scale)); }
    private static int clamp(int value,int min,int max){return Math.max(min,Math.min(max,value));}
    @Override public boolean equals(Object other) {
        if (!(other instanceof FishingHudLayout)) return false;
        FishingHudLayout layout = (FishingHudLayout) other;
        return x == layout.x && bottom == layout.bottom && Double.compare(scale, layout.scale) == 0;
    }
    @Override public int hashCode(){return 31*(31*x+bottom)+Double.hashCode(scale);}
}
