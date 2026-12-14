package dev.rlcraftceaddons.sdtemperaturehud.client;

import com.charles445.simpledifficulty.api.SDEnchantments;
import com.charles445.simpledifficulty.api.config.JsonConfig;
import com.charles445.simpledifficulty.api.config.QuickConfig;
import com.charles445.simpledifficulty.api.config.json.JsonTemperatureIdentity;
import com.charles445.simpledifficulty.api.temperature.TemperatureUtil;
import com.charles445.simpledifficulty.config.ModConfig;
import dev.rlcraftceaddons.ceqol.config.Feature;
import java.math.BigDecimal;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class ItemTemperatureTooltip {
    @SubscribeEvent
    public void onTooltip(ItemTooltipEvent event) {
        if (Feature.TEMPERATURE_ITEM_TOOLTIP.enabled()
                && QuickConfig.isTemperatureEnabled()
                && Minecraft.getMinecraft().isCallingFromMinecraftThread() && GuiScreen.isShiftKeyDown()) {
            appendDetails(event.getItemStack(), event.getToolTip());
            EntityPlayer player = event.getEntityPlayer();
            if (player == null) player = Minecraft.getMinecraft().player;
            ItemStack stack = event.getItemStack();
            if (player != null && !stack.isEmpty()) {
                EntityEquipmentSlot slot = EntityLiving.getSlotForItemStack(stack);
                if (slot.getSlotType() == EntityEquipmentSlot.Type.ARMOR) {
                    appendArmorComparison(stack, player.getItemStackFromSlot(slot), event.getToolTip());
                }
            }
        }
    }

    static void appendDetails(ItemStack stack, List<String> tooltip) {
        if (stack.isEmpty()) return;
        ResourceLocation id = stack.getItem().getRegistryName();
        if (id == null) return;
        String key = id.toString();
        // SimpleDifficulty already displays the separate armor NBT adjustment.
        appendTemperature(tooltip, "sdtemperaturehud.tooltip.worn",
                wornTemperature(stack));
        appendTemperature(tooltip, "sdtemperaturehud.tooltip.held",
                temperatureFor(stack, JsonConfig.heldItemTemperatures.get(key)));
    }

    static void appendArmorComparison(ItemStack candidate, ItemStack worn, List<String> tooltip) {
        appendTemperature(tooltip, "sdtemperaturehud.tooltip.replacement", armorDifference(candidate, worn));
    }

    static BigDecimal armorDifference(ItemStack candidate, ItemStack worn) {
        return armorTemperature(candidate).subtract(armorTemperature(worn));
    }

    private static BigDecimal armorTemperature(ItemStack stack) {
        if (stack.isEmpty()) return BigDecimal.ZERO;
        BigDecimal total = decimal(wornTemperature(stack)).add(BigDecimal.valueOf(enchantmentTemperature(stack)));
        float lining = TemperatureUtil.internal == null ? 0 : TemperatureUtil.getArmorTemperatureTag(stack);
        return Float.isFinite(lining) && lining != 0 ? total.add(decimal(lining)) : total;
    }

    private static int enchantmentTemperature(ItemStack stack) {
        if (!ModConfig.server.miscellaneous.registerEnchantments) return 0;
        int amount = ModConfig.server.temperature.enchantmentTemperature;
        // SimpleDifficulty applies the configured magnitude once, with chilling taking precedence.
        if (SDEnchantments.chilling != null && EnchantmentHelper.getEnchantmentLevel(SDEnchantments.chilling, stack) > 0) {
            return -amount;
        }
        if (SDEnchantments.heating != null && EnchantmentHelper.getEnchantmentLevel(SDEnchantments.heating, stack) > 0) {
            return amount;
        }
        return 0;
    }

    private static float wornTemperature(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        ResourceLocation id = stack.getItem().getRegistryName();
        return id == null ? 0 : temperatureFor(stack, JsonConfig.armorTemperatures.get(id.toString()));
    }

    static float temperatureFor(ItemStack stack, List<JsonTemperatureIdentity> rules) {
        if (rules != null) {
            for (JsonTemperatureIdentity rule : rules) {
                // SimpleDifficulty uses the first match, even when it overrides a fallback with zero.
                if (rule != null && rule.identity != null && rule.matches(stack)) {
                    return Float.isFinite(rule.temperature) ? rule.temperature : 0;
                }
            }
        }
        return 0;
    }

    private static void appendTemperature(List<String> tooltip, String key, float value) {
        if (value != 0) appendTemperature(tooltip, key, decimal(value));
    }

    private static BigDecimal decimal(float value) {
        return new BigDecimal(Float.toString(value));
    }

    private static void appendTemperature(List<String> tooltip, String key, BigDecimal value) {
        int sign = value.signum();
        if (sign == 0) return;
        String amount = value.stripTrailingZeros().toPlainString();
        String colored = sign > 0 ? TextFormatting.GOLD + "+" + amount : TextFormatting.AQUA + amount;
        tooltip.add(TextFormatting.GRAY + I18n.format(key, colored));
    }
}
