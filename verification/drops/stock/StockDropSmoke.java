package smoke;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import jeresources.api.drop.LootDrop;
import jeresources.config.Settings;
import jeresources.jei.JEIConfig;
import jeresources.jei.mob.MobWrapper;
import mezz.jei.Internal;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.gui.IGuiIngredient;
import mezz.jei.api.gui.ITooltipCallback;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.gui.ingredients.GuiIngredientGroup;
import mezz.jei.gui.recipes.RecipeGuiLogic;
import mezz.jei.gui.recipes.RecipeLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.EntityList;
import net.minecraft.init.Items;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetworkManager;
import net.minecraft.stats.RecipeBook;
import net.minecraft.stats.StatisticsManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

@Mod(modid = "stockdropsmoke", name = "Stock JEI Mob Drop Smoke", version = "test", clientSideOnly = true)
@JEIPlugin
public final class StockDropSmoke implements IModPlugin {
    private static IJeiRuntime runtime;
    private int ticks;
    private int failures;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime ready) {
        runtime = ready;
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (++ticks < 20 || !(mc.currentScreen instanceof GuiMainMenu) && ticks < 600) return;
        try {
            verifyMods();
            createOfflinePlayer(mc);
            verifyLookups("default", 4, 4);
            verifyLookups("small", 1, 1);
            verifyLookups("restored", 4, 4);
            System.out.println(failures == 0 ? "STOCK_DROPS_COMPLETE" : "STOCK_DROPS_FAILED cases=" + failures);
        } catch (Throwable error) {
            error.printStackTrace();
            System.out.println("STOCK_DROPS_FAILED harness");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(this);
            mc.displayGuiScreen(new GuiMainMenu());
            mc.player = null;
            mc.world = null;
            mc.playerController = null;
            mc.shutdown();
        }
    }

    private void verifyMods() {
        ModContainer cei = Loader.instance().getIndexedModList().get("ceqol");
        ModContainer jer = Loader.instance().getIndexedModList().get("jeresources");
        require(runtime != null, "JEI runtime missing");
        require(cei.getSource().equals(jer.getSource()), "CE QoL and bundled JER loaded separately");
        require("4.16.1.1013".equals(version("jei")), "wrong JEI " + version("jei"));
        require("14.23.5.2860".equals(version("forge")), "wrong Forge " + version("forge"));
        require(Loader.isModLoaded("crafttweaker"), "CraftTweaker missing");
        System.out.println("STOCK_DROPS_MODS forge=" + version("forge") + " jei=" + version("jei")
                + " ceqol=" + cei.getVersion() + " crafttweaker=" + version("crafttweaker"));
    }

    private void verifyLookups(String phase, int columns, int rows) {
        if (Settings.ITEMS_PER_ROW != columns || Settings.ITEMS_PER_COLUMN != rows) {
            Settings.ITEMS_PER_ROW = columns;
            Settings.ITEMS_PER_COLUMN = rows;
            MinecraftForge.EVENT_BUS.post(new ConfigChangedEvent.PostConfigChangedEvent("jeresources", null, false, false));
        }
        run(phase + " R brick", () -> {
            List<MobWrapper> recipes = open(Keyboard.KEY_R, new ItemStack(Items.BRICK), IFocus.Mode.OUTPUT);
            verifyRules(recipes, "zombie", Items.BRICK, "1:2:25:false", "3:4:60:true");
            require(recipes.size() == (columns * rows == 1 ? 2 : 1), "wrong number of script pages " + recipes.size());
        });
        run(phase + " R clay", () -> {
            List<MobWrapper> recipes = open(Keyboard.KEY_R, new ItemStack(Items.CLAY_BALL), IFocus.Mode.OUTPUT);
            verifyRules(recipes, "creeper", Items.CLAY_BALL, "1:1:90:false");
        });
        run(phase + " U zombie", () -> {
            List<MobWrapper> recipes = open(Keyboard.KEY_U, egg("zombie"), IFocus.Mode.INPUT);
            verifyRules(recipes, "zombie", Items.BRICK, "1:2:25:false", "3:4:60:true");
            verifyRules(recipes, "zombie", Items.QUARTZ, "2:2:5:false");
            require(hasDrop(recipes, Items.ROTTEN_FLESH), "native rotten flesh missing");
            require(!hasDrop(recipes, Items.CLAY_BALL), "creeper clay leaked into zombie U");
        });
        run(phase + " U creeper", () -> {
            List<MobWrapper> recipes = open(Keyboard.KEY_U, egg("creeper"), IFocus.Mode.INPUT);
            verifyRules(recipes, "creeper", Items.CLAY_BALL, "1:1:90:false");
            require(hasDrop(recipes, Items.GUNPOWDER), "native gunpowder missing");
            require(!hasDrop(recipes, Items.BRICK), "zombie brick leaked into creeper U");
        });
        run(phase + " U skeleton", () -> {
            List<MobWrapper> recipes = open(Keyboard.KEY_U, egg("skeleton"), IFocus.Mode.INPUT);
            require(!recipes.isEmpty() && hasDrop(recipes, Items.BONE), "native skeleton bone missing");
            require(recipes.stream().allMatch(recipe -> mobId(recipe).equals("minecraft:skeleton")), "skeleton U mixed mobs");
        });
    }

    @SuppressWarnings("unchecked")
    private List<MobWrapper> open(int key, ItemStack ingredient, IFocus.Mode mode) throws Exception {
        Minecraft mc = Minecraft.getMinecraft();
        Object gui = runtime.getRecipesGui();
        mc.displayGuiScreen(new GuiMainMenu());
        mc.player.inventory.setInventorySlotContents(0, ingredient);
        GuiInventory inventory = new GuiInventory(mc.player);
        mc.displayGuiScreen(inventory);
        Slot hovered = inventory.inventorySlots.inventorySlots.stream().filter(slot -> slot.getStack() == ingredient)
                .findFirst().orElseThrow(() -> new AssertionError("test ingredient missing from player inventory"));
        // GuiContainer sets this field during drawing. Set it directly for the automated pointer placement.
        ObfuscationReflectionHelper.setPrivateValue(GuiContainer.class, inventory, hovered, "field_147006_u");
        Object inputHandler = field(Internal.class, "inputHandler").get(null);
        Method keys = method(inputHandler.getClass(), "handleFocusKeybinds", int.class);
        require((Boolean) keys.invoke(inputHandler, key), "JEI did not handle " + Keyboard.getKeyName(key));
        require(mc.currentScreen == gui, "key did not open the JEI recipe screen");
        RecipeGuiLogic logic = (RecipeGuiLogic) field(gui.getClass(), "logic").get(gui);
        IRecipeCategory<MobWrapper> category = runtime.getRecipeRegistry().getRecipeCategory(JEIConfig.MOB);
        require(logic.getRecipeCategories().contains(category), "mob category absent from " + mode + " lookup");
        logic.setRecipeCategory(category);
        List<MobWrapper> visible = new ArrayList<>();
        Set<MobWrapper> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        String firstPage = logic.getPageString();
        Field layoutsField = field(gui.getClass(), "recipeLayouts");
        IFocus<?> actualFocus;
        do {
            List<RecipeLayout> layouts = (List<RecipeLayout>) layoutsField.get(gui);
            require(!layouts.isEmpty(), "mob category has no visible recipe layout");
            actualFocus = layouts.get(0).getFocus();
            require(actualFocus.getMode() == mode && actualFocus.getValue() instanceof ItemStack
                    && ItemStack.areItemStacksEqual((ItemStack) actualFocus.getValue(), ingredient), "JEI key yielded the wrong focus");
            for (RecipeLayout layout : layouts) {
                MobWrapper wrapper = (MobWrapper) field(RecipeLayout.class, "recipeWrapper").get(layout);
                require(seen.add(wrapper), "duplicate visible wrapper for " + mobId(wrapper));
                verifySlots(layout, wrapper);
                visible.add(wrapper);
            }
            logic.nextPage();
        } while (!firstPage.equals(logic.getPageString()));
        List<MobWrapper> indexed = runtime.getRecipeRegistry().getRecipeWrappers(category, actualFocus);
        require(seen.size() == indexed.size() && seen.containsAll(indexed), "a matched recipe was not shown on a JEI page");
        return visible;
    }

    @SuppressWarnings("unchecked")
    private static void verifySlots(RecipeLayout layout, MobWrapper wrapper) throws Exception {
        LootDrop[] drops = wrapper.getDrops();
        int capacity = Settings.ITEMS_PER_ROW * Settings.ITEMS_PER_COLUMN;
        Map<Integer, ? extends IGuiIngredient<ItemStack>> slots = layout.getItemStacks().getGuiIngredients();
        ITooltipCallback<ItemStack> callback = (ITooltipCallback<ItemStack>) field(GuiIngredientGroup.class, "tooltipCallback")
                .get(layout.getItemStacks());
        for (int index = 0; index < Math.min(drops.length, capacity); index++) {
            IGuiIngredient<ItemStack> slot = slots.get(index);
            LootDrop drop = drops[index];
            require(slot != null && !slot.isInput() && slot.getAllIngredients().stream()
                    .anyMatch(stack -> ItemStack.areItemsEqual(stack, drop.item)), "drop absent from JEI output slot " + index);
            List<String> fromSlot = new ArrayList<>();
            List<String> fromRecipe = new ArrayList<>();
            callback.onTooltip(index, false, drop.item, fromSlot);
            wrapper.onTooltip(index, false, drop.item, fromRecipe);
            require(fromSlot.equals(fromRecipe), "wrong tooltip for JEI output slot " + index);
        }
    }

    private static void verifyRules(List<MobWrapper> recipes, String entity, Item item, String... expected) {
        List<String> actual = new ArrayList<>();
        for (MobWrapper recipe : recipes) {
            require(mobId(recipe).equals("minecraft:" + entity), "unexpected mob " + mobId(recipe));
            LootDrop[] drops = recipe.getDrops();
            for (int i = 0; i < drops.length; i++) {
                LootDrop drop = drops[i];
                if (drop.item.getItem() != item) continue;
                List<String> tooltip = new ArrayList<>();
                recipe.onTooltip(i, false, drop.item, tooltip);
                int percent = Math.round(drop.chance * 100);
                require(tooltip.stream().anyMatch(line -> line.contains(percent + "%")), "missing probability tooltip " + tooltip);
                require(tooltip.stream().anyMatch(line -> line.contains(Integer.toString(drop.minDrop))
                        && line.contains(Integer.toString(drop.maxDrop))), "missing count tooltip " + tooltip);
                boolean player = tooltip.stream().anyMatch(line -> line.contains("Killed by a Player"));
                actual.add(drop.minDrop + ":" + drop.maxDrop + ":" + percent + ":" + player);
            }
        }
        actual.sort(null);
        require(actual.equals(Arrays.asList(expected)), "expected " + Arrays.toString(expected) + " but found " + actual);
    }

    private static String mobId(MobWrapper recipe) {
        return EntityList.getKey(recipe.getMob()).toString();
    }

    private static boolean hasDrop(List<MobWrapper> recipes, Item item) {
        return recipes.stream().flatMap(recipe -> Arrays.stream(recipe.getDrops())).anyMatch(drop -> drop.item.getItem() == item);
    }

    private static ItemStack egg(String entity) {
        ItemStack result = new ItemStack(Items.SPAWN_EGG);
        ItemMonsterPlacer.applyEntityIdToItemStack(result, new ResourceLocation("minecraft", entity));
        return result;
    }

    private static void createOfflinePlayer(Minecraft mc) {
        GameProfile profile = new GameProfile(new UUID(0, 2), "StockDropSmoke");
        NetworkManager network = new NetworkManager(EnumPacketDirection.CLIENTBOUND);
        NetHandlerPlayClient handler = new NetHandlerPlayClient(mc, null, network, profile);
        WorldSettings settings = new WorldSettings(0, GameType.SURVIVAL, false, false, WorldType.DEFAULT);
        mc.world = new WorldClient(handler, settings, 0, EnumDifficulty.NORMAL, mc.profiler);
        mc.playerController = new PlayerControllerMP(mc, handler);
        mc.player = new EntityPlayerSP(mc, mc.world, handler, new StatisticsManager(), new RecipeBook());
    }

    private static String version(String id) {
        return Loader.instance().getIndexedModList().get(id).getVersion();
    }

    private void run(String label, Checked check) {
        try {
            check.run();
            System.out.println("STOCK_DROPS_PASS " + label);
        } catch (Throwable error) {
            failures++;
            System.out.println("STOCK_DROPS_FAIL " + label + " " + error);
            error.printStackTrace();
        }
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Method method(Class<?> owner, String name, Class<?>... args) throws Exception {
        Method method = owner.getDeclaredMethod(name, args);
        method.setAccessible(true);
        return method;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private interface Checked { void run() throws Exception; }
}
