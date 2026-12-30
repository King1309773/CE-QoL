package dev.rlcraftceaddons.ceqol.config;
import java.io.IOException;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static dev.rlcraftceaddons.ceqol.config.PierceSettings.Option.*;

public class PierceSettingsTest {
    @Test public void scaleBeforeCapAndPreserveBlockedHits() {
        PierceSettings s=new PierceSettings();
        assertTrue(s.on(PLAYERS) && s.on(RESIST) && s.on(ENCHANT));
        assertEquals(3,s.amount(12,10),1e-6);
        assertEquals(0,s.amount(0,10),0);
        assertEquals(2,s.with(MULTIPLIER,25).amount(8,10),1e-6);
        assertEquals(8,s.with(MULTIPLIER,25).with(SCALE,0).with(LIMIT,0).amount(8,10),0);
        assertEquals(0,s.with(CAP,0).amount(8,10),0);
        assertEquals(0,s.with(MULTIPLIER,0).amount(8,10),0);
    }
    @Test public void validatePercentagesAndFlags() throws IOException {
        PierceSettings s=new PierceSettings();
        Map<String,String> map=new HashMap<>();
        s.encode(map);
        assertEquals(s,PierceSettings.decode(map));
        for (String value:new String[]{"-1","101","30.0","false","",null}) {
            map.put(CAP.field(),value);
            try { PierceSettings.decode(map); fail(); } catch (IOException expected) {}
        }
    }
}
