package dev.rlcraftceaddons.ceqol.client.tools;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.Test;
import static org.junit.Assert.*;

public class Protection172Test {
    @Test public void sameBaublePermitsOnlyCostAndRoll() {
        NBTTagCompound old=new NBTTagCompound();
        old.setInteger("reforgeCost",1);
        old.setString("baubleModifier","hearty");
        old.setString("serial","unique");
        NBTTagCompound result=old.copy();
        result.setInteger("reforgeCost",23);
        assertTrue(LockActions.sameBauble(old,result));
        result.setString("baubleModifier","violent");
        assertTrue(LockActions.sameBauble(old,result));
        assertEquals("hearty",old.getString("baubleModifier"));
        assertEquals(23,result.getInteger("reforgeCost"));
        result.setString("serial","other");
        assertFalse(LockActions.sameBauble(old,result));
        assertFalse(LockActions.sameBauble(old,null));
        assertFalse(LockActions.sameBauble(new NBTTagCompound(),new NBTTagCompound()));
    }

    @Test public void localHealthUsesItsOwnMaximumAndCurrentThreshold() {
        ToolSettings settings=new ToolSettings();
        assertFalse(CameraGuard.low(19,20,settings));
        assertTrue(VitalParts.critical(3,10,settings));
        assertTrue(VitalParts.critical(0,8,settings));
        assertFalse(VitalParts.critical(3.01f,10,settings));
        assertFalse(VitalParts.critical(0,0,settings));
        settings.healthThreshold=20;
        assertFalse(VitalParts.critical(3,10,settings));
        settings.blockLowHealth=false;
        assertFalse(VitalParts.critical(0,10,settings));
    }
}
