package dev.rlcraftceaddons.ceqol.compat.drops;

import dev.rlcraftceaddons.ceqol.compat.drops.MobDropLookupShortcut.LookupResult;
import dev.rlcraftceaddons.ceqol.compat.drops.RecentDropHistory.Entry;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import jeresources.jei.JEIConfig;
import jeresources.jei.mob.MobCategory;
import jeresources.jei.mob.MobWrapper;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.IRecipeRegistry;
import mezz.jei.api.IRecipesGui;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.gui.recipes.IRecipeGuiLogic;
import mezz.jei.gui.recipes.RecipesGui;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Opens a species or live variant focus without adding any global recipes or world items. */
final class TargetedMobDrops {
    private static final Logger LOG = LogManager.getLogger(TargetedMobDrops.class);
    private final WeakReference<IJeiRuntime> runtime;
    private final LycanitesEggs lycanitesEggs;
    private final Map<ResourceLocation, List<LycanitesNativeDrops.Rule>> nativeDrops;
    private final VariantReader variantReader;
    private final VariantCatalog variantCatalog;
    private Field recipeLogic;
    private boolean loggedFailure;
    private boolean loggedVariantFailure;

    TargetedMobDrops(IJeiRuntime runtime, LycanitesEggs lycanitesEggs,
            Map<ResourceLocation, List<LycanitesNativeDrops.Rule>> nativeDrops) {
        this.runtime = new WeakReference<>(runtime);
        this.lycanitesEggs = lycanitesEggs;
        this.nativeDrops = nativeDrops;
        this.variantReader = nativeDrops.isEmpty() ? null : VariantReader.load();
        this.variantCatalog = lycanitesEggs == null ? null : VariantCatalog.load();
    }

    LookupResult open(EntityLivingBase entity) {
        IJeiRuntime viewer = runtime.get();
        if (viewer == null) return LookupResult.UNAVAILABLE;
        ResourceLocation id = EntityList.getKey(entity);
        if (id == null) return LookupResult.NO_PAGE;

        try {
            ItemStack egg = eggFor(id);
            if (egg.isEmpty()) return LookupResult.NO_PAGE;
            IRecipeRegistry registry = viewer.getRecipeRegistry();
            IFocus<ItemStack> speciesFocus = registry.createFocus(IFocus.Mode.INPUT, egg);
            IFocus<?> focus = variantFocus(registry, id, entity, egg, speciesFocus);
            LookupResult result = show(viewer, registry, focus);
            if (result == LookupResult.OPENED) {
                Object ingredient = focus.getValue();
                if (ingredient instanceof LiveVariantFocus) {
                    LiveVariantFocus variant = (LiveVariantFocus) ingredient;
                    MobDropLookupShortcut.remember(new Entry(id, variant.subspecies, variant.variant));
                } else {
                    MobDropLookupShortcut.remember(new Entry(id));
                }
            }
            return result;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            return failed(id, failure);
        }
    }

    LookupResult reopen(Entry entry) {
        IJeiRuntime viewer = runtime.get();
        if (viewer == null) return LookupResult.UNAVAILABLE;
        try {
            ItemStack egg = eggFor(entry.mob);
            if (egg.isEmpty()) return LookupResult.NO_PAGE;
            IRecipeRegistry registry = viewer.getRecipeRegistry();
            IFocus<ItemStack> speciesFocus = registry.createFocus(IFocus.Mode.INPUT, egg);
            if (!entry.isVariant()) return show(viewer, registry, speciesFocus);

            List<LycanitesNativeDrops.Rule> rules = nativeDrops.get(entry.mob);
            if (rules == null || variantCatalog == null) return LookupResult.NO_PAGE;
            VariantSelection selected = variantCatalog.resolve(lycanitesEggs.creatureFor(entry.mob), entry);
            if (selected == null) return LookupResult.NO_PAGE;
            IFocus<?> focus = createVariantFocus(registry, entry.mob, egg, speciesFocus, selected, rules);
            return focus == null ? LookupResult.NO_PAGE : show(viewer, registry, focus);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            return failed(entry.mob, failure);
        }
    }

    String recentName(Entry entry) {
        String mobName = entry.mob.toString();
        VariantSelection selected = null;
        if (variantCatalog != null && "lycanitesmobs".equals(entry.mob.getNamespace())) {
            try {
                Object creature = lycanitesEggs.creatureFor(entry.mob);
                if (creature != null) {
                    mobName = variantCatalog.speciesTitle(creature);
                    if (entry.isVariant()) selected = variantCatalog.resolve(creature, entry);
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
                // A stale entry can still be listed by its registry identifiers.
            }
        } else {
            String key = EntityList.getTranslationName(entry.mob);
            if (key != null) mobName = I18n.format("entity." + key + ".name");
        }
        if (!entry.isVariant()) return mobName;
        String variantName = selected == null
                ? I18n.format("ceqol.mob_recent.unknown_variant", entry.subspecies, entry.variant) : selected.name;
        return I18n.format("ceqol.mob_recent.variant", mobName, variantName);
    }

    boolean isKnownVariant(Entry entry) {
        if (variantCatalog == null) return true;
        try {
            return variantCatalog.resolve(lycanitesEggs.creatureFor(entry.mob), entry) != null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            // Registry availability is still meaningful if the optional variant API cannot be read.
            return true;
        }
    }

    private LookupResult show(IJeiRuntime viewer, IRecipeRegistry registry, IFocus<?> focus)
            throws ReflectiveOperationException {
        List<IRecipeCategory> categories = registry.getRecipeCategories(focus);
        for (IRecipeCategory category : categories) {
            if (!JEIConfig.MOB.equals(category.getUid())) continue;
            IRecipesGui gui = viewer.getRecipesGui();
            gui.show(focus);
            if (gui instanceof RecipesGui) {
                if (!((RecipesGui) gui).isOpen()) return LookupResult.UNAVAILABLE;
                if (categories.size() > 1 && !selectCategory(gui, category)) return LookupResult.UNAVAILABLE;
            }
            return LookupResult.OPENED;
        }
        return LookupResult.NO_PAGE;
    }

    private LookupResult failed(ResourceLocation id, Throwable failure) {
        if (!loggedFailure) {
            loggedFailure = true;
            LOG.warn("Could not open the JER drop page for {}", id, failure);
        }
        return LookupResult.UNAVAILABLE;
    }

    private IFocus<?> variantFocus(IRecipeRegistry registry, ResourceLocation id, EntityLivingBase entity,
            ItemStack egg, IFocus<ItemStack> speciesFocus) {
        List<LycanitesNativeDrops.Rule> rules = nativeDrops.get(id);
        if (variantReader == null || rules == null
                || rules.stream().allMatch(rule -> rule.restriction == LycanitesNativeDrops.DropRestriction.ANY)) {
            return speciesFocus;
        }

        try {
            VariantSelection selected = variantReader.read(entity);
            if (selected == null) return speciesFocus;
            IFocus<?> variant = createVariantFocus(registry, id, egg, speciesFocus, selected, rules);
            return variant == null ? speciesFocus : variant;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            if (!loggedVariantFailure) {
                loggedVariantFailure = true;
                LOG.warn("Could not read the live Lycanites variant for {}", id, failure);
            }
            return speciesFocus;
        }
    }

    private IFocus<LiveVariantFocus> createVariantFocus(IRecipeRegistry registry, ResourceLocation id,
            ItemStack egg, IFocus<ItemStack> speciesFocus, VariantSelection selected, List<LycanitesNativeDrops.Rule> rules) {
        IRecipeCategory<?> mob = registry.getRecipeCategory(JEIConfig.MOB);
        if (!(mob instanceof MobCategory)) return null;

        EntityLivingBase preview = null;
        List<MobWrapper> other = new ArrayList<>();
        for (MobWrapper page : registry.getRecipeWrappers((MobCategory) mob, speciesFocus)) {
            if (!id.equals(EntityList.getKey(page.getMob()))) continue;
            if (page instanceof MobDropPage && ((MobDropPage) page).hasSource(ScriptedDropPlugin.NATIVE_SOURCE)) {
                preview = page.getMob();
            } else {
                other.add(page);
            }
        }
        // Reuse JER's preview entity. The history has no entity or world references.
        if (preview == null) return null;
        List<MobDropPage.Row> rows = new ArrayList<>();
        List<LycanitesNativeDrops.Rule> common = new ArrayList<>();
        for (LycanitesNativeDrops.Rule rule : rules) {
            if (rule.restriction == LycanitesNativeDrops.DropRestriction.ANY) {
                common.add(rule);
            } else if (rule.restriction.matches(selected.subspecies, selected.variant)) {
                rows.add(ScriptedDropPlugin.nativeRow(rule));
            }
        }
        for (LycanitesNativeDrops.Rule rule : common) rows.add(ScriptedDropPlugin.nativeRow(rule));
        List<MobWrapper> pages = MobDropPage.paginate(preview, Collections.singletonList(egg), rows,
                ScriptedDropPlugin.NATIVE_SOURCE, selected.name);
        pages.addAll(other);
        return pages.isEmpty() ? null : registry.createFocus(IFocus.Mode.INPUT,
                new LiveVariantFocus(id, selected.subspecies, selected.variant, egg, pages));
    }

    private ItemStack eggFor(ResourceLocation id) {
        if (lycanitesEggs != null && "lycanitesmobs".equals(id.getNamespace())) {
            ItemStack customEgg = lycanitesEggs.createEgg(id);
            if (!customEgg.isEmpty()) return customEgg;
        }
        if (!EntityList.ENTITY_EGGS.containsKey(id)) return ItemStack.EMPTY;
        ItemStack egg = new ItemStack(Items.SPAWN_EGG);
        ItemMonsterPlacer.applyEntityIdToItemStack(egg, id);
        return egg;
    }

    private boolean selectCategory(IRecipesGui gui, IRecipeCategory<?> category) throws ReflectiveOperationException {
        // The 1.12.2 public API can set the focus or the category, but not both together.
        if (recipeLogic == null) {
            recipeLogic = RecipesGui.class.getDeclaredField("logic");
            recipeLogic.setAccessible(true);
        }
        IRecipeGuiLogic logic = (IRecipeGuiLogic) recipeLogic.get(gui);
        if (logic.getRecipeCategories().contains(category)) logic.setRecipeCategory(category);
        return category.equals(logic.getSelectedRecipeCategory());
    }

    /** Reads the current Lycanites definitions without instantiating a mob. */
    private static final class VariantCatalog {
        private final Field subspecies;
        private final Field variants;
        private final Method speciesTitle;
        private final Method subspeciesTitle;
        private final Method variantTitle;

        private VariantCatalog() throws ReflectiveOperationException {
            String prefix = "com.lycanitesmobs.core.info.";
            ClassLoader loader = TargetedMobDrops.class.getClassLoader();
            Class<?> info = Class.forName(prefix + "CreatureInfo", false, loader);
            Class<?> sub = Class.forName(prefix + "Subspecies", false, loader);
            Class<?> variant = Class.forName(prefix + "Variant", false, loader);
            subspecies = info.getField("subspecies");
            variants = sub.getField("variants");
            speciesTitle = info.getMethod("getTitle");
            subspeciesTitle = sub.getMethod("getTitle");
            variantTitle = variant.getMethod("getTitle");
        }

        static VariantCatalog load() {
            try {
                return new VariantCatalog();
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
                return null;
            }
        }

        String speciesTitle(Object info) throws ReflectiveOperationException {
            return (String) speciesTitle.invoke(info);
        }

        VariantSelection resolve(Object info, Entry entry) throws ReflectiveOperationException {
            if (info == null) return null;
            Object sub = ((Map<?, ?>) subspecies.get(info)).get(entry.subspecies);
            if (sub == null) return null;
            Object variant = ((Map<?, ?>) variants.get(sub)).get(entry.variant);
            // Normal mobs use index zero even when the variant map has no explicit entry.
            if (variant == null && entry.variant != 0) return null;
            String name = variant == null ? "" : (String) variantTitle.invoke(variant);
            if (name == null || name.isEmpty()) name = (String) subspeciesTitle.invoke(sub);
            if (name == null || name.isEmpty()) name = ScriptedDropPlugin.variantName("");
            return new VariantSelection(entry.subspecies, entry.variant, name);
        }
    }

    private static final class VariantReader {
        private final Class<?> creature;
        private final Method subspeciesIndex;
        private final Method variantIndex;
        private final Method subspeciesName;
        private final Method variantName;
        private final DataParameter<Byte> syncedSubspecies;
        private final DataParameter<Byte> syncedVariant;

        private VariantReader() throws ReflectiveOperationException {
            creature = Class.forName("com.lycanitesmobs.core.entity.BaseCreatureEntity", false,
                    TargetedMobDrops.class.getClassLoader());
            subspeciesIndex = creature.getMethod("getSubspeciesIndex");
            variantIndex = creature.getMethod("getVariantIndex");
            subspeciesName = creature.getMethod("getSubspeciesName");
            variantName = creature.getMethod("getVariantName");
            syncedSubspecies = byteParameter(creature, "SUBSPECIES");
            syncedVariant = byteParameter(creature, "VARIANT");
        }

        @SuppressWarnings("unchecked")
        private static DataParameter<Byte> byteParameter(Class<?> creature, String name) throws ReflectiveOperationException {
            Field field = creature.getDeclaredField(name);
            field.setAccessible(true);
            return (DataParameter<Byte>) field.get(null);
        }

        static VariantReader load() {
            try {
                return new VariantReader();
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
                return null;
            }
        }

        VariantSelection read(EntityLivingBase entity) throws ReflectiveOperationException {
            if (!creature.isInstance(entity)) return null;
            int subspecies = (Integer) subspeciesIndex.invoke(entity);
            int variant = (Integer) variantIndex.invoke(entity);
            if (subspecies < 0 || variant < 0) return null;
            // The getter returns zero when a synced variant is still unknown locally.
            if (entity.world.isRemote && (entity.getDataManager().get(syncedSubspecies) != subspecies
                    || entity.getDataManager().get(syncedVariant) != variant)) return null;
            String name = (String) variantName.invoke(entity);
            if (name == null || name.isEmpty()) name = (String) subspeciesName.invoke(entity);
            if (name == null || name.isEmpty()) name = ScriptedDropPlugin.variantName("");
            return new VariantSelection(subspecies, variant, name);
        }
    }

    private static final class VariantSelection {
        final int subspecies;
        final int variant;
        final String name;

        VariantSelection(int subspecies, int variant, String name) {
            this.subspecies = subspecies;
            this.variant = variant;
            this.name = name;
        }
    }
}
