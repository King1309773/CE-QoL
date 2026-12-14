package dev.rlcraftceaddons.ceqol.compat.drops;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import jeresources.api.conditionals.LightLevel;
import jeresources.api.drop.LootDrop;
import jeresources.config.Settings;
import jeresources.entry.MobEntry;
import jeresources.jei.JEIConfig;
import jeresources.jei.mob.MobWrapper;
import mezz.jei.api.IRecipeRegistry;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.ingredients.VanillaTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/** A JER mob page that keeps separate drop rules in separate output slots. */
final class MobDropPage extends MobWrapper {
    static final String TEXT = "ceqol.scripted_drops.";
    private static final MathContext CHANCE_PRECISION = new MathContext(6);
    private final List<Row> rows;
    private final List<ItemStack> eggs;
    private final String sourceKey;
    private final String variantName;
    private final List<List<ItemStack>> outputs = new ArrayList<>();
    private final LootDrop[] drops;

    private MobDropPage(EntityLivingBase mob, List<ItemStack> eggs, List<Row> rows, String sourceKey, String variantName) {
        // MobEntry deduplicates items, so independent rules stay outside it.
        super(new MobEntry(mob, LightLevel.any, 0, 0));
        this.eggs = eggs;
        this.rows = new ArrayList<>(rows);
        this.sourceKey = sourceKey;
        this.variantName = variantName;
        drops = new LootDrop[rows.size()];
        for (int i = 0; i < rows.size(); i++) {
            drops[i] = rows.get(i).drop;
            outputs.add(drops[i].getDrops());
        }
    }

    static int capacity() {
        int rows = Math.max(1, Math.min(4, Settings.ITEMS_PER_ROW));
        int columns = Math.max(1, Math.min(4, Settings.ITEMS_PER_COLUMN));
        return rows * columns;
    }

    static void register(IRecipeRegistry registry, List<MobWrapper> pages, EntityLivingBase mob,
            ResourceLocation id, LycanitesEggs lycanitesEggs, List<Row> rows, String sourceKey) {
        if (rows.isEmpty()) return;
        List<ItemStack> eggs = new ArrayList<>(2);
        if (EntityList.ENTITY_EGGS.containsKey(id)) {
            ItemStack egg = new ItemStack(Items.SPAWN_EGG);
            ItemMonsterPlacer.applyEntityIdToItemStack(egg, id);
            eggs.add(egg);
        }
        if (lycanitesEggs != null) {
            ItemStack egg = lycanitesEggs.createEgg(id);
            if (!egg.isEmpty()) eggs.add(egg);
        }
        for (MobWrapper page : paginate(mob, eggs, rows, sourceKey, null)) {
            registry.addRecipe(page, JEIConfig.MOB);
            pages.add(page);
        }
    }

    static List<MobWrapper> paginate(EntityLivingBase mob, List<ItemStack> eggs, List<Row> rows,
            String sourceKey, String variantName) {
        List<MobWrapper> pages = new ArrayList<>();
        int capacity = capacity();
        for (int start = 0; start < rows.size(); start += capacity) {
            pages.add(new MobDropPage(mob, eggs, rows.subList(start, Math.min(start + capacity, rows.size())),
                    sourceKey, variantName));
        }
        return pages;
    }

    boolean hasSource(String key) {
        return sourceKey.equals(key);
    }

    @Override
    public void getIngredients(IIngredients ingredients) {
        if (!eggs.isEmpty()) ingredients.setInputLists(VanillaTypes.ITEM, Collections.singletonList(eggs));
        ingredients.setOutputLists(VanillaTypes.ITEM, outputs);
    }

    @Override
    public LootDrop[] getDrops() {
        return drops.clone();
    }

    @Override
    public void drawInfo(Minecraft mc, int recipeWidth, int recipeHeight, int mouseX, int mouseY) {
        mc.fontRenderer.drawSplitString(getMob().getDisplayName().getUnformattedText(),
                7, 3, recipeWidth - 14, 0x404040);
        mc.fontRenderer.drawSplitString(I18n.format(sourceKey), 7, 25, recipeWidth - 14, 0x404040);
        if (variantName != null) {
            mc.fontRenderer.drawSplitString(I18n.format("ceqol.lycanites_drops.live_variant", variantName),
                    7, 43, recipeWidth - 14, 0x404040);
        }
        if (!eggs.isEmpty()) mc.getRenderItem().renderItemIntoGUI(eggs.get(0), 29, 70);
    }

    @Override
    public void onTooltip(int slotIndex, boolean input, ItemStack ingredient, List<String> tooltip) {
        if (input || slotIndex < 0 || slotIndex >= rows.size()) return;
        Row row = rows.get(slotIndex);
        LootDrop drop = row.drop;
        String quantity = drop.minDrop == drop.maxDrop ? Integer.toString(drop.minDrop)
                : drop.minDrop + "–" + drop.maxDrop;
        tooltip.add(I18n.format(TEXT + "count", quantity));
        tooltip.add(I18n.format(TEXT + (drop.minDrop == 0 ? "roll_chance" : "chance"), row.percent));
        tooltip.addAll(drop.getTooltipText());
        for (String key : row.conditionKeys) tooltip.add(I18n.format(key));
        if (row.additionalConditions != null) row.additionalConditions.accept(tooltip);
        tooltip.add(I18n.format(sourceKey));
    }

    static final class Row {
        final LootDrop drop;
        final List<String> conditionKeys;
        final Consumer<List<String>> additionalConditions;
        final String percent;

        Row(LootDrop drop, List<String> conditionKeys) {
            this(drop, conditionKeys, null);
        }

        Row(LootDrop drop, List<String> conditionKeys, Consumer<List<String>> additionalConditions) {
            this.drop = drop;
            this.conditionKeys = conditionKeys;
            this.additionalConditions = additionalConditions;
            // Strip representation noise from probabilities read as floats.
            percent = new BigDecimal(Float.toString(drop.chance)).movePointRight(2)
                    .round(CHANCE_PRECISION).stripTrailingZeros().toPlainString();
        }
    }
}
