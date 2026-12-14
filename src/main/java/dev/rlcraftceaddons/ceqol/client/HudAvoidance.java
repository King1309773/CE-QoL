package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.sdtemperaturehud.client.layout.HudBounds;
import java.util.List;

/** Editor only. The nearest free origin lies on a blocker edge or the original axis. */
final class HudAvoidance {
    private static final int GAP = 3;
    private HudAvoidance() {}

    static boolean overlaps(HudBounds a, HudBounds b) {
        return a.getX() < b.getX() + b.getWidth() && b.getX() < a.getX() + a.getWidth()
                && a.getY() < b.getY() + b.getHeight() && b.getY() < a.getY() + a.getHeight();
    }

    static HudBounds nearest(HudBounds box, List<HudBounds> blocked, int width, int height) {
        if (box.getX() >= 0 && box.getY() >= 0 && box.getX() + box.getWidth() <= width
                && box.getY() + box.getHeight() <= height && clear(box, blocked, 0)) return box;
        HudBounds spaced = find(box, blocked, width, height, GAP);
        return spaced != null ? spaced : find(box, blocked, width, height, 0);
    }

    private static boolean clear(HudBounds box, List<HudBounds> blocked, int gap) {
        HudBounds padded = gap == 0 ? box : new HudBounds(box.getX() - gap, box.getY() - gap,
                box.getWidth() + 2 * gap, box.getHeight() + 2 * gap);
        for (HudBounds b : blocked) if (overlaps(padded, b)) return false;
        return true;
    }

    private static HudBounds find(HudBounds box, List<HudBounds> blocked, int width, int height, int gap) {
        int w = box.getWidth(), h = box.getHeight();
        int maxX = width - w - 1, maxY = height - h - 1;
        if (maxX < 1 || maxY < 1) return null;
        int[] xs = new int[3 + blocked.size() * 2], ys = new int[xs.length];
        xs[0] = box.getX(); ys[0] = box.getY();
        xs[1] = ys[1] = 1;
        xs[2] = maxX; ys[2] = maxY;
        int i = 3;
        for (HudBounds b : blocked) {
            xs[i] = b.getX() - w - gap;
            ys[i++] = b.getY() - h - gap;
            xs[i] = b.getX() + b.getWidth() + gap;
            ys[i++] = b.getY() + b.getHeight() + gap;
        }
        long best = Long.MAX_VALUE;
        HudBounds result = null;
        for (int x : xs) {
            if (x < 1 || x > maxX) continue;
            for (int y : ys) {
                if (y < 1 || y > maxY) continue;
                long dx = x - box.getX(), dy = y - box.getY();
                long distance = dx * dx + dy * dy;
                if (distance >= best) continue;
                HudBounds candidate = new HudBounds(x, y, w, h);
                if (clear(candidate, blocked, gap)) {
                    result = candidate;
                    best = distance;
                    if (distance == 0) return result;
                }
            }
        }
        return result;
    }
}
