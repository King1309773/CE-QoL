package jeresources.util;

import java.util.UUID;
import jeresources.compatibility.CompatBase;
import luckified.mixin.vanilla.EntityVillagerAccessor;
import net.minecraft.entity.IMerchant;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Optional;

/**
 * CE QoL adaptation of JER 0.9.2.60's preview merchant.
 * Upstream license: META-INF/licenses/jer/LICENSE.md.
 */
@Optional.Interface(modid = "luckified", iface = "luckified.mixin.vanilla.EntityVillagerAccessor")
public class FakeMerchant implements IMerchant, EntityVillagerAccessor {
    // JER samples possible offers without a buyer. Luckified uses vanilla weights in this case.
    @Override public UUID getLastBuyingPlayer() { return null; }

    @Override public void setCustomer(EntityPlayer player) {}
    @Override public EntityPlayer getCustomer() { return null; }
    @Override public MerchantRecipeList getRecipes(EntityPlayer player) { return null; }
    @Override public void setRecipes(MerchantRecipeList recipes) {}
    @Override public void useRecipe(MerchantRecipe recipe) {}
    @Override public void verifySellingItem(ItemStack stack) {}
    @Override public ITextComponent getDisplayName() { return null; }
    @Override public World getWorld() { return CompatBase.getWorld(); }
    @Override public BlockPos getPos() { return BlockPos.ORIGIN; }
}
