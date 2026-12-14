package dev.rlcraftceaddons.sdtemperaturehud.client;

import dev.rlcraftceaddons.sdtemperaturehud.temperature.TemperatureSnapshot;
import org.junit.Test;
import static org.junit.Assert.*;

public class CompactVisibilityTest {
    @Test public void includesBothCautionAndDangerEvenWithoutAnalysisData() {
        for (int body : new int[]{2, 5, 20, 23}) {
            assertTrue(HudVisibility.showCompact(TemperatureSnapshot.bodyOnly(body), true));
        }
        for (int body : new int[]{6, 11, 19}) {
            assertFalse(HudVisibility.showCompact(TemperatureSnapshot.bodyOnly(body), true));
        }
        assertFalse(HudVisibility.showCompact(TemperatureSnapshot.unavailable(), true));
    }

    @Test public void defaultKeepsNormalAndUnavailableVisible() {
        assertTrue(HudVisibility.showCompact(TemperatureSnapshot.bodyOnly(11), false));
        assertTrue(HudVisibility.showCompact(TemperatureSnapshot.unavailable(), false));
    }
}
