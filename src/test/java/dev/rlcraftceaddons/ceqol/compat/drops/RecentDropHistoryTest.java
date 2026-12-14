package dev.rlcraftceaddons.ceqol.compat.drops;

import java.util.Arrays;
import java.util.List;
import net.minecraft.util.ResourceLocation;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class RecentDropHistoryTest {
    private static final ResourceLocation DAWON = new ResourceLocation("lycanitesmobs", "dawon");

    @Test
    public void keepsSpeciesAndVariantsDistinctAndMovesDuplicatesToTheFront() {
        RecentDropHistory history = new RecentDropHistory();
        RecentDropHistory.Entry scarlet = new RecentDropHistory.Entry(DAWON, 0, 1);
        RecentDropHistory.Entry azure = new RecentDropHistory.Entry(DAWON, 0, 2);
        RecentDropHistory.Entry species = new RecentDropHistory.Entry(DAWON);
        RecentDropHistory.Entry normal = new RecentDropHistory.Entry(DAWON, 0, 0);

        history.record(scarlet);
        history.record(azure);
        history.record(species);
        history.record(normal);
        history.record(new RecentDropHistory.Entry(DAWON, 0, 1));

        assertEquals(Arrays.asList(scarlet, normal, species, azure), history.snapshot());
        assertTrue(normal.isVariant());
        assertFalse(species.isVariant());
    }

    @Test
    public void keepsTwelveEntriesAndReturnsAnIndependentSnapshot() {
        RecentDropHistory history = new RecentDropHistory();
        RecentDropHistory.Entry first = new RecentDropHistory.Entry(DAWON);
        history.record(first);
        List<RecentDropHistory.Entry> before = history.snapshot();
        for (int i = 0; i < 13; i++) history.record(new RecentDropHistory.Entry(DAWON, 0, i));

        assertEquals(12, history.snapshot().size());
        assertEquals(new RecentDropHistory.Entry(DAWON, 0, 12), history.snapshot().get(0));
        assertFalse(history.snapshot().contains(first));
        assertEquals(Arrays.asList(first), before);
    }
}
