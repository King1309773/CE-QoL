package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class HelpersTest {
    private BaubleRoll plan(int limit) {
        return new BaubleRoll(new HashSet<>(Arrays.asList("violent","hearty")),limit);
    }

    @Test public void currentTargetNeverRolls() {
        BaubleRoll roll=plan(16);
        assertEquals("hit",roll.step("hearty",95,false));
        assertEquals(0,roll.sent);
    }

    @Test public void waitForActualChangeAndStopAtAnyTarget() {
        BaubleRoll roll=plan(3);
        assertEquals("send",roll.step("hard",25,true));
        assertEquals("wait",roll.step("hard",25,true));
        assertEquals("send",roll.step("hard",28,true));
        assertEquals("wait",roll.step("hard",28,false));
        assertEquals("hit",roll.step("violent",28,false));
        assertEquals(2,roll.sent);
    }

    @Test public void unchangedRollNeverRetries() {
        BaubleRoll roll=plan(16);
        assertEquals("send",roll.step("hard",42,true));
        for (int tick=1;tick<60;tick++) assertEquals("wait",roll.step("hard",42,true));
        assertEquals("timeout",roll.step("hard",42,true));
        assertEquals(1,roll.sent);
    }

    @Test public void capAndInvalidCostsStopEarly() {
        BaubleRoll roll=plan(1);
        assertEquals("send",roll.step("none",20,true));
        assertEquals("limit",roll.step("quick",20,true));
        assertEquals("xp",plan(1).step("none",-1,true));
        assertEquals("xp",plan(1).step("quick",80,false));
    }

    @Test public void scrollRespectsEndsAndWheelDirection() {
        assertEquals(0,LongTooltips.move(0,50,120));
        assertEquals(20,LongTooltips.move(0,50,-120));
        assertEquals(50,LongTooltips.move(40,50,-1));
        assertEquals(30,LongTooltips.move(50,50,1));
    }

    @Test public void settingsCopyKeepsGoalsIndependent() {
        ToolSettings t=new ToolSettings();
        t.rollLimit=64;
        ToolSettings copy=t.copy();
        copy.rollTargets.clear();
        assertEquals(3,t.rollTargets.size());
        assertTrue(t.rollTargets.contains("hearty"));
        assertEquals(64,copy.rollLimit);
    }
}
