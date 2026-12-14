package dev.rlcraftceaddons.ceqol.compat.drops;

import com.google.common.collect.ImmutableListMultimap;
import java.util.Collections;
import java.util.List;
import jeresources.jei.JEIConfig;
import jeresources.jei.mob.MobCategory;
import jeresources.jei.mob.MobWrapper;
import mezz.jei.api.IRecipeRegistry;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.api.recipe.IRecipeRegistryPlugin;
import mezz.jei.api.recipe.IRecipeWrapper;
import net.minecraft.entity.EntityList;
import net.minecraft.init.Items;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/** Adds an egg focus for JER's existing mob wrappers, which have no registered inputs. */
final class MobEggLookup implements IRecipeRegistryPlugin {
    private final LycanitesEggs lycanitesEggs;
    private MobCategory category;
    private ImmutableListMultimap<ResourceLocation, MobWrapper> recipes = ImmutableListMultimap.of();

    MobEggLookup(LycanitesEggs lycanitesEggs) {
        this.lycanitesEggs = lycanitesEggs;
    }

    void index(IRecipeRegistry registry) {
        category = null;
        recipes = ImmutableListMultimap.of();
        IRecipeCategory<?> registered = registry.getRecipeCategory(JEIConfig.MOB);
        if (!(registered instanceof MobCategory)) return;

        MobCategory mobCategory = (MobCategory) registered;
        ImmutableListMultimap.Builder<ResourceLocation, MobWrapper> indexed = ImmutableListMultimap.builder();
        for (IRecipeWrapper candidate : registry.getRecipeWrappers(mobCategory)) {
            if (candidate.getClass() != MobWrapper.class) continue;
            MobWrapper recipe = (MobWrapper) candidate;
            ResourceLocation id = EntityList.getKey(recipe.getMob());
            if (id != null) indexed.put(id, recipe);
        }
        recipes = indexed.build();
        category = mobCategory;
    }

    @Override
    public <V> List<String> getRecipeCategoryUids(IFocus<V> focus) {
        if (focus.getMode() != IFocus.Mode.INPUT) return Collections.emptyList();
        if (focus.getValue() instanceof LiveVariantFocus) {
            LiveVariantFocus live = (LiveVariantFocus) focus.getValue();
            return category != null && !live.pages.isEmpty()
                    ? Collections.singletonList(JEIConfig.MOB) : Collections.emptyList();
        }
        ResourceLocation id = eggId(focus);
        return id != null && recipes.containsKey(id)
                ? Collections.singletonList(JEIConfig.MOB) : Collections.emptyList();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends IRecipeWrapper, V> List<T> getRecipeWrappers(IRecipeCategory<T> requested, IFocus<V> focus) {
        if (requested != category) return Collections.emptyList();
        if (focus.getMode() != IFocus.Mode.INPUT) return Collections.emptyList();
        if (focus.getValue() instanceof LiveVariantFocus) {
            return (List<T>) ((LiveVariantFocus) focus.getValue()).pages;
        }
        // The same category object was used to obtain these MobWrapper instances.
        ResourceLocation id = eggId(focus);
        return id == null ? Collections.emptyList() : (List<T>) recipes.get(id);
    }

    @Override
    public <T extends IRecipeWrapper> List<T> getRecipeWrappers(IRecipeCategory<T> requested) {
        return Collections.emptyList();
    }

    private ResourceLocation eggId(IFocus<?> focus) {
        if (!(focus.getValue() instanceof ItemStack)) return null;
        ItemStack stack = (ItemStack) focus.getValue();
        if (stack.getItem() == Items.SPAWN_EGG) {
            ResourceLocation id = ItemMonsterPlacer.getNamedIdFrom(stack);
            return id != null && EntityList.ENTITY_EGGS.containsKey(id) ? id : null;
        }
        return lycanitesEggs == null ? null : lycanitesEggs.entityId(stack);
    }
}
