package dev.rlcraftceaddons.ceqol.compat.drops;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import mezz.jei.api.ISubtypeRegistry;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Reads and creates custom spawn eggs through Lycanites Mobs' optional API. */
final class LycanitesEggs {
    private static final Logger LOG = LogManager.getLogger(LycanitesEggs.class);
    private static final String CORE = "com.lycanitesmobs.core.";

    private final Class<? extends Item> eggItemType;
    private final Method getEggCreature;
    private final Method getResourceId;
    private final Method getManager;
    private final Method findCreature;
    private final Field creatureType;
    private final Method getSpawnEgg;
    private final Method applyCreatureInfo;

    private LycanitesEggs() throws ReflectiveOperationException {
        ClassLoader loader = LycanitesEggs.class.getClassLoader();
        eggItemType = Class.forName(CORE + "item.ItemCustomSpawnEgg", false, loader).asSubclass(Item.class);
        Class<?> info = Class.forName(CORE + "info.CreatureInfo", false, loader);
        Class<?> manager = Class.forName(CORE + "info.CreatureManager", false, loader);
        Class<?> type = Class.forName(CORE + "info.CreatureType", false, loader);

        getEggCreature = eggItemType.getMethod("getCreatureInfo", ItemStack.class);
        getResourceId = info.getMethod("getResourceLocation");
        getManager = manager.getMethod("getInstance");
        findCreature = manager.getMethod("getCreature", String.class);
        creatureType = info.getField("creatureType");
        getSpawnEgg = type.getMethod("getSpawnEgg");
        applyCreatureInfo = eggItemType.getMethod("applyCreatureInfoToItemStack", ItemStack.class, info);
    }

    static LycanitesEggs load() {
        try {
            return new LycanitesEggs();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }

    ResourceLocation entityId(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !eggItemType.isInstance(stack.getItem())) return null;
        try {
            Object creature = getEggCreature.invoke(stack.getItem(), stack);
            return creature == null ? null : (ResourceLocation) getResourceId.invoke(creature);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError invalidEgg) {
            return null;
        }
    }

    ItemStack createEgg(ResourceLocation id) {
        if (id == null) return ItemStack.EMPTY;
        try {
            Object creature = creatureFor(id);
            if (creature == null) return ItemStack.EMPTY;

            Object type = creatureType.get(creature);
            if (type == null) return ItemStack.EMPTY;
            Object eggItem = getSpawnEgg.invoke(type);
            if (!eggItemType.isInstance(eggItem)) return ItemStack.EMPTY;

            ItemStack stack = new ItemStack(eggItemType.cast(eggItem));
            applyCreatureInfo.invoke(eggItem, stack, creature);
            return stack;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailableEgg) {
            return ItemStack.EMPTY;
        }
    }

    Object creatureFor(ResourceLocation id) throws ReflectiveOperationException {
        Object creature = findCreature.invoke(getManager.invoke(null), id.getPath());
        // The manager indexes bare names, so confirm the namespace as well.
        return creature != null && id.equals(getResourceId.invoke(creature)) ? creature : null;
    }

    void registerSubtypes(ISubtypeRegistry registry) {
        try {
            ISubtypeRegistry.ISubtypeInterpreter interpreter = stack -> {
                ResourceLocation id = entityId(stack);
                return id == null ? ISubtypeRegistry.ISubtypeInterpreter.NONE : id.toString();
            };
            for (Item item : ForgeRegistries.ITEMS) {
                if (eggItemType.isInstance(item) && !registry.hasSubtypeInterpreter(new ItemStack(item))) {
                    registry.registerSubtypeInterpreter(item, interpreter);
                }
            }
        } catch (RuntimeException | LinkageError failure) {
            LOG.warn("Could not register Lycanites spawn egg subtypes", failure);
        }
    }
}
