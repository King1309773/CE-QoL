package dev.rlcraftceaddons.ceqol.compat.drops;

import java.util.Collections;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class LycanitesDropRestrictionTest {
    @Test
    public void comparesBothIndicesEvenIfTheColorAppearsOnMoreThanOneSubspecies() {
        LycanitesNativeDrops.DropRestriction restriction =
                new LycanitesNativeDrops.DropRestriction(2, 1, "boss", Collections.singletonList("scarlet"));

        assertTrue(restriction.matches(2, 1));
        assertFalse(restriction.matches(1, 1));
        assertFalse(restriction.matches(2, 2));
    }

    @Test
    public void distinguishesTheNormalVariantFromAnUnrestrictedVariant() {
        LycanitesNativeDrops.DropRestriction normal =
                new LycanitesNativeDrops.DropRestriction(-1, 0, null, Collections.singletonList(""));

        assertTrue(normal.matches(0, 0));
        assertTrue(normal.matches(2, 0));
        assertFalse(normal.matches(0, 1));
        assertTrue(LycanitesNativeDrops.DropRestriction.ANY.matches(2, 1));
    }
}
