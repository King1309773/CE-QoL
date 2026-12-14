package dev.rlcraftceaddons.sdtemperaturehud.client;

import com.charles445.simpledifficulty.api.SDEnchantments;
import com.charles445.simpledifficulty.api.config.json.JsonTemperatureIdentity;
import com.charles445.simpledifficulty.api.config.JsonConfig;
import com.charles445.simpledifficulty.api.temperature.ITemperatureUtil;
import com.charles445.simpledifficulty.api.temperature.TemperatureUtil;
import com.charles445.simpledifficulty.config.ModConfig;
import com.charles445.simpledifficulty.util.internal.TemperatureUtilInternal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.math.BigDecimal;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class ItemTemperatureTooltipTest {
    @BeforeClass
    public static void bootstrap() {
        Bootstrap.register();
    }

    @Test
    public void comparesDifferentLiningsOnTheSameArmor() {
        ITemperatureUtil previous = TemperatureUtil.internal;
        TemperatureUtil.internal = new TemperatureUtilInternal();
        try {
            ItemStack chilled = new ItemStack(Items.IRON_HELMET);
            ItemStack warmed = new ItemStack(Items.IRON_HELMET);
            TemperatureUtil.setArmorTemperatureTag(chilled, -0.1F);
            TemperatureUtil.setArmorTemperatureTag(warmed, 0.2F);
            NBTTagCompound before = warmed.getTagCompound().copy();
            assertEquals(0, new BigDecimal("0.3").compareTo(ItemTemperatureTooltip.armorDifference(warmed, chilled)));
            assertEquals(before, warmed.getTagCompound());
            TemperatureUtil.setArmorTemperatureTag(chilled, Float.NaN);
            assertEquals(0, new BigDecimal("0.2").compareTo(ItemTemperatureTooltip.armorDifference(warmed, chilled)));
        } finally {
            TemperatureUtil.internal = previous;
        }
    }

    @Test
    public void usesConfiguredEnchantmentMagnitudeAndChillingTakesPrecedence() {
        boolean registered = ModConfig.server.miscellaneous.registerEnchantments;
        int amount = ModConfig.server.temperature.enchantmentTemperature;
        Enchantment heating = SDEnchantments.heating;
        Enchantment chilling = SDEnchantments.chilling;
        try {
            ModConfig.server.miscellaneous.registerEnchantments = true;
            ModConfig.server.temperature.enchantmentTemperature = 3;
            SDEnchantments.heating = Enchantments.FIRE_PROTECTION;
            SDEnchantments.chilling = Enchantments.AQUA_AFFINITY;
            ItemStack warm = new ItemStack(Items.IRON_HELMET);
            ItemStack cold = new ItemStack(Items.IRON_HELMET);
            warm.addEnchantment(SDEnchantments.heating, 3);
            cold.addEnchantment(SDEnchantments.heating, 1);
            cold.addEnchantment(SDEnchantments.chilling, 1);
            assertEquals(0, new BigDecimal("6").compareTo(ItemTemperatureTooltip.armorDifference(warm, cold)));
            ModConfig.server.miscellaneous.registerEnchantments = false;
            assertEquals(0, ItemTemperatureTooltip.armorDifference(warm, cold).signum());
            ModConfig.server.miscellaneous.registerEnchantments = true;
            SDEnchantments.chilling = null;
            assertEquals(0, ItemTemperatureTooltip.armorDifference(warm, cold).signum());
        } finally {
            ModConfig.server.miscellaneous.registerEnchantments = registered;
            ModConfig.server.temperature.enchantmentTemperature = amount;
            SDEnchantments.heating = heating;
            SDEnchantments.chilling = chilling;
        }
    }

    @Test public void comparesBaseValuesIncludingReplacementWithZero() {
        String head = "minecraft:iron_helmet";
        String cold = "minecraft:diamond_helmet";
        List<JsonTemperatureIdentity> previousHead = JsonConfig.armorTemperatures.put(head,
                Collections.singletonList(new JsonTemperatureIdentity(2, -1)));
        List<JsonTemperatureIdentity> previousCold = JsonConfig.armorTemperatures.put(cold,
                Collections.singletonList(new JsonTemperatureIdentity(-2, -1)));
        try {
            ItemStack worn = new ItemStack(Items.IRON_HELMET);
            assertEquals(0, new BigDecimal("-4").compareTo(ItemTemperatureTooltip.armorDifference(
                    new ItemStack(Items.DIAMOND_HELMET), worn)));
            assertEquals(0, new BigDecimal("-2").compareTo(ItemTemperatureTooltip.armorDifference(
                    new ItemStack(Items.GOLDEN_HELMET), worn)));
            assertEquals(0, ItemTemperatureTooltip.armorDifference(worn, worn).signum());
        } finally {
            if (previousHead == null) JsonConfig.armorTemperatures.remove(head);
            else JsonConfig.armorTemperatures.put(head, previousHead);
            if (previousCold == null) JsonConfig.armorTemperatures.remove(cold);
            else JsonConfig.armorTemperatures.put(cold, previousCold);
        }
    }

    @Test
    public void keepsFirstMatchingRuleIncludingZeroOverrides() {
        Item item = new Item().setHasSubtypes(true);
        JsonTemperatureIdentity first = new JsonTemperatureIdentity(0, 2);
        JsonTemperatureIdentity wildcard = new JsonTemperatureIdentity(2, -1);
        assertEquals(0, ItemTemperatureTooltip.temperatureFor(new ItemStack(item, 1, 2),
                Arrays.asList(first, wildcard)), 0);
        assertEquals(2, ItemTemperatureTooltip.temperatureFor(new ItemStack(item, 1, 3),
                Arrays.asList(first, wildcard)), 0);
    }

    @Test
    public void matchesNbtWithoutChangingExistingTags() {
        ItemStack stack = new ItemStack(new Item());
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("lining", "ice");
        tag.setInteger("custom", 1);
        stack.setTagCompound(tag);
        NBTTagCompound original = tag.copy();
        assertEquals(-0.25F, ItemTemperatureTooltip.temperatureFor(stack, Arrays.asList(
                new JsonTemperatureIdentity(2, -1, "{lining:\"wool\"}"),
                new JsonTemperatureIdentity(-0.25F, -1, "{lining:\"ice\"}"))), 0);
        assertEquals(original, stack.getTagCompound());
    }

    @Test
    public void omitsUnavailableAndNonFiniteValues() {
        ItemStack stack = new ItemStack(new Item());
        assertEquals(0, ItemTemperatureTooltip.temperatureFor(stack, null), 0);
        assertEquals(0, ItemTemperatureTooltip.temperatureFor(stack,
                Collections.singletonList(new JsonTemperatureIdentity(Float.NaN, -1))), 0);
    }
}
