package dev.rlcraftceaddons.ceqol.client.tools;

import java.nio.FloatBuffer;

/** Projects the billboard corners using the same camera and rotation as the text pass.
 * Call in distance order so close labels always win. All coordinates are in NDC. */
final class LabelLayout {
    private final double[] matrix = new double[16];
    private final double[] bounds;
    private int used;
    private double cosY, sinY, upX, upY, upZ;

    LabelLayout(int limit) { bounds = new double[4 * limit]; }

    void begin(FloatBuffer model, FloatBuffer projection, float yaw, float pitch) {
        used = 0;
        for (int col = 0; col < 16; col += 4) {
            for (int row = 0; row < 4; row++) {
                double v = 0;
                for (int k = 0; k < 4; k++) v += projection.get(row + k * 4) * model.get(col + k);
                matrix[col + row] = v;
            }
        }
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        cosY = Math.cos(y);
        sinY = Math.sin(y);
        upX = sinY * Math.sin(p);
        upY = Math.cos(p);
        upZ = cosY * Math.sin(p);
    }

    // Reject off-camera anchors before building localized strings or reserving a slot.
    boolean onScreen(double x, double y, double z) {
        double w=dot(3,x,y,z);
        return w>0 && Math.abs(dot(0,x,y,z))<=w && Math.abs(dot(1,x,y,z))<=w
                && Math.abs(dot(2,x,y,z))<=w;
    }

    boolean accept(double x, double y, double z, float scale, int width, int height) {
        double left = 1, right = -1, bottom = 1, top = -1;
        // Include one pixel for the shadow and a small gap around each name.
        for (int i = 0; i < 4; i++) {
            double h = ((i & 1) == 0 ? -1 : 1) * (width * .5 + 1.5) * scale;
            double v = ((i & 2) == 0 ? 10 - height - 1.5 : 11.5) * scale;
            double a = x + h * cosY + v * upX, b = y + v * upY, c = z - h * sinY + v * upZ;
            double w = dot(3, a, b, c);
            if (w <= 0) return false;
            double u = dot(0, a, b, c) / w, t = dot(1, a, b, c) / w;
            left = Math.min(left, u);
            right = Math.max(right, u);
            bottom = Math.min(bottom, t);
            top = Math.max(top, t);
        }
        if (left >= 1 || right <= -1 || bottom >= 1 || top <= -1 || used == bounds.length) return false;
        for (int j = 0; j < used; j += 4) {
            if (left < bounds[j+1] && right > bounds[j] && bottom < bounds[j+3] && top > bounds[j+2])
                return false;
        }
        bounds[used++] = left;
        bounds[used++] = right;
        bounds[used++] = bottom;
        bounds[used++] = top;
        return true;
    }

    private double dot(int row, double x, double y, double z) {
        return matrix[row]*x + matrix[row+4]*y + matrix[row+8]*z + matrix[row+12];
    }
}
