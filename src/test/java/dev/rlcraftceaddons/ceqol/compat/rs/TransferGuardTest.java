package dev.rlcraftceaddons.ceqol.compat.rs;

import net.minecraft.item.ItemStack;
import org.junit.Test;
import static org.junit.Assert.*;

public class TransferGuardTest {
    @Test public void slotsAreIndependent() {
        for(int i=0;i<=40;i++) {
            assertEquals(i>=36,TransferGuard.excluded(i,true,false));
            assertEquals(i<9,TransferGuard.excluded(i,false,true));
            assertEquals(i<9 || i>=36,TransferGuard.excluded(i,true,true));
            assertFalse(TransferGuard.excluded(i,false,false));
        }
    }
    @Test public void changingTheRequestedItemInvalidatesConfirmation() {
        net.minecraft.init.Bootstrap.register();
        ItemStack stack=new ItemStack(net.minecraft.init.Items.DIAMOND_PICKAXE);
        ItemStack[][] input={{stack}};
        QualityConfirmation c=new QualityConfirmation(input,0);
        assertTrue(c.matches(input,1));
        stack.setStackDisplayName("another tool");
        assertFalse(c.matches(input,2));
    }

    @Test public void requestExpiresAndRequiresSameRecipeShape() {
        ItemStack[][] input={null,new ItemStack[0]};
        QualityConfirmation c=new QualityConfirmation(input,10L);
        assertTrue(c.matches(input,11L));
        assertFalse(c.matches(input,5000000011L));
        assertFalse(c.matches(new ItemStack[][]{null,null},12L));
        assertFalse(c.matches(new ItemStack[1][],12L));
    }
}
