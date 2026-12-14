package dev.rlcraftceaddons.reforgingquality;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import org.junit.BeforeClass;
import org.junit.Test;

public class ReforgeTargetProtectionTest {
    @BeforeClass
    public static void bootstrap() {
        Bootstrap.register();
    }

    @Test
    public void repeatClickWaitsForMaterialEvenWhenTheQualityDidNotChange() {
        ReforgeTargetProtection protection = new ReforgeTargetProtection();
        ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
        ItemStack material = new ItemStack(Items.IRON_INGOT, 3);
        assertTrue(protection.beginRequest(material));
        assertFalse(protection.beginRequest(material));
        protection.tick(material.copy());
        protection.arm(tool, material);
        assertFalse(protection.isOpen());
        assertTrue(protection.waiting());
        material.shrink(1);
        protection.tick(material);
        assertFalse(protection.waiting());
        protection.arm(tool, material);
        assertTrue(protection.confirm(tool, material));
        assertTrue(protection.beginRequest(material));
        assertFalse(protection.beginRequest(material));
    }

    @Test
    public void slowServerNeverSilentlyReenablesTheButton() {
        ReforgeTargetProtection protection = new ReforgeTargetProtection();
        ItemStack material = new ItemStack(Items.DIAMOND);
        assertFalse(protection.beginRequest(ItemStack.EMPTY));
        assertTrue(protection.beginRequest(material));
        protection.cancel(); // dismissing a prompt cannot cancel an in-flight request
        for (int i = 0; i < 100; i++) protection.tick(material);
        assertTrue(protection.delayed());
        assertFalse(protection.beginRequest(material));
        protection.tick(ItemStack.EMPTY);
        assertFalse(protection.delayed());
        assertFalse(protection.waiting());
    }

    @Test
    public void confirmationCanOnlyBeConsumedOnce() {
        ReforgeTargetProtection protection = new ReforgeTargetProtection();
        ItemStack equipment = new ItemStack(Items.DIAMOND_PICKAXE);
        ItemStack material = new ItemStack(Items.DIAMOND, 2);
        protection.arm(equipment, material);

        assertTrue(protection.isOpen());
        assertTrue(protection.confirm(equipment, material));
        assertFalse(protection.isOpen());
        assertFalse(protection.confirm(equipment, material));
    }

    @Test
    public void staleEquipmentOrMaterialDisarmsConfirmation() {
        ReforgeTargetProtection protection = new ReforgeTargetProtection();
        ItemStack equipment = new ItemStack(Items.DIAMOND_PICKAXE);
        ItemStack material = new ItemStack(Items.DIAMOND, 2);
        protection.arm(equipment, material);
        equipment.setStackDisplayName("Replacement");

        assertFalse(protection.confirm(equipment, material));
        assertFalse(protection.isOpen());

        protection.arm(equipment, material);
        material.shrink(1);
        protection.validate(equipment, material);
        assertFalse(protection.isOpen());
        assertFalse(protection.confirm(equipment, material));
    }
}
