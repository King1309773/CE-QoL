package dev.rlcraftceaddons.ceqol.client.tools;

import org.junit.Test;
import static org.junit.Assert.*;

public class OutlineDistanceTest {
    @Test public void onlySmallDistantBoxesUseSilhouettes() {
        assertFalse(OutlineBatch.compact(63.99, 0, 1, 1));
        assertTrue(OutlineBatch.compact(0, -64, 2, 2));
        assertTrue(OutlineBatch.compact(-48, 48, 1, 1));
        assertFalse(OutlineBatch.compact(80, 0, 2.1, 1));
        assertFalse(OutlineBatch.compact(80, 0, 1, 2.1));
    }
}
