package dev.rlcraftceaddons.ceqol.client.tools;

import org.junit.Test;
import static org.junit.Assert.*;

public class CameraGuardTest {
    private final ToolSettings options = new ToolSettings();

    @Test public void thresholdCanBeChangedOrDisabled() {
        options.healthThreshold = 50;
        assertTrue(CameraGuard.low(20,40,options));
        assertFalse(CameraGuard.low(20.1f,40,options));
        options.blockLowHealth = false;
        assertFalse(CameraGuard.low(1,40,options));
    }

    @Test public void shieldAndDamageAreIndependentAndDisabledEventsAreConsumed() {
        CameraGuard g = new CameraGuard();
        g.record(16,4,0);
        options.returnOnAbsorption = false;
        assertNull(g.check(16,3,10,options));
        assertEquals(CameraGuard.Reason.DAMAGE,g.check(15,2,9,options));
        options.returnOnDamage = false;
        assertNull(g.check(14,2,8,options));
        options.returnOnAbsorption = true;
        assertNull(g.check(14,2,7,options));
        options.guardMessages = false;
        assertEquals(CameraGuard.Reason.ABSORPTION,g.check(14,1,6,options));
        assertNull(g.check(14,1,10,options));
    }

    @Test public void thresholdScalesWithMaxHealth() {
        assertTrue(CameraGuard.low(6,20,options));
        assertTrue(CameraGuard.low(12,40,options));
        assertFalse(CameraGuard.low(12.1f,40,options));
    }

    @Test public void healingAndExistingHurtAnimationDoNotTriggerReturn() {
        CameraGuard g = new CameraGuard();
        g.record(14,0,8);
        assertNull(g.check(16,2,7,options));
        assertNotNull(g.check(15,2,6,options));
        assertNotNull(g.check(15,1,5,options));
        assertNotNull(g.check(15,1,10,options));
        g.record(12,0,0);
        assertNull(g.check(12,0,0,options));
    }
}
