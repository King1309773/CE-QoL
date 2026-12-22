package dev.rlcraftceaddons.ceqol.client;

/** Snap the outer panel edge/centre to screen guides within four scaled pixels. */
public final class HudSnap {
    private HudSnap(){}

    // Match leading edges, centres, trailing edges or a four-pixel gutter.
    static int align(int raw, int size, int screen, int best, int start, int length) {
        for (int target : new int[]{start, start + length/2 - size/2, start + length - size,
                start - size - 4, start + length + 4}) {
            int delta = Math.abs(target - raw);
            if (target >= 0 && target + size <= screen && delta <= 4
                    && (best == -1 || delta < Math.abs(best - raw))) {
                best = target;
                if (delta == 0) break;
            }
        }
        return best;
    }

    static int gap(int start, int size, int other, int length) {
        return Math.max(0, Math.max(other - start - size, start - other - length));
    }

    public static int position(int proposed,int panelSize,int screenSize) {
        return screenTarget(proposed,panelSize,screenSize,proposed);
    }

    static int screenTarget(int proposed,int panelSize,int screenSize,int fallback) {
        int result=fallback,distance=5;
        for(int target:new int[]{4,(screenSize-panelSize)/2,screenSize-panelSize-4}) {
            int delta=Math.abs(target-proposed);
            if(target>=0 && delta<distance){result=target;distance=delta;}
        }
        return result;
    }
}
