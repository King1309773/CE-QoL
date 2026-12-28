package dev.rlcraftceaddons.ceqol.compat.champions;

import net.minecraft.entity.ai.attributes.*;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;
import static org.junit.Assert.*;

public class InControlStatsTest {
    private final IAttributeInstance attr = new AttributeMap()
            .registerAttribute(new RangedAttribute(null, "test", 20, 0, 10000));
    private final NBTTagCompound rules = new NBTTagCompound();

    @Test public void refreshUsesCurrentLevelAndDoesNotDuplicateOnJoin() {
        InControlStats.remember(rules, true, true, 1, 10);
        InControlStats.remember(rules, true, true, 1, 10);
        InControlStats.remember(rules, false, true, 1, 3);
        for (int base : new int[]{20, 200, 200, 132, 2112}) {
            attr.setBaseValue(base);
            InControlStats.apply(attr, rules.copy(), true);
            assertEquals(base + 10, attr.getBaseValue(), 0);
        }
        attr.setBaseValue(16.4);
        InControlStats.apply(attr, rules.copy(), false);
        assertEquals(19.4, attr.getBaseValue(), 1e-6);
    }

    @Test public void useAppliedRulesOnlyAndRespectBothStages() {
        InControlStats.apply(attr, rules, true);
        assertEquals(20, attr.getBaseValue(), 0);
        InControlStats.remember(rules, false, false, 2, 5);
        InControlStats.remember(rules, false, true, .5f, 1);
        InControlStats.apply(attr, rules, true);
        assertEquals(20, attr.getBaseValue(), 0);
        InControlStats.apply(attr, rules, false);
        assertEquals(23.5, attr.getBaseValue(), 0);
        InControlStats.remember(rules, true, true, Float.NaN, 0);
        InControlStats.apply(attr, rules, true);
        assertEquals(23.5, attr.getBaseValue(), 0);
    }
}
