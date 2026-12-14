package dev.rlcraftceaddons.ceqol.compat.drops;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import jeresources.jei.mob.MobWrapper;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.IModIngredientRegistration;
import mezz.jei.api.recipe.IIngredientType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/** Recipe focus made on demand. No instances are added to the ingredient list. */
final class LiveVariantFocus {
    static final IIngredientType<LiveVariantFocus> TYPE = () -> LiveVariantFocus.class;

    private final String id;
    private final ItemStack egg;
    final int subspecies;
    final int variant;
    final List<MobWrapper> pages;

    LiveVariantFocus(ResourceLocation mob, int subspecies, int variant, ItemStack egg, List<MobWrapper> pages) {
        id = mob + "/" + subspecies + "/" + variant;
        this.subspecies = subspecies;
        this.variant = variant;
        this.egg = egg.copy();
        this.pages = Collections.unmodifiableList(new ArrayList<>(pages));
    }

    static void register(IModIngredientRegistration registry) {
        registry.register(TYPE, Collections.emptyList(), new Helper(), new Renderer());
    }

    private static final class Helper implements IIngredientHelper<LiveVariantFocus> {
        @Override public LiveVariantFocus getMatch(Iterable<LiveVariantFocus> ingredients, LiveVariantFocus focus) {
            for (LiveVariantFocus ingredient : ingredients) if (ingredient.id.equals(focus.id)) return ingredient;
            return null;
        }

        @Override public String getDisplayName(LiveVariantFocus value) { return value.egg.getDisplayName(); }
        @Override public String getUniqueId(LiveVariantFocus value) { return value.id; }
        @Override public String getWildcardId(LiveVariantFocus value) { return value.id; }
        @Override public String getModId(LiveVariantFocus value) { return "ceqol"; }
        @Override public String getResourceId(LiveVariantFocus value) { return value.id; }
        @Override public LiveVariantFocus copyIngredient(LiveVariantFocus value) { return value; }
        @Override public String getErrorInfo(LiveVariantFocus value) { return value == null ? "null" : value.id; }
    }

    private static final class Renderer implements IIngredientRenderer<LiveVariantFocus> {
        @Override public void render(Minecraft mc, int x, int y, LiveVariantFocus value) {
            mc.getRenderItem().renderItemIntoGUI(value.egg, x, y);
        }

        @Override public List<String> getTooltip(Minecraft mc, LiveVariantFocus value, ITooltipFlag flag) {
            return value.egg.getTooltip(mc.player, flag);
        }
    }
}
