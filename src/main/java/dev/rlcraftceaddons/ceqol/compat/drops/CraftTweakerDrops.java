package dev.rlcraftceaddons.ceqol.compat.drops;

import crafttweaker.CraftTweakerAPI;
import crafttweaker.api.entity.IEntityDefinition;
import crafttweaker.api.entity.IEntityDrop;
import crafttweaker.api.minecraft.CraftTweakerMC;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import jeresources.api.conditionals.Conditional;
import jeresources.api.drop.LootDrop;
import jeresources.compatibility.JERAPI;
import jeresources.jei.JEIConfig;
import jeresources.jei.mob.MobWrapper;
import mezz.jei.api.IRecipeRegistry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Reads applied additive CraftTweaker rules. Does not run scripts or change drops. */
final class CraftTweakerDrops {
    private static final Logger LOG = LogManager.getLogger("CE QoL Scripted Drops");

    static List<MobWrapper> addTo(IRecipeRegistry registry, LycanitesEggs lycanitesEggs) {
        if (CraftTweakerAPI.game == null || registry.getRecipeCategory(JEIConfig.MOB) == null) {
            return Collections.emptyList();
        }
        World previewWorld = JERAPI.getInstance().getWorld();
        List<MobWrapper> pages = new ArrayList<>();
        int count = 0;
        for (IEntityDefinition definition : CraftTweakerAPI.game.getEntities()) {
            String id = definition.getId();
            try {
                List<IEntityDrop> rules = definition.getDrops();
                if (rules.isEmpty()) continue;
                ResourceLocation key = new ResourceLocation(id);
                Entity preview = EntityList.createEntityByIDFromName(key, previewWorld);
                if (!(preview instanceof EntityLivingBase)) {
                    LOG.debug("No living preview entity for {}", id);
                    continue;
                }
                List<MobDropPage.Row> drops = new ArrayList<>(rules.size());
                for (IEntityDrop rule : rules) {
                    LootDrop drop = convert(rule);
                    if (drop != null) drops.add(new MobDropPage.Row(drop, Collections.emptyList()));
                }
                MobDropPage.register(registry, pages, (EntityLivingBase) preview, key, lycanitesEggs, drops,
                        MobDropPage.TEXT + "source");
                count += drops.size();
            } catch (RuntimeException | LinkageError failure) {
                LOG.warn("Could not index scripted drops for {}", id, failure);
            }
        }
        LOG.info("Indexed {} CraftTweaker mob drop rules across {} HEI/JEI pages", count, pages.size());
        return pages;
    }

    private static LootDrop convert(IEntityDrop rule) {
        if (rule.getItemStack() == null) return null;
        ItemStack stack = CraftTweakerMC.getItemStack(rule.getItemStack()).copy();
        int min = rule.getMin();
        int max = rule.getMax();
        if (min == 0 && max == 0) min = max = rule.getItemStack().getAmount();
        float chance = rule.getChance();
        if (stack.isEmpty() || min < 0 || max < min || max == 0
                || !Float.isFinite(chance) || chance < 0 || chance > 1) return null;
        // CraftTweaker uses zero as an unconditional roll, just like one.
        if (chance == 0) chance = 1;
        stack.setCount(1);
        LootDrop drop = new LootDrop(stack, min, max, chance, 0);
        if (rule.isPlayerOnly()) drop.addConditional(Conditional.playerKill);
        return drop;
    }

}
