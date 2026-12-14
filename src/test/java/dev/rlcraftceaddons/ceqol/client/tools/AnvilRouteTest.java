package dev.rlcraftceaddons.ceqol.client.tools;

import org.junit.Test;
import static org.junit.Assert.*;

public class AnvilRouteTest {
    @Test public void prioritizesAffordableStepsAndTracksWork() {
        AnvilRoute pair=AnvilRoute.solve(new int[]{3,1},new int[]{0,2},new int[]{0,4});
        assertEquals(8,pair.cost);
        assertEquals(7,pair.penalty);
        AnvilRoute route=AnvilRoute.solve(new int[]{0,0,0,0},new int[]{0,4,3,1},new int[]{0,4,3,1});
        assertEquals(11,route.total);
        assertEquals(3,route.penalty);
        assertEquals(0,route.expensive);
    }
    @Test public void reportsUnavoidableHighCost() {
        AnvilRoute route=AnvilRoute.solve(new int[]{31,7},new int[]{0,2},new int[]{0,2});
        assertEquals(40,route.total);
        assertEquals(1,route.expensive);
    }
}
