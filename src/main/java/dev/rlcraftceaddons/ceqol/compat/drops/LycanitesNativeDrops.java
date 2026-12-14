package dev.rlcraftceaddons.ceqol.compat.drops;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Reads the loaded per-species drop rules for ordinary wild Lycanites creatures. */
final class LycanitesNativeDrops {
    private static final Logger LOG = LogManager.getLogger("CE QoL Lycanites Drops");
    private static final String CORE = "com.lycanitesmobs.core.";
    private static final ResourceLocation YALE = new ResourceLocation("lycanitesmobs", "yale");

    static Map<ResourceLocation, List<Rule>> read() {
        try {
            return new LycanitesNativeDrops().readCreatures();
        } catch (ClassNotFoundException absent) {
            return Collections.emptyMap();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            LOG.warn("Could not read Lycanites creature drops", failure);
            return Collections.emptyMap();
        }
    }

    static final class Rule {
        final ItemStack item;
        final int min;
        final int max;
        final float chance;
        final boolean burning;
        final boolean hasBurningAlternative;
        final boolean looting;
        final boolean variantMultiplier;
        final boolean adultOnly;
        final DropRestriction restriction;

        Rule(ItemStack item, int min, int max, float chance, boolean burning,
                boolean hasBurningAlternative, boolean looting, boolean variantMultiplier, boolean adultOnly,
                DropRestriction restriction) {
            this.item = item;
            this.min = min;
            this.max = max;
            this.chance = chance;
            this.burning = burning;
            this.hasBurningAlternative = hasBurningAlternative;
            this.looting = looting;
            this.variantMultiplier = variantMultiplier;
            this.adultOnly = adultOnly;
            this.restriction = restriction;
        }
    }

    static final class DropRestriction {
        static final DropRestriction ANY = new DropRestriction(-1, -1, null, Collections.emptyList());
        final int subspeciesIndex;
        final int variantIndex;
        final String subspecies;
        final List<String> variants;

        DropRestriction(int subspeciesIndex, int variantIndex, String subspecies, List<String> variants) {
            this.subspeciesIndex = subspeciesIndex;
            this.variantIndex = variantIndex;
            this.subspecies = subspecies;
            this.variants = variants;
        }

        boolean matches(int subspecies, int variant) {
            return (subspeciesIndex < 0 || subspeciesIndex == subspecies)
                    && (variantIndex < 0 || variantIndex == variant);
        }
    }

    private final Method getManager;
    private final Field creatures;
    private final Method getResourceId;
    private final Field enabled;
    private final Field dummy;
    private final Field creatureDrops;
    private final Field creatureSubspecies;
    private final Field subspeciesVariants;
    private final Field subspeciesName;
    private final Field variantColor;
    private final Field rarity;
    private final int uncommonScale;
    private final int rareScale;
    private final int legendaryScale;
    private final Method getEntityClass;
    private final Class<?> baseCreature;
    private final Class<?> ageableCreature;
    private final Method getItemStack;
    private final Method getBurningItemStack;
    private final Field effectItems;
    private final Field minAmount;
    private final Field maxAmount;
    private final Field chance;
    private final Field bonusAmount;
    private final Field amountMultiplier;
    private final Field subspeciesIndex;
    private final Field variantIndex;
    private final Field adultOnly;

    private LycanitesNativeDrops() throws ReflectiveOperationException {
        Class<?> manager = lycanitesClass("info.CreatureManager");
        Class<?> creature = lycanitesClass("info.CreatureInfo");
        Class<?> drop = lycanitesClass("info.ItemDrop");
        Class<?> subspecies = lycanitesClass("info.Subspecies");
        Class<?> variant = lycanitesClass("info.Variant");
        getManager = manager.getMethod("getInstance");
        creatures = manager.getField("creatures");
        getResourceId = creature.getMethod("getResourceLocation");
        enabled = creature.getField("enabled");
        dummy = creature.getField("dummy");
        creatureDrops = creature.getField("drops");
        creatureSubspecies = creature.getField("subspecies");
        subspeciesVariants = subspecies.getField("variants");
        subspeciesName = subspecies.getField("name");
        variantColor = variant.getField("color");
        rarity = variant.getField("rarity");
        uncommonScale = variant.getField("UNCOMMON_DROP_SCALE").getInt(null);
        rareScale = variant.getField("RARE_DROP_SCALE").getInt(null);
        legendaryScale = variant.getField("LEGENDARY_DROP_SCALE").getInt(null);
        getEntityClass = creature.getMethod("getEntityClass");
        baseCreature = lycanitesClass("entity.BaseCreatureEntity");
        ageableCreature = lycanitesClass("entity.AgeableCreatureEntity");
        getItemStack = drop.getMethod("getItemStack");
        getBurningItemStack = drop.getMethod("getBurningItemStack");
        effectItems = drop.getDeclaredField("effectItemIds");
        effectItems.setAccessible(true);
        minAmount = drop.getField("minAmount");
        maxAmount = drop.getField("maxAmount");
        chance = drop.getField("chance");
        bonusAmount = drop.getField("bonusAmount");
        amountMultiplier = drop.getField("amountMultiplier");
        subspeciesIndex = drop.getField("subspeciesIndex");
        variantIndex = drop.getField("variantIndex");
        adultOnly = drop.getField("adultOnly");
    }

    private static Class<?> lycanitesClass(String name) throws ClassNotFoundException {
        return Class.forName(CORE + name, false, LycanitesNativeDrops.class.getClassLoader());
    }

    private Map<ResourceLocation, List<Rule>> readCreatures() throws ReflectiveOperationException {
        Object manager = getManager.invoke(null);
        if (manager == null) return Collections.emptyMap();

        Map<ResourceLocation, List<Rule>> results = new TreeMap<>();
        for (Object creature : ((Map<?, ?>) creatures.get(manager)).values()) {
            if (creature == null || !enabled.getBoolean(creature) || dummy.getBoolean(creature)) continue;
            ResourceLocation id = (ResourceLocation) getResourceId.invoke(creature);
            Class<?> entityClass = (Class<?>) getEntityClass.invoke(creature);
            if (id == null || entityClass == null || !baseCreature.isAssignableFrom(entityClass)) continue;

            boolean ageable = ageableCreature.isAssignableFrom(entityClass);
            Map<?, ?> subspecies = (Map<?, ?>) creatureSubspecies.get(creature);
            boolean hasScaledVariants = hasScaledVariants(subspecies.values());
            List<Rule> rules = new ArrayList<>();
            for (Object drop : (List<?>) creatureDrops.get(creature)) {
                if (drop == null) continue;
                try {
                    appendRules(rules, id, drop, ageable, subspecies, hasScaledVariants);
                } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
                    LOG.debug("Skipped unreadable Lycanites drop for {}", id, failure);
                }
            }
            if (!rules.isEmpty()) results.put(id, Collections.unmodifiableList(rules));
        }
        return Collections.unmodifiableMap(results);
    }

    private boolean hasScaledVariants(Iterable<?> subspeciesChoices) throws ReflectiveOperationException {
        for (Object subspecies : subspeciesChoices) {
            for (Object variant : ((Map<?, ?>) subspeciesVariants.get(subspecies)).values()) {
                String kind = (String) rarity.get(variant);
                if (("uncommon".equals(kind) && uncommonScale != 1)
                        || ("rare".equals(kind) && rareScale != 1)
                        || ("legendary".equals(kind) && legendaryScale != 1)) return true;
            }
        }
        return false;
    }

    private void appendRules(List<Rule> rules, ResourceLocation id, Object drop, boolean ageable,
            Map<?, ?> subspeciesChoices, boolean hasScaledVariants) throws ReflectiveOperationException {
        // Potion effects can replace either output depending on the dying creature's state.
        if (!((Map<?, ?>) effectItems.get(drop)).isEmpty()) return;

        int requiredSubspecies = subspeciesIndex.getInt(drop);
        int requiredVariant = variantIndex.getInt(drop);
        DropRestriction restriction = dropRestriction(subspeciesChoices, requiredSubspecies, requiredVariant);
        if (restriction == null) return;

        int minimum = minAmount.getInt(drop);
        int maximum = maxAmount.getInt(drop);
        float probability = chance.getFloat(drop);
        if (minimum < 0 || maximum < minimum || maximum == 0
                || !Float.isFinite(probability) || probability <= 0 || probability > 1) return;

        ItemStack item = (ItemStack) getItemStack.invoke(drop);
        if (item.isEmpty()) return;
        // Yale wool depends on shearing and the current fur color.
        if (YALE.equals(id) && item.getItem() == Item.getItemFromBlock(Blocks.WOOL)) return;
        ItemStack burningItem = (ItemStack) getBurningItemStack.invoke(drop);
        boolean burningAlternative = !ItemStack.areItemsEqual(item, burningItem)
                || !ItemStack.areItemStackTagsEqual(item, burningItem);

        int limit = item.getMaxStackSize();
        // ItemDrop caps variable rolls by the base item's stack limit. Fixed rolls bypass it.
        int min = minimum == maximum ? minimum : Math.min(minimum, limit);
        int max = minimum == maximum ? maximum : Math.min(maximum, limit);
        boolean looting = bonusAmount.getBoolean(drop) && (minimum < limit || minimum == maximum && minimum > limit);
        // Lycanites only applies rarity's quantity multiplier to rules without a variant selector.
        boolean scaled = requiredVariant < 0 && amountMultiplier.getBoolean(drop)
                && (requiredSubspecies < 0 ? hasScaledVariants
                        : hasScaledVariants(Collections.singleton(subspeciesChoices.get(requiredSubspecies))));
        boolean adult = ageable && adultOnly.getBoolean(drop);
        rules.add(new Rule(item, min, max, probability, false, burningAlternative, looting, scaled, adult, restriction));
        if (burningAlternative && !burningItem.isEmpty()) {
            rules.add(new Rule(burningItem, min, max, probability, true, true, looting, scaled, adult, restriction));
        }
    }

    private DropRestriction dropRestriction(Map<?, ?> choices, int requiredSubspecies, int requiredVariant)
            throws ReflectiveOperationException {
        if (requiredSubspecies < 0 && requiredVariant < 0) return DropRestriction.ANY;
        Object subspecies = choices.get(requiredSubspecies);
        String name = null;
        if (requiredSubspecies >= 0) {
            if (subspecies == null) return null;
            name = (String) subspeciesName.get(subspecies);
            if (name == null || name.isEmpty()) {
                if (requiredSubspecies != 0) return null;
                name = "";
            }
        }

        if (requiredVariant < 0) {
            return new DropRestriction(requiredSubspecies, requiredVariant, name, Collections.emptyList());
        }
        // Lycanites returns variant index zero when no variant is assigned.
        if (requiredVariant == 0) return new DropRestriction(requiredSubspecies, 0, name, Collections.singletonList(""));

        Iterable<?> eligible = requiredSubspecies >= 0 ? Collections.singleton(subspecies) : choices.values();
        LinkedHashSet<String> colors = new LinkedHashSet<>();
        for (Object candidate : eligible) {
            Object variant = ((Map<?, ?>) subspeciesVariants.get(candidate)).get(requiredVariant);
            if (variant == null) continue;
            String color = (String) variantColor.get(variant);
            if (color == null || color.isEmpty()) return null;
            colors.add(color);
        }
        return colors.isEmpty() ? null
                : new DropRestriction(requiredSubspecies, requiredVariant, name, new ArrayList<>(colors));
    }
}
