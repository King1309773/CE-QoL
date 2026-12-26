package dev.rlcraftceaddons.ceqol.compat.drops;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import dev.rlcraftceaddons.ceqol.config.Feature;
import jeresources.api.drop.LootDrop;
import jeresources.compatibility.JERAPI;
import jeresources.jei.JEIConfig;
import jeresources.jei.mob.MobCategory;
import jeresources.jei.mob.MobWrapper;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeCategory;
import net.minecraft.item.ItemStack;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.IRecipeRegistry;
import mezz.jei.api.ISubtypeRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.ingredients.IModIngredientRegistration;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.event.ConfigChangedEvent.PostConfigChangedEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@JEIPlugin
public final class ScriptedDropPlugin implements IModPlugin {
    private static final Logger LOG = LogManager.getLogger("CE QoL Scripted Drops");
    private static final String LYCANITES_TEXT = "ceqol.lycanites_drops.";
    static final String NATIVE_SOURCE = LYCANITES_TEXT + "source";
    private static final String LOOT_TABLE_SOURCE = "ceqol.loot_table_drops.source";
    private static ScriptedDropPlugin configListener;

    private WeakReference<IRecipeRegistry> populated = new WeakReference<>(null);
    private LycanitesEggs lycanitesEggs;
    private MobEggLookup mobEggLookup;
    private boolean liveFocusRegistered;
    private Map<EntityLivingBase, List<MobDropPage.Row>> lootTableDrops = Collections.emptyMap();
    private Map<ResourceLocation, List<LycanitesNativeDrops.Rule>> nativeDrops = Collections.emptyMap();
    private final Map<Integer, List<MobWrapper>> pagesByCapacity = new HashMap<>();
    private List<MobWrapper> visiblePages = Collections.emptyList();
    private int visibleCapacity;

    @Override
    public void registerItemSubtypes(ISubtypeRegistry registry) {
        if (!Loader.isModLoaded("jeresources") || !Loader.isModLoaded("lycanitesmobs")) return;
        lycanitesEggs = LycanitesEggs.load();
        if (lycanitesEggs != null) lycanitesEggs.registerSubtypes(registry);
    }

    @Override
    public void registerIngredients(IModIngredientRegistration registry) {
        if (!Feature.LYCANITES_DROPS.enabled()
                || !Loader.isModLoaded("jeresources") || !Loader.isModLoaded("lycanitesmobs")) return;
        try {
            LiveVariantFocus.register(registry);
            liveFocusRegistered = true;
        } catch (RuntimeException | LinkageError failure) {
            LOG.warn("Could not register the live Lycanites variant focus", failure);
        }
    }

    @Override
    public void register(IModRegistry registry) {
        try {
            DropViewer.ingredients(java.util.Objects.requireNonNull(registry.getIngredientRegistry()));
        } catch(RuntimeException | LinkageError incompatible) {
            dev.rlcraftceaddons.ceqol.client.tools.DropShortcut.unavailableIngredients();
            LOG.warn("CE QoL cannot read HEI/JEI item variants. Using the item registry.",incompatible);
        }
        if (!Loader.isModLoaded("jeresources")) return;
        mobEggLookup = new MobEggLookup(lycanitesEggs);
        registry.addRecipeRegistryPlugin(mobEggLookup);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        DropViewer.attach(runtime);
        if (!Loader.isModLoaded("jeresources")) return;
        IRecipeRegistry registry = runtime.getRecipeRegistry();
        if (populated.get() == registry) {
            installShortcut(runtime);
            return;
        }
        populated = new WeakReference<>(registry);
        // A reload can remove all supplemental rows. Release old preview entities even then.
        pagesByCapacity.clear();
        visiblePages = Collections.emptyList();
        visibleCapacity = 0;

        lootTableDrops = Collections.emptyMap();
        if (Feature.LOOT_TABLE_DROPS.enabled() && Loader.isModLoaded("loottweaker")) {
            try {
                lootTableDrops = LootTableDropCounts.correct(registry);
            } catch (RuntimeException | LinkageError failure) {
                LOG.warn("Could not verify JER loot-pool counts", failure);
            }
        }
        if (mobEggLookup != null) {
            try {
                mobEggLookup.index(registry);
            } catch (RuntimeException | LinkageError failure) {
                LOG.warn("Could not index JER mobs by spawn egg", failure);
            }
        }
        nativeDrops = lycanitesEggs == null || !Feature.LYCANITES_DROPS.enabled()
                ? Collections.emptyMap() : LycanitesNativeDrops.read();
        installShortcut(runtime);
        if (nativeDrops.isEmpty() && lootTableDrops.isEmpty() && !scriptedDropsEnabled()) return;
        updatePages(registry);
        prepareFirstLayout(registry);
        if (configListener != this) {
            if (configListener != null) MinecraftForge.EVENT_BUS.unregister(configListener);
            MinecraftForge.EVENT_BUS.register(this);
            configListener = this;
        }
    }

    // Resolve the shared JEI layout classes while recipes are being registered.
    // Use just one of our own pages. Never open a screen or retain JEI's mutable layout.
    private void prepareFirstLayout(IRecipeRegistry registry) {
        if (visiblePages.isEmpty()) return;
        try {
            IRecipeCategory<?> category = registry.getRecipeCategory(JEIConfig.MOB);
            if (!(category instanceof MobCategory)) return;
            MobWrapper page = visiblePages.get(0);
            LootDrop[] drops = page.getDrops();
            if (drops.length == 0 || drops[0].getDrops().isEmpty()) return;
            ItemStack output = drops[0].getDrops().get(0);
            if (output.isEmpty()) return;
            IFocus<ItemStack> focus = registry.createFocus(IFocus.Mode.OUTPUT, output.copy());
            registry.createRecipeLayoutDrawable((MobCategory) category, page, focus);
        } catch (RuntimeException | LinkageError unavailable) {
            LOG.debug("Deferring mob layout creation until the first lookup", unavailable);
        }
    }

    private void installShortcut(IJeiRuntime runtime) {
        TargetedMobDrops lookup = new TargetedMobDrops(runtime, lycanitesEggs,
                liveFocusRegistered ? nativeDrops : Collections.emptyMap());
        MobDropLookupShortcut.install(lookup::open, lookup::reopen, lookup::recentName, lookup::isKnownVariant);
    }

    private static boolean scriptedDropsEnabled() {
        return Feature.SCRIPTED_DROPS.enabled() && Loader.isModLoaded("crafttweaker");
    }

    @SubscribeEvent
    public void onJERConfigChanged(PostConfigChangedEvent event) {
        if (!"jeresources".equals(event.getModID())) return;
        IRecipeRegistry registry = populated.get();
        if (registry != null) updatePages(registry);
    }

    private void updatePages(IRecipeRegistry registry) {
        try {
            int capacity = MobDropPage.capacity();
            if (capacity == visibleCapacity) return;
            List<MobWrapper> pages = pagesByCapacity.get(capacity);
            if (pages == null) {
                pages = new ArrayList<>();
                if (scriptedDropsEnabled()) {
                    pages.addAll(CraftTweakerDrops.addTo(registry, lycanitesEggs));
                }
                for (Map.Entry<EntityLivingBase, List<MobDropPage.Row>> entry : lootTableDrops.entrySet()) {
                    EntityLivingBase mob = entry.getKey();
                    MobDropPage.register(registry, pages, mob, EntityList.getKey(mob), lycanitesEggs,
                            entry.getValue(), LOOT_TABLE_SOURCE);
                }
                addNativePages(registry, pages);
                pagesByCapacity.put(capacity, pages);
            } else {
                for (MobWrapper page : pages) registry.unhideRecipe(page, JEIConfig.MOB);
            }
            for (MobWrapper page : visiblePages) registry.hideRecipe(page, JEIConfig.MOB);
            visiblePages = pages;
            visibleCapacity = capacity;
        } catch (RuntimeException | LinkageError failure) {
            LOG.warn("Could not refresh supplemental mob drop pages", failure);
        }
    }

    private void addNativePages(IRecipeRegistry registry, List<MobWrapper> pages) {
        if (nativeDrops.isEmpty() || registry.getRecipeCategory(JEIConfig.MOB) == null) return;
        World previewWorld = JERAPI.getInstance().getWorld();
        int previousPages = pages.size();
        int count = 0;
        for (Map.Entry<ResourceLocation, List<LycanitesNativeDrops.Rule>> entry : nativeDrops.entrySet()) {
            ResourceLocation id = entry.getKey();
            try {
                Entity mob = EntityList.createEntityByIDFromName(id, previewWorld);
                if (!(mob instanceof EntityLivingBase)) continue;
                List<MobDropPage.Row> rows = new ArrayList<>(entry.getValue().size());
                for (LycanitesNativeDrops.Rule rule : entry.getValue()) rows.add(nativeRow(rule));
                MobDropPage.register(registry, pages, (EntityLivingBase) mob, id, lycanitesEggs, rows,
                        NATIVE_SOURCE);
                count += rows.size();
            } catch (RuntimeException | LinkageError failure) {
                LOG.warn("Could not index Lycanites drops for {}", id, failure);
            }
        }
        LOG.info("Indexed {} Lycanites drop rows across {} HEI/JEI pages", count, pages.size() - previousPages);
    }

    static MobDropPage.Row nativeRow(LycanitesNativeDrops.Rule rule) {
        List<String> conditions = new ArrayList<>();
        conditions.add(LYCANITES_TEXT + "wild");
        if (rule.hasBurningAlternative) conditions.add(LYCANITES_TEXT + (rule.burning ? "burning" : "not_burning"));
        if (rule.adultOnly) conditions.add(LYCANITES_TEXT + "adult");
        if (rule.looting) conditions.add(LYCANITES_TEXT + "looting");
        if (rule.variantMultiplier) conditions.add(LYCANITES_TEXT + "variant");
        LootDrop drop = new LootDrop(rule.item, rule.min, rule.max, rule.chance, 0);
        return rule.restriction == LycanitesNativeDrops.DropRestriction.ANY
                ? new MobDropPage.Row(drop, conditions)
                : new MobDropPage.Row(drop, conditions, tooltip -> addDropRestriction(rule.restriction, tooltip));
    }

    private static void addDropRestriction(LycanitesNativeDrops.DropRestriction restriction, List<String> tooltip) {
        if (restriction.subspecies != null) {
            tooltip.add(I18n.format(LYCANITES_TEXT + "required_subspecies", variantName(restriction.subspecies)));
        }
        if (!restriction.variants.isEmpty()) {
            List<String> names = new ArrayList<>(restriction.variants.size());
            for (String variant : restriction.variants) names.add(variantName(variant));
            String options = String.join(" " + I18n.format(LYCANITES_TEXT + "name_separator") + " ", names);
            tooltip.add(I18n.format(LYCANITES_TEXT + "required_variant", options));
        }
    }

    static String variantName(String name) {
        if (name.isEmpty()) return I18n.format(LYCANITES_TEXT + "normal");
        String key = "subspecies." + name + ".name";
        return I18n.hasKey(key) ? I18n.format(key) : name;
    }
}
