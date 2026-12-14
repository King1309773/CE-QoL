package dev.rlcraftceaddons.ceqol.compat.drops;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import jeresources.api.drop.LootDrop;
import jeresources.jei.JEIConfig;
import jeresources.jei.mob.MobWrapper;
import jeresources.util.LootTableHelper;
import mezz.jei.api.IRecipeRegistry;
import mezz.jei.api.recipe.IRecipeCategory;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.loot.LootEntry;
import net.minecraft.world.storage.loot.LootEntryEmpty;
import net.minecraft.world.storage.loot.LootEntryItem;
import net.minecraft.world.storage.loot.LootPool;
import net.minecraft.world.storage.loot.LootTable;
import net.minecraft.world.storage.loot.LootTableManager;
import net.minecraft.world.storage.loot.RandomValueRange;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Restores guaranteed repeated item rolls that JER miscounts or drops from the display. */
final class LootTableDropCounts {
    private static final Logger LOG = LogManager.getLogger("CE QoL Loot Table Drops");

    private LootTableDropCounts() {}

    static Map<EntityLivingBase, List<MobDropPage.Row>> correct(IRecipeRegistry registry) {
        IRecipeCategory<MobWrapper> category = registry.getRecipeCategory(JEIConfig.MOB);
        if (category == null) return Collections.emptyMap();
        Method getLootTable = ReflectionHelper.findMethod(EntityLiving.class, "getLootTable", "func_184647_J");
        Field conditions = ReflectionHelper.findField(LootEntry.class, "conditions", "field_186366_e");
        Field quality = ReflectionHelper.findField(LootEntry.class, "quality", "field_186365_d");
        LootTableManager manager = LootTableHelper.getManager();
        Map<ResourceLocation, List<RepeatedRoll>> byTable = new HashMap<>();
        Map<EntityLivingBase, List<MobDropPage.Row>> missing = new LinkedHashMap<>();
        Set<ResourceLocation> supplemented = new HashSet<>();
        int corrected = 0;
        for (MobWrapper page : registry.getRecipeWrappers(category)) {
            if (page.getClass() != MobWrapper.class) continue;
            EntityLivingBase mob = page.getMob();
            ResourceLocation id = EntityList.getKey(mob);
            if (!(mob instanceof EntityLiving) || id == null || !"minecraft".equals(id.getNamespace())) continue;
            try {
                ResourceLocation tableId = (ResourceLocation) getLootTable.invoke(mob);
                if (tableId == null) continue;
                List<RepeatedRoll> rolls = byTable.get(tableId);
                if (rolls == null) {
                    rolls = readRanges(manager.getLootTableFromLocation(tableId), conditions, quality);
                    byTable.put(tableId, rolls);
                }
                List<MobDropPage.Row> rows = new ArrayList<>();
                LootDrop[] current = page.getDrops();
                for (RepeatedRoll roll : rolls) {
                    LootDrop displayed = ordinaryOutput(current, roll.item);
                    if (displayed == null) {
                        // MobEntry stores one row per item and fortune level, so it may prefer a
                        // different, conditional pool. Add this independent roll on its own page.
                        LootDrop drop = new LootDrop(new ItemStack(roll.item), roll.min, roll.max, 1F, 0);
                        rows.add(new MobDropPage.Row(drop, Collections.emptyList()));
                    } else if (roll.onlySource && displayed.minDrop == 1 && displayed.maxDrop == 1) {
                        // JER derives the tooltip from these fields, and its index/order use other fields.
                        displayed.minDrop = roll.min;
                        displayed.maxDrop = roll.max;
                        corrected++;
                    }
                }
                if (!rows.isEmpty() && supplemented.add(id)) missing.put(mob, rows);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
                LOG.debug("Could not verify loot-table counts for {}", id, failure);
            }
        }
        LOG.info("Corrected {} JER mob loot-pool counts and added missing pools for {} mobs", corrected, missing.size());
        return missing;
    }

    private static LootDrop ordinaryOutput(LootDrop[] displayed, Item item) {
        for (LootDrop drop : displayed) {
            if (drop.item.getItem() == item && drop.item.getMetadata() == 0 && !drop.item.hasTagCompound()
                    && drop.chance == 1F && drop.fortuneLevel == 0 && drop.getTooltipText().isEmpty()) {
                return drop;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked") // JER 0.9.x exposes raw lists from its table helper.
    private static List<RepeatedRoll> readRanges(LootTable table, Field conditions, Field quality)
            throws IllegalAccessException {
        Map<Item, RandomValueRange> ranges = new LinkedHashMap<>();
        Set<Item> ambiguousRanges = new HashSet<>();
        Set<Item> seen = new HashSet<>();
        Set<Item> otherSources = new HashSet<>();
        for (LootPool pool : LootTableHelper.getPools(table)) {
            List<LootEntry> entries = LootTableHelper.getEntries(pool);
            for (LootEntry entry : entries) {
                if (entry.getClass() == LootEntryEmpty.class) continue;
                // An unrecognized or nested entry might supply the same item from another roll.
                if (entry.getClass() != LootEntryItem.class) return Collections.emptyList();
                LootEntryItem itemEntry = (LootEntryItem) entry;
                Item item = LootTableHelper.getItem(itemEntry);
                if (!seen.add(item)) otherSources.add(item);
                if (entries.size() == 1 && guaranteed(pool, itemEntry, conditions, quality)
                        && ranges.put(item, pool.getRolls()) != null) {
                    ambiguousRanges.add(item);
                }
            }
        }
        List<RepeatedRoll> rolls = new ArrayList<>();
        ranges.forEach((item, range) -> {
            if (!ambiguousRanges.contains(item)) rolls.add(new RepeatedRoll(item,
                    (int) range.getMin(), (int) range.getMax(), !otherSources.contains(item)));
        });
        return rolls;
    }

    private static boolean guaranteed(LootPool pool, LootEntryItem entry, Field conditions, Field quality)
            throws IllegalAccessException {
        RandomValueRange rolls = pool.getRolls();
        RandomValueRange bonus = pool.getBonusRolls();
        float min = rolls.getMin();
        float max = rolls.getMax();
        return min >= 1 && max > 1 && max >= min && (double) max <= Integer.MAX_VALUE
                && min == (int) min && max == (int) max
                && bonus.getMin() == 0 && bonus.getMax() == 0
                && LootTableHelper.getConditions(pool).isEmpty()
                && ((LootCondition[]) conditions.get(entry)).length == 0
                && LootTableHelper.getFunctions(entry).length == 0
                && quality.getInt(entry) == 0 && entry.getEffectiveWeight(0) > 0;
    }

    private static final class RepeatedRoll {
        final Item item;
        final int min, max;
        final boolean onlySource;

        RepeatedRoll(Item item, int min, int max, boolean onlySource) {
            this.item = item;
            this.min = min;
            this.max = max;
            this.onlySource = onlySource;
        }
    }
}
