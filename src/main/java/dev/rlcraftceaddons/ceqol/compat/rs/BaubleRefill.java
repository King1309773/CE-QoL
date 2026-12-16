package dev.rlcraftceaddons.ceqol.compat.rs;

import dev.rlcraftceaddons.ceqol.config.Feature;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/** Never loosen stacking, item identity, metadata or RS extraction. */
public final class BaubleRefill {
    static boolean isBauble(ItemStack stack) {
        ResourceLocation id=stack.getItem().getRegistryName();
        return id!=null && "bountifulbaubles".equals(id.getNamespace());
    }

    static boolean sameType(ItemStack a,ItemStack b) {
        return !a.isEmpty() && !b.isEmpty() && a.isItemEqual(b) && isBauble(a);
    }

    public static boolean refill(ItemStack a,ItemStack b,boolean original) {
        return original || (Feature.BAUBLE_REFILL.enabled() && sameType(a,b));
    }
}
