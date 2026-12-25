package dev.rlcraftceaddons.ceqol.client.tools;

import net.minecraft.item.ItemStack;

/** Registry and quality lookups never write to the stack or initialize optional mods. */
final class ItemIdentity {
    static String id(ItemStack stack) {
        return stack==null || stack.isEmpty() || stack.getItem().getRegistryName()==null
                ? null : stack.getItem().getRegistryName().toString();
    }
    static String quality(ItemStack stack) {
        return stack.hasTagCompound() && stack.getTagCompound().hasKey("Quality",10)?stack.getTagCompound().getCompoundTag("Quality").getString("Name"):"";
    }
}
