package dev.rlcraftceaddons.ceqol.client;

import org.junit.Test;
import static org.junit.Assert.*;

public class HudAlignTest {
    @Test public void matchesEdgeCentreAndGutterWithinFourPixels() {
        assertEquals(80,HudSnap.align(77,20,320,-1,80,64));
        assertEquals(102,HudSnap.align(106,20,320,-1,80,64));
        assertEquals(124,HudSnap.align(125,20,320,-1,80,64));
        assertEquals(148,HudSnap.align(150,20,320,-1,80,64));
        assertEquals(-1,HudSnap.align(153,20,320,-1,80,64));
        assertEquals(80,HudSnap.align(80,20,320,80,82,64));
        assertEquals(-1,HudSnap.align(148,20,160,-1,80,64));
    }
    @Test public void gapIsSymmetricAndNeverNegative() {
        assertEquals(4,HudSnap.gap(0,8,12,20));
        assertEquals(4,HudSnap.gap(12,20,0,8));
        assertEquals(0,HudSnap.gap(0,20,10,12));
    }
}
