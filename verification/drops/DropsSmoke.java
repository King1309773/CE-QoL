package smoke;

import crafttweaker.CraftTweakerAPI;
import crafttweaker.api.entity.IEntityDefinition;
import crafttweaker.api.entity.IEntityDrop;
import crafttweaker.api.minecraft.CraftTweakerMC;
import dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen;
import dev.rlcraftceaddons.ceqol.client.UnifiedHudEditor;
import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.sdtemperaturehud.client.layout.HudBounds;
import jeresources.api.drop.LootDrop;
import jeresources.config.Settings;
import jeresources.jei.JEIConfig;
import jeresources.jei.mob.MobWrapper;
import jeresources.util.Font;
import mezz.jei.Internal;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IRecipeRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.gui.IGuiIngredient;
import mezz.jei.api.gui.ITooltipCallback;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.config.KeyBindings;
import mezz.jei.gui.ingredients.GuiIngredientGroup;
import mezz.jei.gui.recipes.IRecipeGuiLogic;
import mezz.jei.gui.recipes.RecipeLayout;
import mezz.jei.gui.recipes.RecipesGui;
import mezz.jei.input.ClickedIngredient;
import mezz.jei.input.IClickedIngredient;
import mezz.jei.input.IShowsRecipeFocuses;
import mezz.jei.input.InputHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.event.ConfigChangedEvent.PostConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.input.Keyboard;

import javax.imageio.ImageIO;
import java.awt.Rectangle;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Mod(modid = "dropssmoke", name = "CE QoL mob drops smoke test", version = "test", clientSideOnly = true)
@JEIPlugin
public final class DropsSmoke implements IModPlugin {
    private static final String DRAGON = "srparasites:sim_dragone";
    private static final String ZOMBIE = "minecraft:zombie";
    private static final String SKELETON = "minecraft:skeleton";
    private static final String CREEPER = "minecraft:creeper";
    private static final String BLAZE = "minecraft:blaze";
    private static final String CINCINNASITE = "betternether:cincinnasite";
    private static final String MAKA = "lycanitesmobs:maka";
    private static final String MAKA_ALPHA = "lycanitesmobs:makaalpha";
    private static final String BARGHEST = "lycanitesmobs:barghest";
    private static final String DAWON = "lycanitesmobs:dawon";
    private static final String DIAMOND = "minecraft:diamond";
    private static final String AEGIS = "lycanitesmobs:aegis";
    private static final String ETHERIUM_SCRAP = "contenttweaker:etheriumscraps";
    private static final String LEATHER = "minecraft:leather";
    private static final String RAW_MAKA_MEAT = "lycanitesmobs:raw_maka_meat";
    private static final String COOKED_MAKA_MEAT = "lycanitesmobs:cooked_maka_meat";
    private static final String TEXT = "ceqol.scripted_drops.";
    private static final String LYCANITES_TEXT = "ceqol.lycanites_drops.";
    private static IJeiRuntime runtime;
    private final HelpersSmoke helpers=Boolean.getBoolean("drops.helpers") ? new HelpersSmoke() : null;
    private int extrasStage, extrasTicks;
    private float extrasFog;

    private final List<String> failures = new ArrayList<>();
    private final FreeCamSmoke freeCam = Boolean.getBoolean("drops.checkFreeCam") ? new FreeCamSmoke() : null;
    private final HighlightBench profile = System.getProperty("drops.profile")==null ? null : new HighlightBench();
    private final MobHighlightsSmoke mobs = Boolean.getBoolean("drops.checkMobHighlights") ? new MobHighlightsSmoke() : null;
    private final ActionsSmoke actions = Boolean.getBoolean("drops.actions") ? new ActionsSmoke() : null;
    private GuiScreen parent;
    private int startupTicks;
    private int captureTicks;
    private int capture;
    private int capacity;
    private boolean targetWorldStarted;
    private int targetWorldTicks;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        if (freeCam != null) MinecraftForge.EVENT_BUS.register(freeCam);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime value) {
        runtime = value;
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (helpers!=null) {
            try { if (helpers.tick(mc)) finish(mc); }
            catch (Throwable ex) { ex.printStackTrace(); failures.add("helpers "+ex); finish(mc); }
            return;
        }
        if (extrasStage>0) {
            try { checkExtrasWorld(mc); }
            catch (Throwable ex) { ex.printStackTrace(); failures.add("client extras world "+ex); finish(mc); }
            return;
        }
        if (actions!=null) {
            try { if(actions.tick(mc))finish(mc); }
            catch(Throwable ex) { ex.printStackTrace(); failures.add("actions "+ex); finish(mc); }
            return;
        }
        if (profile != null) {
            try {
                if ("focus".equals(System.getProperty("drops.profile")) && profile.phase==0 &&
                        profile.ticks>=11 && mc.currentScreen!=null) {
                    checkClientTools();
                    checkTypeScreen(mc);
                }
                if (profile.tick(mc)) finish(mc);
            }
            catch(Throwable ex) {ex.printStackTrace(); failures.add("profile "+ex); finish(mc);}
            return;
        }
        if (mobs != null) {
            try {
                if (mobs.tick(mc)) finish(mc);
            } catch (Throwable failure) {
                failures.add("mob highlights " + failure);
                failure.printStackTrace();
                finish(mc);
            }
            return;
        }
        if (freeCam != null) {
            try {
                if (freeCam.tick(mc)) finish(mc);
            } catch (Throwable failure) {
                failures.add("freecam: " + failure);
                failure.printStackTrace();
                finish(mc);
            }
            return;
        }
        if (runtime == null) return;
        if (targetWorldStarted) {
            if (mc.world != null && mc.player != null && mc.isSingleplayer()
                    && mc.currentScreen == null && ++targetWorldTicks > 10) {
                if (Boolean.getBoolean("drops.checkFavoritesRestart")) {
                    run("drop favorites reopen after restart with empty recents",
                            () -> checkRecentQueries(mc, Keyboard.KEY_NONE));
                } else {
                    run("in-world shortcut opens the JER page for the mob under the crosshair", () -> checkTargetShortcut(mc));
                }
                finish(mc);
            }
            return;
        }
        if (mc.currentScreen == null || ++startupTicks < 12) return;

        try {
            if (capture == 0) {
                if (Boolean.getBoolean("drops.checkExtras")) {
                    run("Client extras UI", () -> checkExtrasPage(mc));
                    run("Client extras search", () -> checkExtrasSearch());
                    run("Client extras tooltip and biome", () -> checkExtrasItems());
                    if (Boolean.getBoolean("drops.noDebris") && failures.isEmpty()) {
                        require(mc.gameSettings.getSoundLevel(net.minecraft.util.SoundCategory.MASTER)==0,"not muted");
                        mc.gameSettings.pauseOnLostFocus=false;
                        mc.mouseHelper=new net.minecraft.util.MouseHelper() {
                            @Override public void grabMouseCursor() {}
                            @Override public void ungrabMouseCursor() {}
                            @Override public void mouseXYChange() { deltaX=deltaY=0; }
                        };
                        net.minecraft.world.WorldSettings world=new net.minecraft.world.WorldSettings(6953L,
                                net.minecraft.world.GameType.CREATIVE,false,false,net.minecraft.world.WorldType.FLAT);
                        world.setGeneratorOptions("3;minecraft:bedrock;1;");
                        extrasStage=1;
                        mc.launchIntegratedServer("ceqol-extras-"+System.currentTimeMillis(),"CE QoL extras",world);
                        return;
                    }
                    finish(mc);
                    return;
                }
                if (Boolean.getBoolean("drops.checkShortcutConflicts")) {
                    run("Tab shortcut conflict review", () -> checkShortcuts(mc));
                    finish(mc);
                    return;
                }
                if (Boolean.getBoolean("drops.checkClientTools")) {
                    run("CE QoL tool import and live client precedence", this::checkClientTools);
                    finish(mc);
                    return;
                }
                String sharedSettings = System.getProperty("drops.checkSharedSettings");
                if (sharedSettings != null) {
                    run("shared helper settings " + sharedSettings,
                            () -> SharedSettingsSmoke.check(mc, sharedSettings));
                    finish(mc);
                    return;
                }
                if (Boolean.getBoolean("drops.checkFavoritesRestart")) {
                    checkTargetShortcutOrFinish(mc);
                    return;
                }
                parent = mc.currentScreen;
                capacity = Settings.ITEMS_PER_ROW * Settings.ITEMS_PER_COLUMN;
                if (Boolean.getBoolean("drops.supplementsDisabled")) {
                    run("base JER skeleton drop remains visible", this::checkVanillaOutput);
                    run("scripted, Lycanites and LootTweaker supplements are disabled", this::checkDisabledSupplements);
                    finish(mc);
                    return;
                }
                System.out.println("DROPS_SMOKE_GRID " + Settings.ITEMS_PER_ROW + "x" + Settings.ITEMS_PER_COLUMN);
                run("dragon R and real five-rule pages", this::checkDragon);
                run("zombie U isolates script and base pages", () -> checkEgg(
                        ZOMBIE, rule("contenttweaker:ember", 1, 5), item("minecraft:rotten_flesh", 0)));
                run("skeleton U isolates script and base pages", () -> checkEgg(
                        SKELETON, rule("contenttweaker:ember", 1, 5), item("minecraft:bone", 0)));
                run("base skeleton bone R", this::checkVanillaOutput);
                run("LootTweaker cincinnasite R shows Blaze and quantity", () -> checkBlazeDrop(IFocus.Mode.OUTPUT));
                run("LootTweaker Blaze egg U shows cincinnasite and vanilla rod", () -> checkBlazeDrop(IFocus.Mode.INPUT));
                run("same item with two rules and player-only tooltip", this::checkRepeat);
                run("Lycanites Maka drop R", this::checkMakaOutput);
                run("Lycanites Maka egg U", () -> checkLycanitesEgg(MAKA, makaRules()));
                run("Lycanites Maka Alpha egg U", () -> checkLycanitesEgg(
                        MAKA_ALPHA, rule("minecraft:flint", 1, 34)));
                run("Lycanites eggs are distinct in the HEI item list", this::checkLycanitesItemList);
                run("untagged Lycanites egg has no mob pages", this::checkUntaggedLycanitesEgg);
                run("native Maka egg U", () -> checkNativeMakaUses(MAKA, 2));
                run("native Maka Alpha egg U", () -> checkNativeMakaUses(MAKA_ALPHA, 3));
                run("native Maka and Maka Alpha leather R", () -> checkNativeMakaOutput(LEATHER, ""));
                run("native Maka and Maka Alpha raw meat R", () -> checkNativeMakaOutput(RAW_MAKA_MEAT, "not_burning"));
                run("native Maka and Maka Alpha cooked meat R", () -> checkNativeMakaOutput(COOKED_MAKA_MEAT, "burning"));
                run("native-only Barghest egg U", this::checkNativeBarghestUses);
                run("Dawon egg U includes both variant-only diamond rules", this::checkDawonUses);
                run("diamond R includes both Dawon variants", this::checkDawonOutput);
                run("Silverlaw Aegis duplicate rules keep independent slots", this::checkAegisOutput);
                if (Boolean.getBoolean("drops.checkTradesAndPack")) {
                    run("librarian trades", DropsSmoke::checkLibrarian);
                    run("VintageFix language paths", DropsSmoke::checkLanguagePaths);
                }
                if ("zh_cn".equalsIgnoreCase(mc.getLanguageManager().getCurrentLanguage().getLanguageCode())) {
                    run("Chinese WAILA configure format", () ->
                            checkTranslation("screen.button.configureformat", "配置显示内容..."));
                    run("Chinese Smooth Font quality", () ->
                            checkTranslation("smoothfont.config.menu.performanceMode", "渲染质量"));
                }
                if (failures.isEmpty() && capacity > 4) {
                    run("live 2x2 grid and restored grid", this::checkGridChange);
                    run("live grid splits and restores native Maka pages", this::checkNativeMakaGridChange);
                }
                run("named HUD panels and one-pixel keys with v4 GUI resources", () -> checkHudKeys(mc));
                if (Boolean.getBoolean("drops.checkNewFeatures")) {
                    run("item temperature details and plain inventory tooltip", DropsSmoke::checkTemperatureDetails);
                }
                if (!failures.isEmpty()) {
                    finish(mc);
                    return;
                }
                if (System.getProperty("drops.captures") == null) {
                    checkFontsIfRequested(mc);
                    checkTargetShortcutOrFinish(mc);
                    return;
                }
                openWithKey(IFocus.Mode.INPUT, egg(ZOMBIE));
                capture = 1;
                return;
            }
            if (++captureTicks < 14) return;
            if (capture == 1) {
                save(mc, "zombie-egg-uses");
                openWithKey(IFocus.Mode.OUTPUT, item("contenttweaker:blood_bar", 0));
            } else if (capture == 2) {
                save(mc, "assimilated-dragon-drop");
                openNativeMakaForCapture();
            } else if (capture == 3) {
                save(mc, "maka-egg-uses");
                openWithKey(IFocus.Mode.OUTPUT, item(COOKED_MAKA_MEAT, 0));
            } else if (capture == 4) {
                save(mc, "maka-native-cooked-drop");
                openWithKey(IFocus.Mode.INPUT, lycanitesEgg(DAWON));
            } else {
                save(mc, "dawon-egg-uses");
                checkFontsIfRequested(mc);
                checkTargetShortcutOrFinish(mc);
                return;
            }
            capture++;
            captureTicks = 0;
            return;
        } catch (Throwable failure) {
            failures.add("fixture: " + failure);
            failure.printStackTrace();
        }
        finish(mc);
    }

    private void checkFontsIfRequested(Minecraft mc) {
        if (!Boolean.getBoolean("drops.checkJerFonts")) return;
        run("JER fonts measure text without changing Minecraft's active Unicode flag", () -> {
            boolean unicode = mc.fontRenderer.getUnicodeFlag();
            int normal = Font.normal.getStringWidth("骨头 Bone");
            require(normal > 0 && mc.fontRenderer.getUnicodeFlag() == unicode,
                    "JER normal font changed the Unicode flag or returned a nonpositive width");
            int small = Font.small.getStringWidth("骨头 Bone");
            require(small > 0 && mc.fontRenderer.getUnicodeFlag() == unicode,
                    "JER small font changed the Unicode flag or returned a nonpositive width");
            System.out.println("DROPS_SMOKE_JER_FONTS_PASS unicode=" + unicode + " normal=" + normal + " small=" + small);
        });
    }

    private void checkTargetShortcutOrFinish(Minecraft mc) {
        if (!Boolean.getBoolean("drops.checkNewFeatures")) {
            finish(mc);
            return;
        }
        targetWorldStarted = true;
        WorldSettings settings = new WorldSettings(874351L, GameType.SURVIVAL, false, false, WorldType.FLAT);
        settings.setGeneratorOptions("3;minecraft:bedrock;1;");
        mc.launchIntegratedServer("ceqol-drop-shortcut-" + System.currentTimeMillis(), "CE QoL crosshair test", settings);
    }

    private void checkTargetShortcut(Minecraft mc) throws Exception {
        KeyBinding binding = Arrays.stream(mc.gameSettings.keyBindings)
                .filter(key -> "key.ceqol.mob_drops".equals(key.getKeyDescription()))
                .findFirst().orElseThrow(() -> new AssertionError("Mob drop shortcut not registered"));
        require(binding.getKeyCodeDefault() == Keyboard.KEY_NONE, "Mob drop shortcut should start unbound");
        int previousKey = binding.getKeyCode();
        KeyModifier previousModifier = binding.getKeyModifier();
        RayTraceResult previousHit = mc.objectMouseOver;
        int testKey = Keyboard.KEY_F8;
        while (testKey < 255 && keyUsed(mc.gameSettings.keyBindings, testKey)) testKey++;
        require(testKey < 255, "No unused code for the synthetic key press");
        binding.setKeyModifierAndCode(KeyModifier.NONE, testKey);
        KeyBinding.resetKeyBindingArrayAndHash();
        try {
            mc.objectMouseOver = null;
            pressLookupKey(testKey);
            require(mc.currentScreen == null, "A missed ray trace opened a screen");
            if (Boolean.getBoolean("drops.checkLookupFeedback")) checkLookupFeedback(mc, "no_target");
            mc.objectMouseOver = new RayTraceResult(new EntityArmorStand(mc.world));
            pressLookupKey(testKey);
            require(mc.currentScreen == null, "A target without a registered drop page opened a screen");
            if (Boolean.getBoolean("drops.checkLookupFeedback")) {
                checkLookupFeedback(mc, "no_page");
                checkTemperatureComparison();
            }

            checkTarget(mc, testKey, SKELETON, egg(SKELETON));
            checkTarget(mc, testKey, MAKA, lycanitesEgg(MAKA));
            checkTarget(mc, testKey, MAKA_ALPHA, lycanitesEgg(MAKA_ALPHA));
            if (Boolean.getBoolean("drops.checkTargetVariant") || Boolean.getBoolean("drops.checkRecentQueries")) {
                int generalPages = registry().getRecipeWrappers(category()).size();
                checkTargetVariant(mc, testKey, 1, "scarlet");
                checkTargetVariant(mc, testKey, 2, "azure");
                checkTargetVariant(mc, testKey, 0, null);
                checkUnknownTargetVariant(mc, testKey);
                IFocus<ItemStack> eggFocus = registry().createFocus(IFocus.Mode.INPUT, lycanitesEgg(DAWON));
                IFocus<ItemStack> diamondFocus = registry().createFocus(IFocus.Mode.OUTPUT, item(DIAMOND, 0));
                checkDawonVariants(mobPages(eggFocus), eggFocus);
                checkDawonVariants(mobPages(diamondFocus), diamondFocus);
                require(generalPages == registry().getRecipeWrappers(category()).size(), "Live focus added global JER pages");
                System.out.println("DROPS_SMOKE_CROSSHAIR_VARIANTS_PASS scarlet=true azure=true normal=true unknownFallback=true genericUandR=true");
            }
            if (Boolean.getBoolean("drops.checkRecentQueries")) checkRecentQueries(mc, testKey);

            Feature shortcut = Feature.valueOf("MOB_DROP_LOOKUP_SHORTCUT");
            Method activate = Feature.class.getDeclaredMethod("activate", boolean.class);
            activate.setAccessible(true);
            boolean enabled = shortcut.enabled();
            activate.invoke(shortcut, false);
            try {
                pressLookupKey(testKey);
                require(mc.currentScreen == null, "The disabled shortcut opened a screen");
            } finally {
                activate.invoke(shortcut, enabled);
            }
        } finally {
            binding.setKeyModifierAndCode(previousModifier, previousKey);
            KeyBinding.resetKeyBindingArrayAndHash();
            mc.objectMouseOver = previousHit;
        }
    }

    private static void checkLookupFeedback(Minecraft mc, String key) throws Exception {
        Class<?> hud = net.minecraft.client.gui.GuiIngame.class;
        Field message = net.minecraftforge.fml.relauncher.ReflectionHelper.findField(hud, "overlayMessage", "field_73838_g");
        String expected = I18n.format("ceqol.mob_lookup." + key);
        String actual = TextFormatting.getTextWithoutFormattingCodes((String) message.get(mc.ingameGUI));
        require(I18n.hasKey("ceqol.mob_lookup." + key) && expected.equals(actual),
                "Expected action-bar message " + expected + ", got " + actual);
    }

    private static void checkTemperatureComparison() throws Exception {
        Class<?> hooks = Class.forName("dev.rlcraftceaddons.sdtemperaturehud.client.ItemTemperatureTooltip");
        Method append = hooks.getDeclaredMethod("appendArmorComparison", ItemStack.class, ItemStack.class, List.class);
        append.setAccessible(true);
        checkArmorDelta(append, item("simpledifficulty:ice_helmet", 0), item("simpledifficulty:wool_helmet", 0), "-4");

        ItemStack warm = item("minecraft:iron_helmet", 0);
        ItemStack cold = item("minecraft:iron_helmet", 0);
        Class<?> temperature = Class.forName("com.charles445.simpledifficulty.api.temperature.TemperatureUtil");
        Method setLining = temperature.getMethod("setArmorTemperatureTag", ItemStack.class, float.class);
        setLining.invoke(null, warm, 1.5F);
        setLining.invoke(null, cold, -0.5F);
        checkArmorDelta(append, warm, cold, "+2");

        Class<?> enchantments = Class.forName("com.charles445.simpledifficulty.api.SDEnchantments");
        net.minecraft.enchantment.Enchantment heating =
                (net.minecraft.enchantment.Enchantment) enchantments.getField("heating").get(null);
        net.minecraft.enchantment.Enchantment chilling =
                (net.minecraft.enchantment.Enchantment) enchantments.getField("chilling").get(null);
        require(heating != null && chilling != null, "The pack must register both temperature enchantments");
        warm.addEnchantment(heating, 1);
        cold.addEnchantment(heating, 1);
        cold.addEnchantment(chilling, 1);
        checkArmorDelta(append, warm, cold, "+6");

        Class<?> armor = Class.forName("com.charles445.simpledifficulty.temperature.ModifierArmor");
        Object modifier = armor.getConstructor().newInstance();
        Method influence = armor.getDeclaredMethod("checkArmorSlot", ItemStack.class);
        influence.setAccessible(true);
        float actual = (float) influence.invoke(modifier, warm) - (float) influence.invoke(modifier, cold);
        require(actual == 6, "SimpleDifficulty armor influence differs from the tooltip: " + actual);
        System.out.println("DROPS_SMOKE_TEMPERATURE_COMPARE_PASS base=-4 lining=+2 withEnchantments=+6");
    }

    private static void checkArmorDelta(Method append, ItemStack candidate, ItemStack worn, String delta) throws Exception {
        List<String> lines = new ArrayList<>();
        append.invoke(null, candidate, worn, lines);
        String expected = I18n.format("sdtemperaturehud.tooltip.replacement", delta);
        require(I18n.hasKey("sdtemperaturehud.tooltip.replacement") && lines.stream().anyMatch(line ->
                expected.equals(TextFormatting.getTextWithoutFormattingCodes(line))),
                "Missing replacement delta " + delta + ": " + lines);
    }

    private void checkTarget(Minecraft mc, int key, String id, ItemStack expectedEgg) throws Exception {
        Entity target = EntityList.createEntityByIDFromName(new ResourceLocation(id), mc.world);
        require(target != null, "Could not create crosshair target " + id);
        mc.objectMouseOver = new RayTraceResult(target);
        pressLookupKey(key);
        checkDisplayedSpecies(mc, id, expectedEgg);
        System.out.println("DROPS_SMOKE_TARGET_KEY " + id);
        ((RecipesGui) runtime.getRecipesGui()).close();
    }

    private void checkDisplayedSpecies(Minecraft mc, String id, ItemStack expectedEgg) throws Exception {
        RecipesGui gui = (RecipesGui) runtime.getRecipesGui();
        require(mc.currentScreen == gui, "Crosshair lookup did not open a recipe screen for " + id);
        IRecipeGuiLogic logic = (IRecipeGuiLogic) field(RecipesGui.class, "logic").get(gui);
        require(logic.getSelectedRecipeCategory() == category(), "Crosshair lookup did not select JER for " + id);
        List<RecipeLayout> shown = logic.getRecipeLayouts(0, 0, 0);
        require(!shown.isEmpty(), "Crosshair lookup opened an empty result for " + id);
        IFocus<?> focus = shown.get(0).getFocus();
        require(focus.getMode() == IFocus.Mode.INPUT && focus.getValue() instanceof ItemStack
                && ItemStack.areItemStacksEqual(expectedEgg, (ItemStack) focus.getValue()),
                "Crosshair lookup used the wrong egg focus for " + id);
        Field wrapper = field(RecipeLayout.class, "recipeWrapper");
        for (RecipeLayout layout : shown) {
            require(hasEntity((MobWrapper) wrapper.get(layout), id), "Crosshair lookup showed the wrong creature for " + id);
        }
        IFocus<ItemStack> eggFocus = registry().createFocus(IFocus.Mode.INPUT, (ItemStack) focus.getValue());
        List<MobWrapper> pages = mobPages(eggFocus);
        if (id.equals(SKELETON)) {
            require(pages.stream().anyMatch(page -> Arrays.stream(page.getDrops())
                    .anyMatch(drop -> drop.item.getItem() == Items.BONE)), "Skeleton shortcut missed bone drops");
        } else {
            int max = id.equals(MAKA) ? 2 : 3;
            Rule[] scripted = id.equals(MAKA) ? makaRules() : new Rule[]{rule("minecraft:flint", 1, 34)};
            checkNativeSlot(pages, id, eggFocus, COOKED_MAKA_MEAT, max, "burning", scripted);
            for (Rule rule : scripted) checkRuleOnPage(pages, id, eggFocus, rule);
        }
    }

    private void checkTargetVariant(Minecraft mc, int key, int variantIndex, String color) throws Exception {
        Entity target = targetDawon(mc, variantIndex, variantIndex);
        mc.objectMouseOver = new RayTraceResult(target);
        pressLookupKey(key);
        checkDisplayedVariant(mc, variantIndex, color);
        System.out.println("DROPS_SMOKE_CROSSHAIR_VARIANT " + (color == null ? "normal" : color)
                + " diamonds=" + (color == null ? 0 : 1));
        ((RecipesGui) runtime.getRecipesGui()).close();
    }

    private void checkDisplayedVariant(Minecraft mc, int variantIndex, String color) throws Exception {
        RecipesGui gui = (RecipesGui) runtime.getRecipesGui();
        require(mc.currentScreen == gui, "Crosshair lookup did not open JER for Dawon variant " + variantIndex);
        IRecipeGuiLogic logic = (IRecipeGuiLogic) field(RecipesGui.class, "logic").get(gui);
        List<RecipeLayout> shown = logic.getRecipeLayouts(0, 0, 0);
        require(logic.getSelectedRecipeCategory() == category() && !shown.isEmpty(), "Dawon variant did not select JER");
        IFocus<?> focus = shown.get(0).getFocus();
        Object ingredient = focus.getValue();
        require(ingredient.getClass().getSimpleName().equals("LiveVariantFocus")
                        && (DAWON + "/0/" + variantIndex).equals(field(ingredient.getClass(), "id").get(ingredient)),
                "Wrong exact Dawon focus for variant " + variantIndex);
        List<MobWrapper> pages = mobPages(focus);
        require(!pages.isEmpty() && pages.stream().allMatch(page -> hasEntity(page, DAWON)), "Wrong Dawon species");
        ItemStack diamond = item(DIAMOND, 0);
        ItemStack quartz = item("minecraft:quartz", 0);
        if (color != null) {
            LootDrop[] firstPage = pages.get(0).getDrops();
            require(firstPage.length > 0 && ItemStack.areItemsEqual(firstPage[0].item, diamond),
                    "Dawon variant did not list the matched drop before common drops");
        }
        boolean commonFound = false;
        int diamonds = 0;
        for (int i = 0; i < pages.size(); i++) {
            RecipeLayout layout = layout(pages.get(i), focus);
            for (Map.Entry<Integer, ? extends IGuiIngredient<ItemStack>> entry
                    : layout.getItemStacks().getGuiIngredients().entrySet()) {
                IGuiIngredient<ItemStack> slot = entry.getValue();
                if (slot.isInput()) continue;
                if (matches(slot, quartz)) commonFound = true;
                if (!matches(slot, diamond)) continue;
                require(color != null, "Normal Dawon offered a variant-only diamond");
                List<String> lines = tooltip(layout, entry.getKey(), slot, diamond);
                String expected = I18n.format(LYCANITES_TEXT + "required_variant", I18n.format("subspecies." + color + ".name"));
                require(i == 0 && lines.contains(expected) && lines.contains(I18n.format(TEXT + "count", "1–2"))
                                && lines.contains(I18n.format(TEXT + "chance", "1")),
                        "Dawon variant page did not put its exact 1% diamond drop first: " + lines);
                diamonds++;
            }
        }
        require(commonFound && diamonds == (color == null ? 0 : 1), "Dawon variant did not keep common quartz and exact variant rows");
    }

    private void checkRecentQueries(Minecraft mc, int liveKey) throws Exception {
        KeyBinding binding = Arrays.stream(mc.gameSettings.keyBindings)
                .filter(key -> "key.ceqol.recent_mob_drops".equals(key.getKeyDescription()))
                .findFirst().orElseThrow(() -> new AssertionError("Recent mob drop shortcut not registered"));
        require(binding.getKeyCodeDefault() == Keyboard.KEY_NONE, "Recent mob drop shortcut should start unbound");
        int oldKey = binding.getKeyCode();
        KeyModifier oldModifier = binding.getKeyModifier();
        int key = Keyboard.KEY_F7;
        while (key < 255 && keyUsed(mc.gameSettings.keyBindings, key)) key++;
        require(key < 255, "No unused code for the recent lookup press");
        binding.setKeyModifierAndCode(KeyModifier.NONE, key);
        KeyBinding.resetKeyBindingArrayAndHash();
        try {
            if (Boolean.getBoolean("drops.checkFavoritesRestart")) {
                checkRestoredFavorites(mc, key);
                return;
            }
            checkTargetVariant(mc, liveKey, 2, "azure");
            checkTargetVariant(mc, liveKey, 1, "scarlet");
            mc.objectMouseOver = null;
            pressLookupKey(liveKey);
            require(mc.currentScreen == null, "A missed crosshair lookup opened a screen");

            GuiScreen recent = openRecentQueries(mc, key);
            List<?> entries = (List<?>) field(recent.getClass(), "entries").get(recent);
            require(entries.size() == 7, "Recent entries must exclude failed queries and deduplicate repeated variants");
            require(button(recent, 10).displayString.contains(I18n.format("subspecies.scarlet.name")),
                    "The newest lookup did not label the scarlet variant");
            require(button(recent, 11).displayString.contains(I18n.format("subspecies.azure.name")),
                    "Recent lookups did not distinguish the azure variant");
            click(recent, button(recent, 11));
            checkDisplayedVariant(mc, 2, "azure");
            ((RecipesGui) runtime.getRecipesGui()).close();
            require(mc.currentScreen == recent, "Closing the drop page did not return to recent lookups");
            mc.displayGuiScreen(null);
            recent = openRecentQueries(mc, key);
            require(button(recent, 10).displayString.contains(I18n.format("subspecies.scarlet.name")),
                    "Reopening a page from history reordered crosshair lookups");

            String mobCategory = category().getUid();
            List<MobWrapper> active = new ArrayList<>(mobPages(registry().createFocus(IFocus.Mode.INPUT, lycanitesEgg(DAWON))));
            require(!active.isEmpty(), "No Dawon drop pages to hide");
            try {
                for (MobWrapper page : active) registry().hideRecipe(page, mobCategory);
                click(recent, button(recent, 10));
                require(mc.currentScreen == recent, "Hidden recipes were reopened from a stale history entry");
                require(I18n.format("ceqol.mob_recent.no_page").equals(field(recent.getClass(), "feedback").get(recent)),
                        "Missing feedback when the recent drop page is no longer available");
            } finally {
                for (MobWrapper page : active) registry().unhideRecipe(page, mobCategory);
            }
            click(recent, button(recent, 10));
            checkDisplayedVariant(mc, 1, "scarlet");
            ((RecipesGui) runtime.getRecipesGui()).close();
            click(recent, button(recent, 13));
            checkDisplayedVariant(mc, 0, null);
            ((RecipesGui) runtime.getRecipesGui()).close();
            click(recent, button(recent, 14));
            checkDisplayedSpecies(mc, MAKA_ALPHA, lycanitesEgg(MAKA_ALPHA));
            ((RecipesGui) runtime.getRecipesGui()).close();
            System.out.println("DROPS_SMOKE_RECENT_LOOKUPS_PASS exactVariants=true species=true hiddenPages=true dedupe=true");
            if (Boolean.getBoolean("drops.checkFavorites")) saveFavorites(mc, recent);
        } finally {
            mc.displayGuiScreen(null);
            binding.setKeyModifierAndCode(oldModifier, oldKey);
            KeyBinding.resetKeyBindingArrayAndHash();
        }
    }

    private void saveFavorites(Minecraft mc, GuiScreen recent) throws Exception {
        require(mc.gameSettings.getSoundLevel(net.minecraft.util.SoundCategory.MASTER) == 0, "Favorites test must be muted");
        for (int id : new int[]{100, 101, 104}) {
            require("\u2606".equals(button(recent, id).displayString), "Fresh test favorite was already saved");
            click(recent, button(recent, id));
            require("\u2605".equals(button(recent, id).displayString), "Saving a favorite did not update the star");
        }
        click(recent, button(recent, 4));
        checkFavoritePages(mc, recent);
        System.out.println("DROPS_SMOKE_FAVORITES_SAVE_PASS exactVariants=true species=true");
    }

    private void checkRestoredFavorites(Minecraft mc, int key) throws Exception {
        require(mc.gameSettings.getSoundLevel(net.minecraft.util.SoundCategory.MASTER) == 0, "Favorites restart must be muted");
        mc.objectMouseOver = null;
        GuiScreen recent = openRecentQueries(mc, key);
        require(((List<?>) field(recent.getClass(), "entries").get(recent)).isEmpty(), "Recent lookups persisted after restart");
        click(recent, button(recent, 4));
        checkFavoritePages(mc, recent);

        click(recent, button(recent, 101));
        require(mc.currentScreen instanceof net.minecraft.client.gui.GuiYesNo, "Removing a favorite did not prompt");
        click(mc.currentScreen, button(mc.currentScreen, 1));
        require(mc.currentScreen == recent && button(recent, 11).displayString.contains(I18n.format("subspecies.azure.name")),
                "Canceling a removal changed favorites");
        click(recent, button(recent, 101));
        click(mc.currentScreen, button(mc.currentScreen, 0));
        require(mc.currentScreen == recent, "Confirming a removal did not return to favorites");
        mc.displayGuiScreen(null);
        GuiScreen reopened = openRecentQueries(mc, key);
        click(reopened, button(reopened, 4));
        require(((List<?>) field(reopened.getClass(), "favorites").get(reopened)).size() == 2,
                "The confirmed removal did not persist");
        click(reopened, button(reopened, 11));
        checkDisplayedSpecies(mc, MAKA_ALPHA, lycanitesEgg(MAKA_ALPHA));
        ((RecipesGui) runtime.getRecipesGui()).close();
        System.out.println("DROPS_SMOKE_FAVORITES_RESTART_PASS exactVariants=true species=true emptyRecents=true removal=true");
    }

    private void checkFavoritePages(Minecraft mc, GuiScreen recent) throws Exception {
        RecipesGui recipes = (RecipesGui) runtime.getRecipesGui();
        click(recent, button(recent, 10));
        checkDisplayedVariant(mc, 1, "scarlet");
        recipes.close();
        click(recent, button(recent, 11));
        checkDisplayedVariant(mc, 2, "azure");
        recipes.close();
        click(recent, button(recent, 12));
        checkDisplayedSpecies(mc, MAKA_ALPHA, lycanitesEgg(MAKA_ALPHA));
        recipes.close();
        require(mc.currentScreen == recent && !button(recent, 4).enabled, "Returning from HEI lost the favorites tab");
    }

    private static GuiScreen openRecentQueries(Minecraft mc, int key) {
        pressLookupKey(key);
        GuiScreen recent = mc.currentScreen;
        require(recent != null && recent.getClass().getSimpleName().equals("RecentMobDropScreen"),
                "The recent mob drop shortcut did not open its list");
        return recent;
    }

    private void checkUnknownTargetVariant(Minecraft mc, int key) throws Exception {
        mc.objectMouseOver = new RayTraceResult(targetDawon(mc, 0, 127));
        pressLookupKey(key);
        RecipesGui gui = (RecipesGui) runtime.getRecipesGui();
        require(mc.currentScreen == gui, "Unknown server variant did not open ordinary Dawon pages");
        IRecipeGuiLogic logic = (IRecipeGuiLogic) field(RecipesGui.class, "logic").get(gui);
        List<RecipeLayout> shown = logic.getRecipeLayouts(0, 0, 0);
        require(logic.getSelectedRecipeCategory() == category() && !shown.isEmpty(), "Unknown variant did not select JER");
        IFocus<?> focus = shown.get(0).getFocus();
        require(focus.getValue() instanceof ItemStack
                        && ItemStack.areItemStacksEqual(lycanitesEgg(DAWON), (ItemStack) focus.getValue()),
                "Unknown server variant was mistaken for the local normal variant");
        IFocus<ItemStack> eggFocus = registry().createFocus(IFocus.Mode.INPUT, (ItemStack) focus.getValue());
        checkDawonVariants(mobPages(eggFocus), eggFocus);
        gui.close();
    }

    @SuppressWarnings("unchecked")
    private static Entity targetDawon(Minecraft mc, int localVariant, int syncedVariant) throws Exception {
        Entity target = EntityList.createEntityByIDFromName(new ResourceLocation(DAWON), mc.world);
        require(target != null, "Could not create a Dawon test target");
        target.getClass().getMethod("setSubspecies", int.class).invoke(target, 0);
        target.getClass().getMethod("setVariant", int.class).invoke(target, localVariant);
        Class<?> creature = Class.forName("com.lycanitesmobs.core.entity.BaseCreatureEntity");
        net.minecraft.network.datasync.DataParameter<Byte> variant =
                (net.minecraft.network.datasync.DataParameter<Byte>) field(creature, "VARIANT").get(null);
        target.getDataManager().set(variant, (byte) syncedVariant);
        require(((Integer) target.getClass().getMethod("getVariantIndex").invoke(target)) == localVariant,
                "Dawon did not accept test variant " + localVariant);
        return target;
    }

    private static boolean keyUsed(KeyBinding[] bindings, int code) {
        return Arrays.stream(bindings).anyMatch(key -> key.getKeyCode() == code);
    }

    private static void pressLookupKey(int key) {
        KeyBinding.onTick(key);
        MinecraftForge.EVENT_BUS.post(new InputEvent.KeyInputEvent());
    }

    private static void checkTemperatureDetails() throws Exception {
        Class<?> hooks = Class.forName("dev.rlcraftceaddons.sdtemperaturehud.client.ItemTemperatureTooltip");
        Method append = hooks.getDeclaredMethod("appendDetails", ItemStack.class, List.class);
        append.setAccessible(true);
        checkTemperatureDetail(append, "simpledifficulty:ice_helmet", "worn", "-2");
        checkTemperatureDetail(append, "simpledifficulty:wool_helmet", "worn", "+2");
        checkTemperatureDetail(append, "minecraft:blaze_rod", "held", "+2");
    }

    private static void checkTemperatureDetail(Method append, String id, String kind, String amount) throws Exception {
        ItemStack stack = item(id, 0);
        String expected = I18n.format("sdtemperaturehud.tooltip." + kind, amount);
        List<String> plain = stack.getTooltip(null, net.minecraft.client.util.ITooltipFlag.TooltipFlags.NORMAL);
        require(plain.stream().noneMatch(line -> expected.equals(TextFormatting.getTextWithoutFormattingCodes(line))),
                "Temperature details appeared on an unshifted tooltip: " + id);
        List<String> details = new ArrayList<>();
        append.invoke(null, stack, details);
        require(details.stream().anyMatch(line -> expected.equals(TextFormatting.getTextWithoutFormattingCodes(line))),
                "Wrong temperature detail for " + id + ": " + details + ", expected " + expected);
    }

    private void checkDisabledSupplements() {
        for (ItemStack stack : Arrays.asList(item("contenttweaker:blood_bar", 0),
                item(RAW_MAKA_MEAT, 0), item(CINCINNASITE, 0))) {
            for (MobWrapper page : mobPages(registry().createFocus(IFocus.Mode.OUTPUT, stack))) {
                require(!page.getClass().getName().endsWith(".MobDropPage"),
                        "Supplemental page was registered for " + stack);
            }
        }
    }

    private void checkDragon() throws Exception {
        openWithKey(IFocus.Mode.OUTPUT, item("contenttweaker:blood_bar", 0));
        List<Rule> rules = new ArrayList<>();
        rules.add(new Rule("variedcommodities:orb_broken", 5, 1, 1, 50, false));
        rules.add(rule("contenttweaker:blood_bar", 4, 100));
        rules.add(rule("contenttweaker:filthy_soul_clump", 1, 100));
        rules.add(rule("contenttweaker:sentient_core", 1, 100));
        rules.add(rule("contenttweaker:hyper_ingot", 2, 100));

        Set<MobWrapper> pages = new LinkedHashSet<>();
        for (Rule rule : rules) {
            checkScriptRule(DRAGON, rule);
            IFocus<ItemStack> focus = registry().createFocus(IFocus.Mode.OUTPUT, rule.stack);
            List<MobWrapper> matches = new ArrayList<>();
            for (MobWrapper page : mobPages(focus)) {
                if (hasEntity(page, DRAGON) && hasRule(page, rule)) matches.add(page);
            }
            require(matches.size() == 1, "Expected one dragon page for " + rule.stack + ", got " + matches.size());
            checkSlot(matches.get(0), focus, rule);
            pages.add(matches.get(0));
        }
        int expectedPages = (rules.size() + capacity - 1) / capacity;
        require(pages.size() == expectedPages, "Expected " + expectedPages + " dragon page(s) for five rules, got " + pages.size());
        int rulesOnPages = 0;
        for (MobWrapper page : pages) {
            require(page.getDrops().length <= capacity, "Dragon page exceeds the configured grid");
            rulesOnPages += page.getDrops().length;
        }
        require(rulesOnPages == rules.size(), "Expected five visible dragon rules, got " + rulesOnPages);
        boolean registeredEgg = EntityList.ENTITY_EGGS.containsKey(new ResourceLocation(DRAGON));
        System.out.println("DROPS_SMOKE_DRAGON_STANDARD_EGG " + registeredEgg);
        if (registeredEgg) {
            ItemStack egg = egg(DRAGON);
            IFocus<ItemStack> focus = registry().createFocus(IFocus.Mode.INPUT, egg);
            List<MobWrapper> uses = mobPages(focus);
            require(uses.stream().allMatch(page -> hasEntity(page, DRAGON)), "Dragon egg returned another mob");
            require(uses.containsAll(pages), "Dragon egg did not return all dragon scripted pages");
            openWithKey(IFocus.Mode.INPUT, egg);
        }
    }

    private void checkEgg(String id, Rule rule, ItemStack vanillaOutput) throws Exception {
        checkScriptRule(id, rule);
        ItemStack egg = egg(id);
        IFocus<ItemStack> focus = registry().createFocus(IFocus.Mode.INPUT, egg);
        boolean scriptFound = false;
        boolean baseFound = false;
        for (MobWrapper page : mobPages(focus)) {
            require(hasEntity(page, id), "Wrong mob in " + id + " egg results: " + EntityList.getKey(page.getMob()));
            if (hasRule(page, rule)) {
                checkSlot(page, focus, rule);
                scriptFound = true;
            }
            for (LootDrop drop : page.getDrops()) {
                if (ItemStack.areItemsEqual(drop.item, vanillaOutput)) baseFound = true;
            }
        }
        require(scriptFound && baseFound, id + " U results script=" + scriptFound + ", base=" + baseFound);
        openWithKey(IFocus.Mode.INPUT, egg);
    }

    private void checkVanillaOutput() throws Exception {
        IFocus<ItemStack> focus = registry().createFocus(IFocus.Mode.OUTPUT, item("minecraft:bone", 0));
        for (MobWrapper page : mobPages(focus)) {
            if (!hasEntity(page, SKELETON)) continue;
            RecipeLayout layout = layout(page, focus);
            for (Map.Entry<Integer, ? extends IGuiIngredient<ItemStack>> slot : layout
                    .getItemStacks().getGuiIngredients().entrySet()) {
                if (slot.getValue().isInput() || !matches(slot.getValue(), focus.getValue())) continue;
                List<String> tooltip = tooltip(layout, slot.getKey(), slot.getValue(), focus.getValue());
                require(!tooltip.contains(I18n.format(TEXT + "source")), "Base JER output acquired script provenance");
                return;
            }
        }
        throw new AssertionError("Existing skeleton bone output is unavailable");
    }

    private void checkBlazeDrop(IFocus.Mode mode) throws Exception {
        ItemStack ore = item(CINCINNASITE, 0);
        ItemStack rod = new ItemStack(Items.BLAZE_ROD);
        ItemStack keyItem = mode == IFocus.Mode.INPUT ? egg(BLAZE) : ore;
        openWithKey(mode, keyItem);
        IFocus<ItemStack> focus = registry().createFocus(mode, keyItem);
        List<MobWrapper> pages = mobPages(focus);
        int oreSlots = 0, repeated = 0, conditional = 0;
        boolean rodFound = false;
        for (MobWrapper page : pages) {
            if (!hasEntity(page, BLAZE)) {
                require(mode != IFocus.Mode.INPUT, "Wrong mob in Blaze egg uses: " + EntityList.getKey(page.getMob()));
                continue;
            }
            RecipeLayout layout = layout(page, focus);
            for (Map.Entry<Integer, ? extends IGuiIngredient<ItemStack>> slot
                    : layout.getItemStacks().getGuiIngredients().entrySet()) {
                if (slot.getValue().isInput()) continue;
                if (matches(slot.getValue(), rod)) rodFound = true;
                if (!matches(slot.getValue(), ore)) continue;
                oreSlots++;
                List<String> lines = tooltip(layout, slot.getKey(), slot.getValue(), ore);
                System.out.println("DROPS_SMOKE_LOOT_TABLE " + mode + " " + lines);
                for (LootDrop drop : page.getDrops()) {
                    if (!ItemStack.areItemsEqual(drop.item, ore)) continue;
                    boolean playerKill = lines.contains(I18n.format("jer.playerKill.text"));
                    boolean looting = lines.stream().map(TextFormatting::getTextWithoutFormattingCodes)
                            .anyMatch(I18n.format("jer.affectedByLooting.text")::equals);
                    if (drop.minDrop == 1 && drop.maxDrop == 4 && drop.chance == 1F
                            && !playerKill && !looting
                            && (lines.contains("1-4") || lines.contains(I18n.format(TEXT + "count", "1–4")))) {
                        repeated++;
                    }
                    if (drop.minDrop == 0 && drop.maxDrop == 1 && playerKill && looting
                            && (lines.contains("0-1") || lines.contains(I18n.format(TEXT + "count", "0–1")))) {
                        conditional++;
                    }
                }
            }
        }
        require(oreSlots == 2 && repeated == 1 && conditional == 1,
                "Blaze cincinnasite pools for " + mode + ": slots=" + oreSlots
                        + ", repeated=" + repeated + ", conditional=" + conditional);
        require(mode != IFocus.Mode.INPUT || rodFound, "Missing vanilla blaze rod on Blaze egg uses");
    }

    private void checkMakaOutput() throws Exception {
        for (Rule rule : makaRules()) {
            checkScriptRule(MAKA, rule);
            openWithKey(IFocus.Mode.OUTPUT, rule.stack);
            IFocus<ItemStack> focus = registry().createFocus(IFocus.Mode.OUTPUT, rule.stack);
            checkRuleOnPage(mobPages(focus), MAKA, focus, rule);
        }
    }

    private void checkLycanitesEgg(String id, Rule... rules) throws Exception {
        ItemStack egg = lycanitesEgg(id);
        require(ItemMonsterPlacer.getNamedIdFrom(egg) == null, "Lycanites egg unexpectedly has a vanilla entity ID");
        IFocus<ItemStack> focus = registry().createFocus(IFocus.Mode.INPUT, egg);
        List<MobWrapper> pages = mobPages(focus);
        long upstreamPages = registry().getRecipeWrappers(category()).stream()
                .filter(page -> page.getClass() == MobWrapper.class && hasEntity(page, id)).count();
        long upstreamUses = pages.stream().filter(page -> page.getClass() == MobWrapper.class).count();
        System.out.println("DROPS_SMOKE_LYCANITES " + id + " uses=" + pages.size() + " upstream=" + upstreamPages);

        Field wrapper = field(RecipeLayout.class, "recipeWrapper");
        for (RecipeLayout shown : openWithKey(IFocus.Mode.INPUT, egg)) {
            require(hasEntity((MobWrapper) wrapper.get(shown), id), "HEI showed a different mob for " + id);
            require(ItemStack.areItemStacksEqual((ItemStack) shown.getFocus().getValue(), egg),
                    "HEI did not preserve the selected Lycanites egg");
        }
        require(!pages.isEmpty() && pages.stream().allMatch(page -> hasEntity(page, id)),
                "Expected only " + id + " in egg U, got " + pages.size() + " page(s)");
        require(upstreamUses == upstreamPages, "Egg U missed upstream JER pages for " + id);
        for (Rule rule : rules) {
            checkScriptRule(id, rule);
            checkRuleOnPage(pages, id, focus, rule);
        }
    }

    private static void checkRuleOnPage(List<MobWrapper> pages, String id, IFocus<ItemStack> focus, Rule rule)
            throws Exception {
        List<MobWrapper> matches = new ArrayList<>();
        for (MobWrapper page : pages) {
            if (hasEntity(page, id) && hasRule(page, rule)) matches.add(page);
        }
        require(matches.size() == 1, "Expected one " + id + " page for " + rule.stack + ", got " + matches.size());
        checkSlot(matches.get(0), focus, rule);
    }

    private void checkNativeMakaUses(String id, int meatMax) throws Exception {
        ItemStack egg = lycanitesEgg(id);
        IFocus<ItemStack> focus = registry().createFocus(IFocus.Mode.INPUT, egg);
        List<MobWrapper> pages = mobPages(focus);
        openWithKey(IFocus.Mode.INPUT, egg);
        require(!pages.isEmpty() && pages.stream().allMatch(page -> hasEntity(page, id)),
                "Lycanites U returned the wrong creature: " + id);
        Rule[] scripted = id.equals(MAKA) ? makaRules() : new Rule[]{rule("minecraft:flint", 1, 34)};
        checkNativeSlot(pages, id, focus, LEATHER, 2, "", scripted);
        checkNativeSlot(pages, id, focus, RAW_MAKA_MEAT, meatMax, "not_burning", scripted);
        checkNativeSlot(pages, id, focus, COOKED_MAKA_MEAT, meatMax, "burning", scripted);
        long nativePages = pages.stream().filter(DropsSmoke::containsNativeMakaOutput).count();
        long expectedPages = (3 + capacity - 1) / capacity;
        require(nativePages == expectedPages, "Expected " + expectedPages + " native pages for " + id
                + " at grid capacity " + capacity + ", got " + nativePages);
    }

    private static boolean containsNativeMakaOutput(MobWrapper page) {
        for (LootDrop drop : page.getDrops()) {
            ResourceLocation id = drop.item.getItem().getRegistryName();
            if (id != null && (id.toString().equals(LEATHER) || id.toString().equals(RAW_MAKA_MEAT)
                    || id.toString().equals(COOKED_MAKA_MEAT))) return true;
        }
        return false;
    }

    private void checkNativeBarghestUses() throws Exception {
        ItemStack egg = lycanitesEgg(BARGHEST);
        IFocus<ItemStack> focus = registry().createFocus(IFocus.Mode.INPUT, egg);
        List<MobWrapper> pages = mobPages(focus);
        openWithKey(IFocus.Mode.INPUT, egg);
        require(!pages.isEmpty() && pages.stream().allMatch(page -> hasEntity(page, BARGHEST)),
                "Barghest egg U returned the wrong creature");
        checkNativeSlot(pages, BARGHEST, focus, LEATHER, 2, "");
    }

    private void checkDawonUses() throws Exception {
        ItemStack egg = lycanitesEgg(DAWON);
        IFocus<ItemStack> focus = registry().createFocus(IFocus.Mode.INPUT, egg);
        List<MobWrapper> pages = mobPages(focus);
        List<RecipeLayout> shown = openWithKey(IFocus.Mode.INPUT, egg);
        Field wrapper = field(RecipeLayout.class, "recipeWrapper");
        for (RecipeLayout page : shown) {
            require(hasEntity((MobWrapper) wrapper.get(page), DAWON), "Dawon U showed a different creature");
        }
        checkDawonVariants(pages, focus);
        checkNativeSlot(pages, DAWON, focus, "minecraft:quartz", 3, "");
    }

    private void checkDawonOutput() throws Exception {
        ItemStack diamond = item(DIAMOND, 0);
        IFocus<ItemStack> focus = registry().createFocus(IFocus.Mode.OUTPUT, diamond);
        openWithKey(IFocus.Mode.OUTPUT, diamond);
        checkDawonVariants(mobPages(focus), focus);
    }

    private static void checkDawonVariants(List<MobWrapper> pages, IFocus<ItemStack> focus) throws Exception {
        ItemStack diamond = item(DIAMOND, 0);
        String key = LYCANITES_TEXT + "required_variant";
        String scarlet = I18n.format(key, I18n.format("subspecies.scarlet.name"));
        String azure = I18n.format(key, I18n.format("subspecies.azure.name"));
        Set<String> variantLines = new LinkedHashSet<>();
        int count = 0;
        for (MobWrapper page : pages) {
            if (!hasEntity(page, DAWON)) continue;
            RecipeLayout layout = layout(page, focus);
            for (Map.Entry<Integer, ? extends IGuiIngredient<ItemStack>> entry
                    : layout.getItemStacks().getGuiIngredients().entrySet()) {
                IGuiIngredient<ItemStack> slot = entry.getValue();
                if (slot.isInput() || !matches(slot, diamond)) continue;
                List<String> lines = tooltip(layout, entry.getKey(), slot, diamond);
                require(!scarlet.equals(azure) && !key.equals(scarlet) && lines.contains(nativeText("source"))
                                && lines.contains(nativeText("wild")) && lines.contains(nativeText("looting"))
                                && lines.contains(I18n.format(TEXT + "count", "1–2"))
                                && lines.contains(I18n.format(TEXT + "chance", "1"))
                                && !lines.contains(nativeText("variant")) && slot.getAllIngredients().size() == 1,
                        "Incorrect Dawon variant drop: " + lines);
                require(lines.contains(scarlet) ^ lines.contains(azure),
                        "A diamond slot must identify exactly one Dawon variant: " + lines);
                variantLines.add(lines.contains(scarlet) ? scarlet : azure);
                count++;
                System.out.println("DROPS_SMOKE_VARIANT_TOOLTIP " + focus.getMode() + " " + lines);
            }
        }
        require(count == 2 && variantLines.size() == 2, "Expected two distinct Dawon variant slots via "
                + focus.getMode() + ", got " + count + " " + variantLines);
    }

    private void checkAegisOutput() throws Exception {
        ItemStack scrap = item(ETHERIUM_SCRAP, 0);
        IFocus<ItemStack> focus = registry().createFocus(IFocus.Mode.OUTPUT, scrap);
        openWithKey(IFocus.Mode.OUTPUT, scrap);
        String silverlawKey = "subspecies.silverlaw.name";
        String silverlaw = I18n.format(LYCANITES_TEXT + "required_variant",
                I18n.hasKey(silverlawKey) ? I18n.format(silverlawKey) : "silverlaw");
        int count = 0;
        for (MobWrapper page : mobPages(focus)) {
            if (!hasEntity(page, AEGIS)) continue;
            RecipeLayout layout = layout(page, focus);
            for (Map.Entry<Integer, ? extends IGuiIngredient<ItemStack>> entry
                    : layout.getItemStacks().getGuiIngredients().entrySet()) {
                IGuiIngredient<ItemStack> slot = entry.getValue();
                if (slot.isInput() || !matches(slot, scrap)) continue;
                List<String> lines = tooltip(layout, entry.getKey(), slot, scrap);
                if (!lines.contains(nativeText("source"))) continue;
                require(lines.contains(silverlaw) && lines.contains(nativeText("looting"))
                                && lines.contains(I18n.format(TEXT + "count", "1–5"))
                                && lines.contains(I18n.format(TEXT + "chance", "100"))
                                && !lines.contains(nativeText("variant")) && slot.getAllIngredients().size() == 1,
                        "Incorrect Silverlaw Aegis scrap rule: " + lines);
                count++;
            }
        }
        require(count == 2, "Expected two independent Silverlaw scrap slots, got " + count);
    }

    private void checkHudKeys(Minecraft mc) throws Exception {
        GuiScreen config = new CEQoLConfigScreen(parent);
        mc.displayGuiScreen(config);
        try {
            click(config,button(config,30));
            config=mc.currentScreen;
            click(config,categoryLink(config,"HUD_LAYOUT"));
            require(mc.currentScreen instanceof UnifiedHudEditor, "CE QoL did not open its HUD editor");
            GuiScreen screen = mc.currentScreen;
            Method bounds = UnifiedHudEditor.class.getDeclaredMethod("boundsFor", int.class);
            bounds.setAccessible(true);
            Method key = guiMethod(screen.getClass(), "keyTyped", "func_73869_a", char.class, int.class);
            String[] names = {"compact", "analysis", "fishing"};
            for (int panel = 0; panel < names.length; panel++) {
                GuiButton select = button(screen, 3 + panel);
                String translation = "ceqol.hud.panel." + names[panel];
                String label = TextFormatting.getTextWithoutFormattingCodes(select.displayString);
                require(I18n.format(translation).equals(label) && !translation.equals(label)
                                && mc.fontRenderer.getStringWidth(label) <= select.width - 8,
                        "Untranslated or clipped HUD selector: " + label);
                click(screen, select);
                HudBounds[] before = new HudBounds[names.length];
                for (int i = 0; i < names.length; i++) before[i] = (HudBounds) bounds.invoke(screen, i);
                int dx = before[panel].getX() >= screen.width / 2 ? -1 : 1;
                key.invoke(screen, '\0', dx < 0 ? Keyboard.KEY_LEFT : Keyboard.KEY_RIGHT);
                for (int i = 0; i < names.length; i++) {
                    HudBounds actual = (HudBounds) bounds.invoke(screen, i);
                    HudBounds old = before[i];
                    require(actual.equals(new HudBounds(old.getX() + (i == panel ? dx : 0), old.getY(),
                                    old.getWidth(), old.getHeight())),
                            "HUD arrow moved the wrong panel or distance: " + names[i] + " " + old + " -> " + actual);
                }
            }
            key.invoke(screen, '\0', Keyboard.KEY_ESCAPE);
            require(mc.currentScreen == config, "Cancel did not return from the HUD editor");
        } finally {
            mc.displayGuiScreen(parent);
        }
    }

    static GuiButton categoryLink(GuiScreen page,String name)throws Exception {
        for(Object e:Class.forName("dev.rlcraftceaddons.ceqol.client.SettingsSearch$Entry").getEnumConstants())
            if(((Enum<?>)e).name().equals(name))return button(page,400+((Enum<?>)e).ordinal());
        throw new AssertionError(name);
    }
    static GuiButton button(GuiScreen screen, int id) {
        List<GuiButton> buttons = net.minecraftforge.fml.relauncher.ReflectionHelper.getPrivateValue(
                GuiScreen.class, screen, "buttonList", "field_146292_n");
        for (GuiButton button : buttons) if (button.id == id) return button;
        throw new AssertionError("GUI button missing: " + id);
    }

    static void click(GuiScreen screen, GuiButton button) throws Exception {
        int x = button.x + button.width / 2;
        int y = button.y + button.height / 2;
        guiMethod(screen.getClass(), "mouseClicked", "func_73864_a", int.class, int.class, int.class)
                .invoke(screen, x, y, 0);
    }

    private static Method guiMethod(Class<?> type, String mapped, String runtime, Class<?>... params)
            throws ReflectiveOperationException {
        for (Class<?> owner = type; owner != null; owner = owner.getSuperclass()) {
            for (String name : new String[]{mapped, runtime}) {
                try {
                    Method method = owner.getDeclaredMethod(name, params);
                    method.setAccessible(true);
                    return method;
                } catch (NoSuchMethodException ignored) {
                    // The declaring class or naming environment differs.
                }
            }
        }
        throw new NoSuchMethodException(mapped);
    }

    static void shortcutShot(Minecraft mc,String name,int x,int y) throws Exception {
        mc.getFramebuffer().bindFramebuffer(true);
        mc.entityRenderer.setupOverlayRendering();
        net.minecraft.client.renderer.GlStateManager.enableTexture2D();
        net.minecraft.client.renderer.GlStateManager.disableLighting();
        net.minecraft.client.renderer.GlStateManager.disableDepth();
        net.minecraft.client.renderer.GlStateManager.color(1,1,1,1);
        mc.currentScreen.drawScreen(x,y,0);
        org.lwjgl.opengl.GL11.glFinish();
        File image = new File(System.getProperty("drops.captures"),name+".png");
        java.awt.image.BufferedImage frame = ScreenShotHelper.createScreenshot(mc.displayWidth,mc.displayHeight,mc.getFramebuffer());
        require(ImageIO.write(frame,"png",image),"Failed to capture shortcut UI");
        for(int j=0;j<frame.getHeight();j+=4)
            for(int i=0;i<frame.getWidth();i+=4)
                if((frame.getRGB(i,j)&0xffffff)!=0) return;
        throw new AssertionError("Empty frame: "+name);
    }

    private void checkExtrasWorld(Minecraft mc) throws Exception {
        if (++extrasTicks>900) throw new AssertionError("world timeout "+extrasStage);
        if (mc.world==null || mc.player==null || mc.currentScreen!=null || mc.getIntegratedServer()==null) return;
        if (extrasStage==1) {
            if (mc.player.ticksExisted<90) return;
            mc.getIntegratedServer().addScheduledTask(()->{
                net.minecraft.entity.player.EntityPlayerMP p=mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
                p.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.NAUSEA,500));
                p.addPotionEffect(new net.minecraft.potion.PotionEffect(net.minecraft.init.MobEffects.BLINDNESS,500));
                System.out.println("EXTRAS_SERVER "+p.getActivePotionEffects());
            });
            mc.player.timeInPortal=0;
            extrasStage=2;
            extrasTicks=0;
            return;
        }
        if (extrasTicks<22) return;
        System.out.println("EXTRAS_CLIENT "+mc.player.getActivePotionEffects());
        guiMethod(net.minecraft.client.renderer.EntityRenderer.class,"setupFog","func_78468_a",int.class,float.class)
                .invoke(mc.entityRenderer,0,0.5f);
        float fog=org.lwjgl.opengl.GL11.glGetFloat(org.lwjgl.opengl.GL11.GL_FOG_END);
        System.out.println("EXTRAS_FOG end="+fog);
        if (extrasStage==2) extrasFog=fog;
        else require(fog<extrasFog,"blindness fog did not return");
        net.minecraft.entity.monster.EntityZombie mob=new net.minecraft.entity.monster.EntityZombie(mc.world);
        mob.setInvisible(true);
        Object renderer=mc.getRenderManager().getEntityRenderObject(mob);
        Method show=guiMethod(net.minecraft.client.renderer.entity.RenderLivingBase.class,"isVisible","func_193115_c",
                net.minecraft.entity.EntityLivingBase.class);
        boolean visible=(boolean)show.invoke(renderer,mob);
        boolean on=extrasStage==2;
        System.out.println("EXTRAS_RENDER on="+on+" visible="+visible+" portal="+mc.player.timeInPortal);
        require(mob.isInvisible() && visible==on,"mob visibility or original state");
        require(mc.player.isPotionActive(net.minecraft.init.MobEffects.BLINDNESS)
                && mc.player.isPotionActive(net.minecraft.init.MobEffects.NAUSEA),"lost actual client effects");
        require(on ? mc.player.timeInPortal==0 : mc.player.timeInPortal>0,"nausea distortion");
        ItemStack book=net.minecraft.item.ItemEnchantedBook.getEnchantedItemStack(
                new net.minecraft.enchantment.EnchantmentData(net.minecraft.init.Enchantments.SHARPNESS,3));
        book.setRepairCost(7);
        // LWJGL 3 polls the actual desktop key. Exercise the pressed path in the LWJGL 2 Forge fixture.
        List<String> tooltip=book.getTooltip(mc.player,net.minecraft.client.util.ITooltipFlag.TooltipFlags.NORMAL);
        require(!tooltip.toString().contains(I18n.format("ceqol.extra.cost",3)),"extra tooltip without sneak");
        if (on) {
            dev.rlcraftceaddons.ceqol.config.FeatureConfig settings=dev.rlcraftceaddons.ceqol.config.FeatureConfig.get();
            java.util.EnumSet<Feature> changed=settings.saved();
            changed.removeAll(Arrays.asList(Feature.HIDE_NAUSEA,Feature.HIDE_BLINDNESS,Feature.SHOW_INVISIBLE_MOBS,Feature.EXTRA_TOOLTIPS));
            settings.save(changed);
            extrasStage=3;
            extrasTicks=0;
        } else {
            System.out.println("DROPS_SMOKE_PASS Client extras visual switches in world");
            finish(mc);
        }
    }

    private static void checkExtrasPage(Minecraft mc) throws Exception {
        mc.displayGuiScreen(new CEQoLConfigScreen(mc.currentScreen));
        click(mc.currentScreen,button(mc.currentScreen,35));
        GuiScreen page=mc.currentScreen;
        GuiButton first=button(page,10+Feature.HEI_PINYIN.ordinal());
        shortcutShot(mc,"extras-page",0,0);
        shortcutShot(mc,"extras-tip",first.x-20,first.y+5);
        click(page,button(page,1));
        click(mc.currentScreen,button(mc.currentScreen,31));
        page=mc.currentScreen;
        shortcutShot(mc,"extras-display",0,0);
        GuiButton tip=button(page,10+Feature.EXTRA_TOOLTIPS.ordinal());
        shortcutShot(mc,"extras-item",tip.x-20,tip.y+5);
        click(page,button(page,1));
    }

    private static void checkExtrasSearch() throws Exception {
        boolean debris=net.minecraftforge.fml.common.Loader.isModLoaded("debrisclient");
        boolean hech=net.minecraftforge.fml.common.Loader.isModLoaded("hecharacters");
        require(debris!=Boolean.getBoolean("drops.noDebris"),"Debris fixture");
        System.out.println("EXTRAS_MODS debris="+debris+" hech="+hech+" jech="+net.minecraftforge.fml.common.Loader.isModLoaded("jecharacters"));
        for(String query:new String[]{"钻石","zuanshi","zs"}) {
            List<Object> visible=Internal.getIngredientFilter().getFilteredIngredients(query);
            boolean diamond=visible.stream().anyMatch(o->o instanceof ItemStack && ((ItemStack)o).getItem()==Items.DIAMOND);
            System.out.println("EXTRAS_HEI "+query+" diamond="+diamond+" count="+visible.size());
            require(diamond,"Diamond not found for "+query);
        }
        require(mezz.jei.search.PrefixInfo.get('#').getMode().name().equals("ENABLED"),"HEI tooltip disabled");
        require(dev.rlcraftceaddons.ceqol.client.tools.SearchSupport.settingsMatch("钻石","zuanshi"),"Settings pinyin");
        Class<?> widget=Class.forName("fi.dy.masa.malilib.gui.widgets.WidgetListConfigOptions");
        Class<?> wrapper=Class.forName("fi.dy.masa.malilib.gui.GuiConfigsBase$ConfigOptionWrapper");
        Class<?> config=Class.forName("fi.dy.masa.malilib.config.options.ConfigBoolean");
        Object option=config.getConstructor(String.class,boolean.class,String.class).newInstance("钻石",true,"绿色宝石");
        Object row=wrapper.getConstructor(Class.forName("fi.dy.masa.malilib.config.options.IConfigBase")).newInstance(option);
        Object list=widget.getConstructors()[0].newInstance(0,0,320,180,22,1.0f,false,null);
        Method values=widget.getDeclaredMethod("getEntryStringsForFilter",wrapper);
        values.setAccessible(true);
        List<?> strings=(List<?>)values.invoke(list,row);
        Method matches=Class.forName("fi.dy.masa.malilib.gui.widgets.WidgetListBase")
                .getDeclaredMethod("matchesFilter",String.class,String.class);
        matches.setAccessible(true);
        boolean hit=(Boolean)matches.invoke(list,"钻石","zzznot|zuanshi");
        System.out.println("EXTRAS_MALI "+strings+" match="+hit);
        require(hit && strings.contains("绿色宝石"),"Missing MaLiLib matches");
    }

    private static void checkExtrasItems() throws Exception {
        boolean debris=net.minecraftforge.fml.common.Loader.isModLoaded("debrisclient");
        String plains=dev.rlcraftceaddons.ceqol.client.tools.VisualOptions.worldName(net.minecraft.init.Biomes.PLAINS,"Plains");
        System.out.println("EXTRAS_BIOME "+plains);
        require(plains.contains("平原"),"Missing Chinese biome name");
        Method append=Class.forName("dev.rlcraftceaddons.ceqol.client.tools.ExtraTooltips")
                .getDeclaredMethod("append",ItemStack.class,List.class);
        append.setAccessible(true);
        ItemStack book=net.minecraft.item.ItemEnchantedBook.getEnchantedItemStack(
                new net.minecraft.enchantment.EnchantmentData(net.minecraft.init.Enchantments.SHARPNESS,3));
        book.setRepairCost(7);
        List<String> lines=new ArrayList<>();
        append.invoke(null,book,lines);
        System.out.println("EXTRAS_BOOK "+lines);
        require(debris?lines.isEmpty():lines.size()>=3 && lines.get(0).contains("3") && lines.toString().contains("+7"),"Book rows");
        ItemStack tome=new ItemStack(Item.getByNameOrId("xpbook:xp_tome"));
        tome.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
        tome.getTagCompound().setInteger("xp",1395);
        lines.clear();
        append.invoke(null,tome,lines);
        System.out.println("EXTRAS_XP "+lines);
        require(debris?lines.isEmpty():lines.size()==1 && lines.get(0).contains("30"),"XP level");
        require(!dev.rlcraftceaddons.ceqol.client.tools.VisualOptions.blindness(true)
                && !dev.rlcraftceaddons.ceqol.client.tools.VisualOptions.nausea(true),"Potion switches");
    }

    private static void checkShortcuts(Minecraft mc) throws Exception {
        GuiScreen home=new CEQoLConfigScreen(mc.currentScreen);
        mc.displayGuiScreen(home);
        require(button(home,19).displayString.contains("1"),"expected one conflicted shortcut");
        shortcutShot(mc,"shortcut-home",0,0);
        click(home,button(home,19));
        GuiScreen view=mc.currentScreen;
        List<?> rows=(List<?>)field(view.getClass(),"rows").get(view);
        require(rows.size()==8,"expected all eight shortcuts, got "+rows.size());
        Object first=rows.get(0);
        net.minecraft.client.settings.KeyBinding target=(net.minecraft.client.settings.KeyBinding)
                field(first.getClass(),"binding").get(first);
        int free=field(first.getClass(),"suggestion").getInt(first);
        List<?> others=(List<?>)field(first.getClass(),"conflicts").get(first);
        Set<String> names=new LinkedHashSet<>();
        for(Object o:others) names.add(((net.minecraft.client.settings.KeyBinding)o).getKeyDescription());
        System.out.println("SHORTCUT_CHECK "+target.getKeyDescription()+" others="+names+" free="+free);
        require(target.getKeyDescription().equals("key.sdtemperaturehud.analysis") && target.getKeyCode()==15
                && names.contains("key.playerlist") && names.contains("key.refinedstorage.focusSearchBar")
                && free==Keyboard.KEY_HOME,"unexpected Tab conflict or recommendation");
        GuiButton key=button(view,100);
        shortcutShot(mc,"shortcut-review",0,0);
        shortcutShot(mc,"shortcut-tooltip",key.x+key.width/2,key.y+9);
        click(view,button(view,200));
        shortcutShot(mc,"shortcut-confirm",0,0);
        click(mc.currentScreen,button(mc.currentScreen,1));
        require(target.getKeyCode()==15,"cancel changed Tab");
        click(view,button(view,200));
        click(mc.currentScreen,button(mc.currentScreen,0));
        require(target.getKeyCode()==free,"recommendation not saved");
        for(Object o:others) require(((net.minecraft.client.settings.KeyBinding)o).getKeyCode()==15,"changed other bindings");
        shortcutShot(mc,"shortcut-saved",0,0);
        click(view,button(view,1));
        require(target.getKeyCode()==15,"undo failed");
        click(view,button(view,0));
        require(mc.currentScreen==home && button(home,19).displayString.contains("1"),"count not refreshed");
    }

    private static void checkLibrarian() throws Exception {
        require(net.minecraftforge.fml.common.Loader.isModLoaded("luckified"), "Missing Luckified");
        IRecipeCategory<jeresources.jei.villager.VillagerWrapper> category =
                registry().getRecipeCategory("jeresources.villager");
        require(category != null, "Missing JER villager category");
        Set<String> careers = new LinkedHashSet<>();
        int librarians = 0;
        for (jeresources.jei.villager.VillagerWrapper wrapper : registry().getRecipeWrappers(category)) {
            jeresources.entry.VillagerEntry entry = (jeresources.entry.VillagerEntry)
                    field(wrapper.getClass(), "entry").get(wrapper);
            careers.add(entry.getName());
            if ("librarian".equals(entry.getName())) {
                librarians++;
                require(entry.getOutputs().stream().anyMatch(s -> s.getItem() == Items.ENCHANTED_BOOK),
                        "Librarian is missing its enchanted book");
            }
        }
        System.out.println("DROPS_SMOKE_CAREERS " + careers.size() + " " + careers);
        require(librarians == 1 && careers.contains("cartographer"), "Missing or duplicate librarian / missing cartographer");
    }

    private static void checkLanguagePaths() throws Exception {
        Class<?> helper = Class.forName("org.embeddedt.vintagefix.dynamicresources.ResourcePackHelper");
        Method scan = helper.getMethod("getAllPaths", net.minecraft.client.resources.IResourcePack.class,
                java.util.function.Predicate.class);
        Object pack = Class.forName("dev.rlcraftceaddons.ceqol.compat.lang.SupplementalChinesePack").newInstance();
        java.util.function.Predicate<String> chinese = path -> path.endsWith("/lang/zh_cn.lang");
        java.util.Collection<?> paths = (java.util.Collection<?>) scan.invoke(null, pack, chinese);
        System.out.println("DROPS_SMOKE_VINTAGEFIX " + paths);
        require(paths.size() == 6 && paths.contains("assets/waila/lang/zh_cn.lang"), "Missing Chinese files");
        require(((java.util.Collection<?>) scan.invoke(null, pack, chinese.negate())).isEmpty(), "Filter ignored");
    }

    private static void checkTranslation(String key, String expected) {
        String actual = I18n.format(key);
        System.out.println("DROPS_SMOKE_TRANSLATION " + key + " " + actual);
        require(expected.equals(actual), "Expected " + key + " to read " + expected + ", got " + actual);
    }

    private void checkNativeMakaOutput(String output, String condition) throws Exception {
        ItemStack stack = item(output, 0);
        IFocus<ItemStack> focus = registry().createFocus(IFocus.Mode.OUTPUT, stack);
        List<MobWrapper> pages = mobPages(focus);
        openWithKey(IFocus.Mode.OUTPUT, stack);
        checkNativeSlot(pages, MAKA, focus, output, 2, condition, makaRules());
        checkNativeSlot(pages, MAKA_ALPHA, focus, output, output.equals(LEATHER) ? 2 : 3, condition,
                rule("minecraft:flint", 1, 34));
    }

    private static void checkNativeSlot(List<MobWrapper> pages, String id, IFocus<ItemStack> focus, String output,
            int max, String condition, Rule... scripted) throws Exception {
        ItemStack target = item(output, 0);
        int count = 0;
        for (MobWrapper page : pages) {
            if (!hasEntity(page, id)) continue;
            RecipeLayout layout = layout(page, focus);
            for (Map.Entry<Integer, ? extends IGuiIngredient<ItemStack>> slot :
                    layout.getItemStacks().getGuiIngredients().entrySet()) {
                if (slot.getValue().isInput() || !matches(slot.getValue(), target)) continue;
                List<String> tooltip = tooltip(layout, slot.getKey(), slot.getValue(), target);
                require(tooltip.contains(nativeText("source"))
                                && !tooltip.contains(I18n.format(TEXT + "source")),
                        "Incorrect provenance for " + id + " " + output + ": " + tooltip);
                require(tooltip.contains(nativeText("wild")), "Missing wild creature condition: " + tooltip);
                require(tooltip.contains(nativeText("looting")), "Missing Looting condition: " + tooltip);
                if (id.equals(MAKA) || id.equals(MAKA_ALPHA)) {
                    require(tooltip.contains(nativeText("adult")), "Missing adult creature condition: " + tooltip);
                }
                require(tooltip.contains(I18n.format(TEXT + "count", "1–" + max))
                                && tooltip.contains(I18n.format(TEXT + "chance", "100")),
                        "Incorrect base quantity or chance for " + id + " " + output + ": " + tooltip);
                require(tooltip.contains(nativeText("burning")) == "burning".equals(condition)
                                && tooltip.contains(nativeText("not_burning")) == "not_burning".equals(condition),
                        "Incorrect burning condition for " + id + " " + output + ": " + tooltip);
                for (Rule rule : scripted) {
                    require(!hasRule(page, rule), "Native and CraftTweaker drops share a page for " + id);
                }
                require(slot.getValue().getAllIngredients().size() == 1,
                        "Native " + output + " shares a cycling slot with another ingredient");
                count++;
                System.out.println("DROPS_SMOKE_NATIVE_TOOLTIP " + focus.getMode() + " " + id + " " + output + " " + tooltip);
            }
        }
        require(count == 1, "Expected one " + id + " " + output + " slot via " + focus.getMode() + ", got " + count);
    }

    private static String nativeText(String suffix) {
        String key = LYCANITES_TEXT + suffix;
        String text = I18n.format(key);
        require(!key.equals(text), "Missing translation for " + key);
        return text;
    }

    private void openNativeMakaForCapture() throws Exception {
        List<RecipeLayout> layouts = openWithKey(IFocus.Mode.INPUT, lycanitesEgg(MAKA));
        IRecipeGuiLogic logic = (IRecipeGuiLogic) field(RecipesGui.class, "logic").get(runtime.getRecipesGui());
        String initialPage = logic.getPageString();
        ItemStack meat = item(COOKED_MAKA_MEAT, 0);
        do {
            for (RecipeLayout layout : layouts) {
                if (layout.getItemStacks().getGuiIngredients().values().stream().anyMatch(slot -> matches(slot, meat))) {
                    return;
                }
            }
            logic.nextPage();
            layouts = logic.getRecipeLayouts(0, 0, 0);
        } while (!initialPage.equals(logic.getPageString()));
        throw new AssertionError("Maka's native page was unavailable for the HEI capture");
    }

    private void checkLycanitesItemList() throws Exception {
        ItemStack maka = lycanitesEgg(MAKA);
        ItemStack alpha = lycanitesEgg(MAKA_ALPHA);
        require(maka.getItem() != Items.SPAWN_EGG && ItemStack.areItemsEqual(maka, alpha)
                        && !ItemStack.areItemStackTagsEqual(maka, alpha),
                "Expected two Lycanites eggs sharing item and metadata with distinct creature NBT");
        String makaUid = Internal.getStackHelper().getUniqueIdentifierForStack(maka);
        String alphaUid = Internal.getStackHelper().getUniqueIdentifierForStack(alpha);
        List<Object> visible = Internal.getIngredientFilter().getFilteredIngredients("");
        long makaCount = visibleCount(visible, maka);
        long alphaCount = visibleCount(visible, alpha);
        System.out.println("DROPS_SMOKE_LYCANITES_LIST " + MAKA + "=" + makaCount + " " + MAKA_ALPHA + "=" + alphaCount);
        require(!makaUid.equals(alphaUid), "HEI assigned both Lycanites eggs the same ingredient ID");
        require(makaCount == 1 && alphaCount == 1, "Expected one visible HEI item-list entry for each Lycanites egg");
    }

    private static long visibleCount(List<Object> ingredients, ItemStack egg) {
        return ingredients.stream()
                .filter(item -> item instanceof ItemStack && ItemStack.areItemStacksEqual((ItemStack) item, egg)).count();
    }

    private void checkUntaggedLycanitesEgg() throws Exception {
        ItemStack untagged = new ItemStack(lycanitesEgg(MAKA).getItem());
        IFocus<ItemStack> focus = registry().createFocus(IFocus.Mode.INPUT, untagged);
        require(mobPages(focus).isEmpty(), "An egg without a creature selected returned mob pages");
    }

    private void checkRepeat() throws Exception {
        Rule playerRule = new Rule("minecraft:fish", 1, 2, 4, 25, true);
        Rule otherRule = new Rule("minecraft:fish", 1, 1, 1, 40, false);
        checkScriptRule(CREEPER, playerRule);
        checkScriptRule(CREEPER, otherRule);
        IFocus<ItemStack> focus = registry().createFocus(IFocus.Mode.OUTPUT, playerRule.stack);
        List<MobWrapper> pages = mobPages(focus);
        for (MobWrapper page : pages) {
            if (!hasEntity(page, CREEPER) || !hasRule(page, playerRule) || !hasRule(page, otherRule)) continue;
            int playerSlot = checkSlot(page, focus, playerRule);
            int otherSlot = checkSlot(page, focus, otherRule);
            require(playerSlot != otherSlot, "Repeat drop rules share a rendered slot");
            require(pages.stream().filter(candidate -> candidate == page).count() == 1,
                    "Repeat drop indexed the same page twice");
            return;
        }
        throw new AssertionError("The two same-item Creeper rules did not appear on one page");
    }

    private void checkGridChange() throws Exception {
        int rows = Settings.ITEMS_PER_ROW;
        int columns = Settings.ITEMS_PER_COLUMN;
        try {
            changeGrid(2, 2);
            checkDragon();
        } finally {
            changeGrid(rows, columns);
        }
        checkDragon();
    }

    private void checkNativeMakaGridChange() throws Exception {
        int rows = Settings.ITEMS_PER_ROW;
        int columns = Settings.ITEMS_PER_COLUMN;
        try {
            changeGrid(1, 2);
            checkNativeMakaUses(MAKA, 2);
            checkNativeMakaOutput(COOKED_MAKA_MEAT, "burning");
        } finally {
            changeGrid(rows, columns);
        }
        checkNativeMakaUses(MAKA, 2);
    }

    private void changeGrid(int rows, int columns) {
        Settings.ITEMS_PER_ROW = rows;
        Settings.ITEMS_PER_COLUMN = columns;
        capacity = rows * columns;
        MinecraftForge.EVENT_BUS.post(new PostConfigChangedEvent("jeresources", "general", false, false));
        System.out.println("DROPS_SMOKE_GRID " + rows + "x" + columns);
    }

    private static void checkScriptRule(String id, Rule rule) {
        for (IEntityDefinition entity : CraftTweakerAPI.game.getEntities()) {
            if (!id.equals(entity.getId())) continue;
            for (IEntityDrop drop : entity.getDrops()) {
                ItemStack stack = CraftTweakerMC.getItemStack(drop.getItemStack());
                boolean countInStack = drop.getMin() == 0 && drop.getMax() == 0;
                int min = countInStack ? stack.getCount() : drop.getMin();
                int max = countInStack ? stack.getCount() : drop.getMax();
                if (rule.matches(stack, min, max, drop.getChance()) && rule.playerOnly == drop.isPlayerOnly()) return;
            }
        }
        throw new AssertionError("Missing applied CraftTweaker rule for " + id + ": " + rule.stack);
    }

    private static int checkSlot(MobWrapper page, IFocus<ItemStack> focus, Rule rule) throws Exception {
        int found = -1;
        RecipeLayout layout = layout(page, focus);
        for (Map.Entry<Integer, ? extends IGuiIngredient<ItemStack>> slot : layout
                .getItemStacks().getGuiIngredients().entrySet()) {
            if (slot.getValue().isInput() || !matches(slot.getValue(), rule.stack)) continue;
            List<String> tooltip = tooltip(layout, slot.getKey(), slot.getValue(), rule.stack);
            String count = rule.min == rule.max ? Integer.toString(rule.min) : rule.min + "–" + rule.max;
            if (!tooltip.contains(I18n.format(TEXT + "count", count))
                    || !tooltip.contains(I18n.format(TEXT + "chance", Integer.toString(rule.percent)))) continue;
            require(tooltip.contains(I18n.format(TEXT + "source")), "Missing script provenance: " + tooltip);
            require(tooltip.contains(I18n.format("jer.playerKill.text")) == rule.playerOnly, "Wrong kill condition: " + tooltip);
            require(found == -1, "The same rule occupies multiple slots");
            found = slot.getKey();
            System.out.println("DROPS_SMOKE_TOOLTIP " + rule.stack + " " + tooltip);
        }
        require(found >= 0, "No HEI output slot showed quantity " + rule.min + "–" + rule.max
                + " and chance " + rule.percent + "% for " + rule.stack);
        return found;
    }

    @SuppressWarnings("unchecked")
    private static List<String> tooltip(RecipeLayout layout, int index, IGuiIngredient<ItemStack> slot, ItemStack item)
            throws Exception {
        // HEI attaches these callbacks to the individual ingredient when it draws the hovered slot.
        List<ITooltipCallback<ItemStack>> callbacks = (List<ITooltipCallback<ItemStack>>)
                field(GuiIngredientGroup.class, "tooltipCallbacks").get(layout.getItemStacks());
        require(!callbacks.isEmpty(), "JER did not register an output tooltip callback");
        List<String> tooltip = new ArrayList<>();
        for (ITooltipCallback<ItemStack> callback : callbacks) {
            callback.onTooltip(index, slot.isInput(), item, tooltip);
        }
        return tooltip;
    }

    private static boolean matches(IGuiIngredient<ItemStack> slot, ItemStack item) {
        return slot.getAllIngredients().stream().anyMatch(stack -> ItemStack.areItemsEqual(item, stack));
    }

    private static boolean hasEntity(MobWrapper wrapper, String id) {
        return new ResourceLocation(id).equals(EntityList.getKey(wrapper.getMob()));
    }

    private static boolean hasRule(MobWrapper page, Rule rule) {
        for (LootDrop drop : page.getDrops()) {
            if (rule.matches(drop.item, drop.minDrop, drop.maxDrop, drop.chance)) return true;
        }
        return false;
    }

    private static IRecipeRegistry registry() {
        return runtime.getRecipeRegistry();
    }

    @SuppressWarnings("unchecked")
    private static IRecipeCategory<MobWrapper> category() {
        IRecipeCategory<MobWrapper> category = registry().getRecipeCategory(JEIConfig.MOB);
        require(category != null, "JER mob category missing");
        return category;
    }

    private static List<MobWrapper> mobPages(IFocus<?> focus) {
        return registry().getRecipeWrappers(category(), focus);
    }

    private static RecipeLayout layout(MobWrapper page, IFocus<?> focus) {
        RecipeLayout layout = RecipeLayout.create(0, category(), page, focus, 0, 0);
        require(layout != null, "HEI could not build the JER recipe layout");
        return layout;
    }

    @SuppressWarnings("unchecked")
    private List<RecipeLayout> openWithKey(IFocus.Mode mode, ItemStack item) throws Exception {
        Minecraft mc = Minecraft.getMinecraft();
        mc.displayGuiScreen(parent);
        InputHandler input = Internal.getInputHandler();
        List<IShowsRecipeFocuses> focusSources = (List<IShowsRecipeFocuses>)
                field(InputHandler.class, "showsRecipeFocuses").get(input);
        // Supply the hovered ingredient without depending on desktop cursor position.
        IShowsRecipeFocuses testHover = new IShowsRecipeFocuses() {
            @Override public IClickedIngredient<?> getIngredientUnderMouse(int x, int y) {
                return ClickedIngredient.create(item, new Rectangle(x, y, 16, 16));
            }
            @Override public boolean canSetFocusWithMouse() { return true; }
        };
        int key = (mode == IFocus.Mode.INPUT ? KeyBindings.showUses : KeyBindings.showRecipe).getKeyCode();
        Method handleKey = InputHandler.class.getDeclaredMethod("handleFocusKeybinds", int.class);
        handleKey.setAccessible(true);
        focusSources.add(0, testHover);
        try {
            require(Boolean.TRUE.equals(handleKey.invoke(input, key)), "HEI did not handle its " + mode + " key");
        } finally {
            focusSources.remove(testHover);
        }
        RecipesGui gui = (RecipesGui) runtime.getRecipesGui();
        require(mc.currentScreen == gui, "HEI key did not open its recipe screen");
        IRecipeGuiLogic logic = (IRecipeGuiLogic) field(RecipesGui.class, "logic").get(gui);
        require(logic.getRecipeCategories().contains(category()), "HEI key omitted the JER mob tab");
        logic.setRecipeCategory(category());
        List<RecipeLayout> layouts = logic.getRecipeLayouts(0, 0, 0);
        require(!layouts.isEmpty() && layouts.get(0).getFocus().getMode() == mode, "Wrong focus on opened JER page");
        System.out.println("DROPS_SMOKE_KEY " + mode + " " + item);
        return layouts;
    }

    private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static ItemStack item(String id, int meta) {
        Item item = Item.REGISTRY.getObject(new ResourceLocation(id));
        require(item != null, "Unknown item " + id);
        ItemStack stack = new ItemStack(item, 1, meta);
        require(!stack.isEmpty(), "Empty item " + id);
        return stack;
    }

    private static ItemStack egg(String id) {
        ResourceLocation entity = new ResourceLocation(id);
        require(EntityList.ENTITY_EGGS.containsKey(entity), "Unregistered vanilla-style egg for " + id);
        ItemStack egg = new ItemStack(Items.SPAWN_EGG);
        ItemMonsterPlacer.applyEntityIdToItemStack(egg, entity);
        return egg;
    }

    private static ItemStack lycanitesEgg(String id) throws ReflectiveOperationException {
        Item item = Item.REGISTRY.getObject(new ResourceLocation("lycanitesmobs:beastspawn"));
        require(item != null, "Lycanites beast spawn egg is unavailable");
        Method creatureInfo = item.getClass().getMethod("getCreatureInfo", ItemStack.class);
        NonNullList<ItemStack> eggs = NonNullList.create();
        item.getSubItems(CreativeTabs.SEARCH, eggs);
        for (ItemStack egg : eggs) {
            Object creature = creatureInfo.invoke(item, egg);
            if (creature != null && id.equals(creature.getClass().getMethod("getEntityId").invoke(creature))) return egg;
        }
        throw new AssertionError("Lycanites creative egg missing for " + id);
    }

    private static Rule rule(String id, int count, int percent) {
        return new Rule(id, 0, count, count, percent, false);
    }

    private static Rule[] makaRules() {
        return new Rule[]{rule("quqimod:ice_wolf", 3, 100), rule("quqimod:big_fruit_device", 1, 1)};
    }

    private void run(String name, Check check) {
        try {
            check.run();
            System.out.println("DROPS_SMOKE_PASS " + name);
        } catch (Throwable failure) {
            failures.add(name + ": " + failure);
            failure.printStackTrace();
        }
    }

    private static void require(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }

    private static void save(Minecraft mc, String name) throws Exception {
        require(mc.currentScreen == runtime.getRecipesGui(), "HEI screen closed before capture");
        org.lwjgl.opengl.GL11.glFinish();
        File image = new File(System.getProperty("drops.captures"), name + ".png");
        require(ImageIO.write(ScreenShotHelper.createScreenshot(mc.displayWidth, mc.displayHeight, mc.getFramebuffer()),
                "png", image), "Could not save " + image);
    }

    private void checkTypeScreen(Minecraft mc) throws Exception {
        GuiScreen root=mc.currentScreen;
        GuiScreen tools=new dev.rlcraftceaddons.ceqol.client.tools.ClientToolsScreen(root,7);
        mc.displayGuiScreen(tools);
        click(tools,button(tools,62));
        click(tools,button(tools,65));
        click(tools,button(tools,68));
        GuiScreen screen=mc.currentScreen;
        require(screen.getClass().getSimpleName().equals("MobDisplayScreen"),"missing type panel");
        click(screen,button(screen,11));
        click(screen,button(screen,22));
        click(screen,button(screen,23));
        net.minecraft.client.gui.GuiTextField rgb=(net.minecraft.client.gui.GuiTextField)HighlightBench.get(screen,"color");
        rgb.setText("zz0000");
        click(screen,button(screen,0));
        require(mc.currentScreen==screen,"invalid color accepted");
        click(screen,button(screen,33));
        shortcutShot(mc,"type-settings",0,0);
        click(screen,button(screen,0));
        require(mc.currentScreen==tools,"missing parent");
        click(tools,button(tools,68));
        screen=mc.currentScreen;
        click(screen,button(screen,11));
        click(screen,button(screen,24));
        click(screen,button(screen,1));
        click(tools,button(tools,0));
        require(mc.currentScreen==root,"unable to save");
        String cfg=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("config/ceqol-tools.cfg")),"UTF-8");
        for(String s:new String[]{"championColor="+0xff5555,"championGlow=false","labelPriority=RARE","POINT=true"})
            require(cfg.contains(s),"missing "+s);
        System.out.println("PROFILE_TYPES_PASS");
    }

    private void checkClientTools() throws Exception {
        Class<?> tools = Class.forName("dev.rlcraftceaddons.ceqol.client.tools.ClientTools");
        Class<?> settings = Class.forName("dev.rlcraftceaddons.ceqol.client.tools.ToolSettings");
        Object t = toolField(settings, null, "live");
        java.lang.reflect.Method load = settings.getDeclaredMethod("imported", int.class);
        load.setAccessible(true);
        for (int i = 0; i < 3; i++) t = load.invoke(t, i);
        if (Boolean.getBoolean("drops.checkSoundPresets")) verifySoundPresets(t);
        for (String key : new String[]{"containers","skipOpened","anvil","mute","muteAegis"}) {
            if (!Boolean.TRUE.equals(toolField(settings,t,key))) throw new AssertionError("Missing imported " + key);
        }
        if (!Integer.valueOf(64).equals(toolField(settings,t,"range")) || !Integer.valueOf(30).equals(toolField(settings,t,"opacity")))
            throw new AssertionError("Highlight preferences lost");
        for (String[] tab : new String[][]{
                {"BLUE","com.blue.bluesclient.config.BCConfig","TileEntityEsp"},
                {"DEBRIS","com.github.debris.debrisclient.config.DCConfig","AnvilLevelView"}}) {
            Object owner = toolField(tools, null, tab[0]);
            java.lang.reflect.Method active = owner.getClass().getDeclaredMethod("active");
            active.setAccessible(true);
            Object toggle = Class.forName(tab[1]).getField(tab[2]).get(null);
            java.lang.reflect.Method set = toggle.getClass().getMethod("setBooleanValue",boolean.class);
            if (!Boolean.TRUE.equals(active.invoke(owner))) throw new AssertionError(tab[0]+" not detected");
            try {
                set.invoke(toggle, false);
                if (!Boolean.FALSE.equals(active.invoke(owner))) throw new AssertionError(tab[0]+" still claimed");
            } finally { set.invoke(toggle, true); }
            if (!Boolean.TRUE.equals(active.invoke(owner))) throw new AssertionError(tab[0]+" did not reclaim");
        }
        if(net.minecraft.client.resources.I18n.hasKey("ceqol.config.home.entry.21")) {
            Minecraft mc=Minecraft.getMinecraft();
            GuiScreen previous=mc.currentScreen;
            GuiScreen home=new dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen(previous);
            mc.displayGuiScreen(home);
            click(home,button(home,21));
            GuiScreen view=mc.currentScreen;
            List<?> report=(List<?>)toolField(view.getClass(),view,"content");
            require(report.size()==42,"incomplete compatibility report");
            int blue=0,debris=0;
            for(Object line:report){
                String text=(String)toolField(line.getClass(),line,"text");
                if("focus".equals(System.getProperty("drops.profile")) && (text.contains("BluesClient")||text.contains("DebrisClient")))
                    System.out.println("COMPAT_DETAIL "+text);
                if(text.contains("BluesClient"))blue++;
                if(text.contains("DebrisClient"))debris++;
            }
            require(blue>=1 && debris>=5,"actual config not detected "+blue+" "+debris);
            shortcutShot(mc,"compatibility-pack",0,0);
            System.out.println("CE_COMPAT_PASS blue="+blue+" debris="+debris);
            mc.displayGuiScreen(previous);
        }
        System.out.println("CE_TOOLS_COEXIST_PASS blue=true debris=true imported=true range=64 opacity=30");
    }

    @SuppressWarnings({"unchecked","rawtypes"})
    private static void verifySoundPresets(Object draft) throws Exception {
        Class<?> type=Class.forName("dev.rlcraftceaddons.ceqol.client.tools.SoundPreset");
        java.util.Set enabled=(java.util.Set)toolField(draft.getClass(),draft,"presets");
        java.lang.reflect.Method muted=draft.getClass().getDeclaredMethod("muted",String.class,String.class);
        muted.setAccessible(true);
        net.minecraft.client.audio.SoundHandler sounds=Minecraft.getMinecraft().getSoundHandler();
        int total=0;
        java.util.List<String> missing=new java.util.ArrayList<>();
        for(Object preset : type.getEnumConstants()) {
            enabled.clear();
            enabled.add(preset);
            for(String id : (String[])toolField(type,preset,"ids")) {
                net.minecraft.util.ResourceLocation key=new net.minecraft.util.ResourceLocation(id);
                if (sounds.getAccessor(key)==null) missing.add(id);
                if (!Boolean.TRUE.equals(muted.invoke(draft,id,key.getPath()))) throw new AssertionError(id);
                total++;
            }
        }
        if (!missing.isEmpty()) throw new AssertionError("Sound events not loaded: "+missing);
        System.out.println("SOUND_CATALOG_PASS presets="+type.getEnumConstants().length+" events="+total);
    }

    private static Object toolField(Class<?> type, Object obj, String name) throws Exception {
        java.lang.reflect.Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(obj);
    }

    private void finish(Minecraft mc) {
        if (freeCam != null) {
            MinecraftForge.EVENT_BUS.unregister(freeCam);
            try {
                freeCam.close(mc);
            } catch (Exception failure) {
                failures.add("freecam cleanup: " + failure);
            }
        }
        failures.forEach(failure -> System.out.println("DROPS_SMOKE_FAILURE " + failure));
        System.out.println(failures.isEmpty() ? "DROPS_SMOKE_COMPLETE" : "DROPS_SMOKE_FAILED");
        MinecraftForge.EVENT_BUS.unregister(this);
        mc.shutdown();
    }

    @FunctionalInterface
    private interface Check {
        void run() throws Exception;
    }

    private static final class Rule {
        final ItemStack stack;
        final int min;
        final int max;
        final int percent;
        final boolean playerOnly;

        Rule(String id, int meta, int min, int max, int percent, boolean playerOnly) {
            this.stack = item(id, meta);
            this.min = min;
            this.max = max;
            this.percent = percent;
            this.playerOnly = playerOnly;
        }

        boolean matches(ItemStack candidate, int min, int max, float chance) {
            return ItemStack.areItemsEqual(stack, candidate) && this.min == min && this.max == max
                    && Math.abs(percent / 100F - chance) < .00001F;
        }
    }
}
