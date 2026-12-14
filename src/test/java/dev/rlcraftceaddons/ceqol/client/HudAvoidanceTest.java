package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.sdtemperaturehud.client.layout.HudBounds;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.*;

public class HudAvoidanceTest {
    private final HudBounds panel = new HudBounds(10, 10, 10, 10);

    @Test public void touchingDoesNotMoveAPlacedPanel() {
        HudBounds other = new HudBounds(0, 10, 10, 10);
        assertFalse(HudAvoidance.overlaps(panel, other));
        assertSame(panel, HudAvoidance.nearest(panel, Collections.singletonList(other), 40, 40));
        assertSame(other, HudAvoidance.nearest(other, Collections.singletonList(panel), 40, 40));
    }

    @Test public void choosesClosestFreeSideAndPreservesOtherAxis() {
        HudBounds map = new HudBounds(18, 0, 22, 40);
        assertEquals(new HudBounds(5, 10, 10, 10),
                HudAvoidance.nearest(panel, Collections.singletonList(map), 40, 40));
    }

    @Test public void canEscapeTwoOverlappingBlockersDiagonally() {
        assertEquals(new HudBounds(16, 15, 10, 10), HudAvoidance.nearest(panel, Arrays.asList(
                new HudBounds(0, 0, 13, 40), new HudBounds(0, 0, 40, 12)), 40, 40));
    }

    @Test public void usesAnExactFitWhenNoRoomForPadding() {
        assertEquals(new HudBounds(12, 10, 10, 10), HudAvoidance.nearest(panel, Arrays.asList(
                new HudBounds(0, 0, 12, 40), new HudBounds(22, 0, 18, 40)), 40, 40));
    }

    @Test public void fullScreenAndOversizedPanelHaveNoSolution() {
        assertNull(HudAvoidance.nearest(panel, Collections.singletonList(new HudBounds(0, 0, 40, 40)), 40, 40));
        assertNull(HudAvoidance.nearest(panel, Collections.emptyList(), 9, 40));
    }
}
