package dev.rlcraftceaddons.reforgingquality;

import java.util.BitSet;
import org.junit.Test;
import static org.junit.Assert.*;

public class ReforgeProbabilityTest {
    @Test public void combinesExclusiveOutcomesBeforeApplyingRepeatedRolls() {
        BitSet targets = new BitSet();
        targets.set(0);
        targets.set(2);
        double combined = ReforgeProbability.combined(new double[]{0.20, 0.70, 0.10}, targets);
        assertEquals(0.30, combined, 1e-12);
        assertEquals(0.657, ReforgeProbability.withinRolls(combined, 3), 1e-12);
    }

    @Test public void unknownWeightsStayUnknownAndOnlyACompleteKnownPoolIsGuaranteed() {
        BitSet targets = new BitSet();
        targets.set(0, 3);
        assertTrue(Double.isNaN(ReforgeProbability.combined(new double[]{0.1, Double.NaN, 0.9}, targets)));
        assertEquals(1, ReforgeProbability.combined(new double[]{0.1, 0.2, 0.7}, targets), 0);
        targets.clear(0);
        assertTrue(ReforgeProbability.withinRolls(
                ReforgeProbability.combined(new double[]{0.1, 0.2, 0.7}, targets), Integer.MAX_VALUE) < 1);
    }
}
