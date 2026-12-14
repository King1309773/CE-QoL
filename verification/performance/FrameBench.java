package smoke;

import com.charles445.simpledifficulty.api.SDCapabilities;
import com.charles445.simpledifficulty.api.config.QuickConfig;
import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.sdtemperaturehud.SDTemperatureHud;
import dev.rlcraftceaddons.sdtemperaturehud.client.AnalysisDisplayMode;
import dev.rlcraftceaddons.sdtemperaturehud.client.HudSettings;
import dev.rlcraftceaddons.sdtemperaturehud.config.HudConfig;
import dev.rlcraftceaddons.sdtemperaturehud.temperature.TemperatureSnapshot;
import dev.rlcraftceaddons.thirstpreview.ThirstPreviewConfig;
import dev.rlcraftceaddons.thirstpreview.ThirstValueResolver;
import dev.rlcraftceaddons.thirstpreview.ThirstValues;
import java.awt.Rectangle;
import java.io.BufferedWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import jeresources.jei.JEIConfig;
import mezz.jei.Internal;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.gui.IGuiIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.config.KeyBindings;
import mezz.jei.gui.ingredients.GuiIngredient;
import mezz.jei.gui.recipes.IRecipeGuiLogic;
import mezz.jei.gui.recipes.RecipeLayout;
import mezz.jei.gui.recipes.RecipesGui;
import mezz.jei.input.ClickedIngredient;
import mezz.jei.input.IClickedIngredient;
import mezz.jei.input.IShowsRecipeFocuses;
import mezz.jei.input.InputHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionUtils;
import net.minecraft.init.PotionTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.WorldServer;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod(modid = "ceqolframebench", name = "CE QoL Frame Benchmark", version = "test",
        clientSideOnly = true, dependencies = "required-after:ceqol;required-after:jei")
@JEIPlugin
public final class FrameBench implements IModPlugin {
    private static final long SECOND = 1_000_000_000L;
    private static final long ENTRY_WINDOW = 8 * SECOND;
    private static IJeiRuntime runtime;

    private final String suite = System.getProperty("framebench.suite", "hud");
    private final int heiRound = Integer.getInteger("framebench.round", 1);
    private final boolean heiEnabled = Boolean.getBoolean("framebench.enabled");
    private final boolean coldOnly = Boolean.getBoolean("framebench.coldOnly");
    private final boolean splitCold = Boolean.getBoolean("framebench.splitCold");
    private final boolean measureEntry = Boolean.getBoolean("framebench.measureEntry");
    private final long warmup = Integer.getInteger("framebench.warmup", 15) * SECOND;
    private final long duration = Integer.getInteger("framebench.seconds", 30) * SECOND;
    private final int rounds = Integer.getInteger("framebench.rounds", 5);
    private final long[] intervals = new long[65536];
    private final long[] actionTimes = new long[1024];
    private final long[] actionDurations = new long[1024];
    private final long[] actionDispatch = new long[1024], actionCategory = new long[1024];
    private final String[] actionPhases = new String[1024];
    private final String[] actionNames = new String[1024];
    private final int[] actionRound = new int[1024];
    private final String[] scopes = new String[1024];
    private final String[] conditions = new String[1024];
    private int actionCount, sampleCount, window, warmMenuTicks, operation, overlayFrames, totalWindows;
    private long started, steadyAt, endAt, lastFrame, nextOperation, actionStart;
    private long dispatchNanos, categoryNanos;
    private long openFinished;
    private long readySince;
    private long worldLaunch, firstWorldFrame, lastWorldFrame;
    private int targetSlot = -1;
    private int hoverX = -1, hoverY = -1, hoverFrames, pagesChanged;
    private volatile boolean serverReady;
    private volatile Throwable serverFailure;
    private boolean done, joining, initialized, on, drewHei, betweenWindows;
    private String scene, action;
    private GuiScreen inventory;
    private ItemStack skeleton, bone;
    private InputHandler input;
    private List<IShowsRecipeFocuses> focuses;
    private Method keys;
    private Field recipeLogic, recipeLayouts;
    private RecipesGui recipes;
    private IRecipeCategory<?> mobCategory;
    private ItemStack focusItem;
    private final IShowsRecipeFocuses hover = new IShowsRecipeFocuses() {
        @Override public IClickedIngredient<?> getIngredientUnderMouse(int x, int y) {
            return ClickedIngredient.create(focusItem, new Rectangle(x, y, 16, 16));
        }
        @Override public boolean canSetFocusWithMouse() { return true; }
    };

    @Mod.EventHandler public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Override public void onRuntimeAvailable(IJeiRuntime value) {
        runtime = value;
    }

    @SubscribeEvent public void overlay(RenderGameOverlayEvent.Post event) {
        if (initialized && event.getType() == RenderGameOverlayEvent.ElementType.ALL) overlayFrames++;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void drawn(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (event.getGui() == recipes) drewHei = true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void drawPinnedHover(GuiScreenEvent.DrawScreenEvent.Pre event) {
        if (event.getGui() != recipes || hoverX < 0) return;
        // The inactive window has no reliable pointer. Drive the original GUI's
        // draw once with a controlled location. Forge still posts its normal post event.
        event.setCanceled(true);
        recipes.drawScreen(hoverX, hoverY, event.getRenderPartialTicks());
        if (lastFrame >= steadyAt) hoverFrames++;
    }

    @SubscribeEvent
    public void frame(TickEvent.RenderTickEvent tick) {
        if (tick.phase != TickEvent.Phase.END || done || runtime == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        long now = System.nanoTime();
        try {
            if (!initialized) {
                prepare(mc, now);
                return;
            }
            if (betweenWindows) {
                betweenWindows = false;
                begin(mc);
                return;
            }
            if (!scene.equals("hei") && mc.currentScreen != null) {
                throw new AssertionError("Unexpected HUD screen: " + mc.currentScreen.getClass().getName());
            }
            if (action != null && ((targetSlot >= 0 && mc.player.inventory.currentItem == targetSlot)
                    || ("temperature_open".equals(action) && overlayFrames > 0)
                    || (drewHei && mc.currentScreen == recipes))) {
                recordAction(now);
                if (coldOnly && actionCount == 2) {
                    require("recipe_first".equals(actionNames[0]) && "uses_first".equals(actionNames[1]),
                            "Cold run must render the first R and U");
                    writeActions();
                    System.out.println("FRAMEBENCH_PASS twoColdQueries=true");
                    finish(mc, "FRAMEBENCH_COMPLETE");
                    return;
                }
            }
            if (action != null && now - actionStart >= 3 * SECOND) {
                throw new AssertionError("Timed out waiting for " + action);
            }
            drewHei = false;
            if (now >= steadyAt && now <= endAt && lastFrame >= steadyAt) {
                require(sampleCount < intervals.length, "Frame buffer exhausted");
                intervals[sampleCount++] = now - lastFrame;
            }
            lastFrame = now;
            if (now >= endAt) {
                writeWindow(now);
                if (++window == totalWindows) {
                    writeActions();
                    finish(mc, "FRAMEBENCH_COMPLETE");
                    return;
                }
                // Two adjacent pairs can end and start with the analysis visible.
                if (scene.equals("temperature") && on) {
                    HudConfig.analysisEnabled = false;
                    HudSettings.refreshFromConfig();
                }
                betweenWindows = true;
            } else if (now >= nextOperation && action == null) {
                operate(mc, now);
            }
        } catch (Throwable failure) {
            failure.printStackTrace();
            finish(mc, "FRAMEBENCH_FAILED");
        }
    }

    private void prepare(Minecraft mc, long now) throws Exception {
        if (!joining) {
            GuiScreen screen = mc.currentScreen;
            boolean mainMenu = screen instanceof GuiMainMenu || screen != null
                    && "lumien.custommainmenu.gui.GuiCustom".equals(screen.getClass().getName());
            if (!mainMenu || ++warmMenuTicks < 30) return;
            require(mc.gameSettings.getSoundLevel(SoundCategory.MASTER) == 0, "Benchmark must be muted");
            mc.gameSettings.pauseOnLostFocus = false;
            mc.gameSettings.hideGUI = false;
            joining = true;
            WorldSettings world = new WorldSettings(874351L, GameType.SURVIVAL, false, false, WorldType.FLAT);
            world.setGeneratorOptions("3;minecraft:bedrock,2*minecraft:dirt,minecraft:grass;1;");
            if (measureEntry) worldLaunch = System.nanoTime();
            mc.launchIntegratedServer("framebench-" + System.currentTimeMillis(), "CE QoL frame benchmark", world);
            return;
        }
        if (serverFailure != null) throw new AssertionError(serverFailure);
        if (mc.player == null || mc.world == null || !mc.isSingleplayer() || mc.currentScreen != null) return;
        if (measureEntry) recordWorldFrame(now);
        if (!serverReady) {
            // Setting the state once on the server keeps ordinary inventory and thirst sync active.
            if (warmMenuTicks++ != 30) return;
            mc.getIntegratedServer().addScheduledTask(() -> {
                try {
                    WorldServer world = mc.getIntegratedServer().getWorld(0);
                    EntityPlayerMP player = mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
                    dismissStarterOffer(player);
                    world.getGameRules().setOrCreateGameRule("doMobSpawning", "false");
                    world.getGameRules().setOrCreateGameRule("doDaylightCycle", "false");
                    world.getGameRules().setOrCreateGameRule("doWeatherCycle", "false");
                    world.getGameRules().setOrCreateGameRule("randomTickSpeed", "0");
                    world.setWorldTime(6000L);
                    int surface = world.getHeight(BlockPos.ORIGIN).getY();
                    player.connection.setPlayerLocation(0.5, surface + 1, 0.5, 0, 0);
                    player.inventory.setInventorySlotContents(0, new ItemStack(Items.STICK));
                    player.inventory.setInventorySlotContents(1, new ItemStack(Items.APPLE));
                    player.inventory.setInventorySlotContents(2,
                            PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM), PotionTypes.WATER));
                    SDCapabilities.getThirstData(player).setThirstLevel(12);
                    serverReady = true;
                } catch (Throwable error) {
                    serverFailure = error;
                }
            });
            return;
        }
        if (mc.player.inventory.getStackInSlot(2).isEmpty()
                || SDCapabilities.getThirstData(mc.player).getThirstLevel() >= 20 || !mc.player.onGround) return;
        require(!mc.player.isCreative() && QuickConfig.isThirstEnabled(), "Survival thirst HUD is unavailable");
        require(ThirstValueResolver.resolve(mc.player.inventory.getStackInSlot(0)) == null, "Stick has a thirst rule");
        ThirstValues apple = ThirstValueResolver.resolve(mc.player.inventory.getStackInSlot(1));
        ThirstValues water = ThirstValueResolver.resolve(mc.player.inventory.getStackInSlot(2));
        require(apple != null && apple.amount > 0, "Apple lacks a positive thirst rule");
        require(water != null && water.amount > 0, "Water bottle lacks a positive thirst rule");
        TemperatureSnapshot temperature = SDTemperatureHud.currentSnapshot();
        if (temperature == null || !temperature.hasBreakdown()) return;
        if (coldOnly) {
            if (readySince == 0) readySince = now;
            // Let the freshly joined fixture settle without opening any recipe result.
            if (now - readySince < 8 * SECOND) return;
        }
        if (measureEntry) {
            require(sampleCount >= 32 && now - firstWorldFrame >= ENTRY_WINDOW, "Incomplete world entry window");
            writeFrameIntervals(output().resolve("world-entry.csv"));
            System.out.println("FRAMEBENCH_WORLD_ENTRY frames=" + sampleCount + " openNs="
                    + (firstWorldFrame - worldLaunch));
        }
        System.out.println("FRAMEBENCH_READY suite=" + suite + " resolution=" + mc.displayWidth + "x" + mc.displayHeight
                + " fpsLimit=" + mc.gameSettings.limitFramerate + " distance=" + mc.gameSettings.renderDistanceChunks
                + " thirst=" + SDCapabilities.getThirstData(mc.player).getThirstLevel()
                + " apple=" + apple.amount + " water=" + water.amount);
        if ("hei".equals(suite)) {
            prepareHei(mc);
            totalWindows = 1;
        } else {
            totalWindows = rounds * 4;
        }
        initialized = true;
        begin(mc);
    }

    private void recordWorldFrame(long now) {
        if (firstWorldFrame == 0) firstWorldFrame = now;
        if (now - firstWorldFrame > ENTRY_WINDOW) return;
        if (lastWorldFrame != 0) {
            require(sampleCount < intervals.length, "World frame buffer exhausted");
            intervals[sampleCount++] = now - lastWorldFrame;
        }
        lastWorldFrame = now;
    }

    private static void dismissStarterOffer(EntityPlayerMP player) throws Exception {
        // The fixture represents an established player. The pack queues an introduction
        // dialog about a minute after a fresh login, which pauses the integrated world.
        Class<?> type = Class.forName("com.quqi.mstweaker.starter.StarterBaubleService");
        Object service = type.getMethod("get").invoke(null);
        if (service != null) {
            Map<?, ?> offers = (Map<?, ?>) accessibleField(type, "pendingOffers").get(service);
            if (offers.remove(player.getUniqueID()) != null) {
                System.out.println("FRAMEBENCH_SETUP dismissed the test player's queued starter offer");
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void prepareHei(Minecraft mc) throws Exception {
        for (Feature feature : new Feature[]{Feature.SCRIPTED_DROPS, Feature.LYCANITES_DROPS, Feature.LOOT_TABLE_DROPS}) {
            require(feature.enabled() == heiEnabled, "Wrong active HEI feature state " + feature);
        }
        inventory = new GuiInventory(mc.player);
        skeleton = new ItemStack(Items.SPAWN_EGG);
        ItemMonsterPlacer.applyEntityIdToItemStack(skeleton, new ResourceLocation("minecraft:skeleton"));
        bone = new ItemStack(Items.BONE);
        input = Internal.getInputHandler();
        keys = InputHandler.class.getDeclaredMethod("handleFocusKeybinds", int.class);
        keys.setAccessible(true);
        focuses = (List<IShowsRecipeFocuses>) accessibleField(InputHandler.class, "showsRecipeFocuses").get(input);
        recipes = (RecipesGui) runtime.getRecipesGui();
        recipeLogic = accessibleField(RecipesGui.class, "logic");
        recipeLayouts = accessibleField(RecipesGui.class, "recipeLayouts");
        mobCategory = runtime.getRecipeRegistry().getRecipeCategory(JEIConfig.MOB);
        require(mobCategory != null, "The JER mob category must be present in both arms");
        System.out.println("FRAMEBENCH_REGISTRY recipes="
                + runtime.getRecipeRegistry().getRecipeWrappers(mobCategory).size() + " supplements=" + heiEnabled);
        mc.displayGuiScreen(inventory);
    }

    private void begin(Minecraft mc) throws Exception {
        boolean hei = "hei".equals(suite);
        scene = hei ? "hei" : (window < rounds * 2 ? "temperature" : "thirst");
        on = hei ? heiEnabled : (window % 4 == 1 || window % 4 == 2);
        boolean visible = scene.equals("temperature") && on;
        System.out.println("FRAMEBENCH_WINDOW scene=" + scene + " round=" + round()
                + " enabled=" + on + " warmup=" + warmup / SECOND + " seconds=" + duration / SECOND);
        started = System.nanoTime();
        // The same HUD render handler reads the ordinary live client settings.
        HudConfig.analysisEnabled = visible;
        HudConfig.analysis.displayMode = AnalysisDisplayMode.ALWAYS;
        HudSettings.refreshFromConfig();
        ThirstPreviewConfig.showHud = !scene.equals("thirst") || on;
        mc.player.inventory.currentItem = 0;
        sampleCount = operation = overlayFrames = hoverFrames = pagesChanged = 0;
        lastFrame = 0;
        steadyAt = coldOnly ? Long.MAX_VALUE : started + warmup;
        endAt = coldOnly ? started + 15 * SECOND : steadyAt + duration;
        nextOperation = scene.equals("temperature") ? Long.MAX_VALUE : started;
        if (visible) startAction("temperature_open", started);
    }

    private void operate(Minecraft mc, long now) throws Exception {
        if (scene.equals("thirst")) {
            targetSlot = (++operation) % 3;
            startAction("hotbar_" + targetSlot, now);
            KeyBinding.onTick(mc.gameSettings.keyBindsHotbar[targetSlot].getKeyCode());
            nextOperation += SECOND / 2;
            return;
        }
        int step = operation++;
        if (step % 4 == 0 || step % 4 == 2) {
            hoverX = hoverY = -1;
            mc.displayGuiScreen(inventory);
            boolean uses = step % 4 == 2;
            startAction((uses ? "uses" : "recipe") + (step < 4 ? "_first" : "_repeat"), System.nanoTime());
            focusItem = uses ? skeleton : bone;
            int key = (uses ? KeyBindings.showUses : KeyBindings.showRecipe).getKeyCode();
            focuses.add(0, hover);
            try {
                if (step < 4) System.out.println("FRAMEBENCH_COLD_DISPATCH_START " + action + " " + Instant.now());
                long dispatchStart = System.nanoTime();
                require(Boolean.TRUE.equals(keys.invoke(input, key)), "HEI rejected query key");
                dispatchNanos = System.nanoTime() - dispatchStart;
            } finally {
                focuses.remove(0);
            }
            require(mc.currentScreen == recipes, "HEI result screen did not open");
            long categoryStart = System.nanoTime();
            IRecipeGuiLogic logic = (IRecipeGuiLogic) recipeLogic.get(recipes);
            require(logic.getRecipeCategories().contains(mobCategory), "Query omitted the JER mob category");
            logic.setRecipeCategory(mobCategory);
            categoryNanos = System.nanoTime() - categoryStart;
            openFinished = System.nanoTime();
            if (step < 4) System.out.println("FRAMEBENCH_COLD_DISPATCH_END " + action + " " + Instant.now());
        } else {
            IRecipeGuiLogic logic = (IRecipeGuiLogic) recipeLogic.get(recipes);
            String pageBefore = logic.getPageString();
            startAction("next_page", System.nanoTime());
            logic.nextPage();
            if (!logic.getPageString().equals(pageBefore)) pagesChanged++;
        }
        nextOperation += SECOND / 2;
    }

    private void startAction(String name, long now) {
        action = name;
        actionStart = now;
        dispatchNanos = categoryNanos = 0;
        if (splitCold) HeiPhases.arm();
    }

    private void recordAction(long now) throws Exception {
        boolean first = action.endsWith("_first") || "temperature_open".equals(action);
        if (first || actionStart >= steadyAt) {
            require(actionCount < actionNames.length, "Action buffer exhausted");
            actionTimes[actionCount] = actionStart - started;
            actionDurations[actionCount] = now - actionStart;
            actionDispatch[actionCount] = dispatchNanos;
            actionCategory[actionCount] = categoryNanos;
            actionPhases[actionCount] = splitCold ? HeiPhases.finish(openFinished, now) : ",,,,";
            actionNames[actionCount] = action;
            actionRound[actionCount] = round();
            scopes[actionCount] = scene;
            conditions[actionCount++] = on ? "on" : "off";
        }
        action = null;
        targetSlot = -1;
        if (scene.equals("hei")) positionHover();
    }

    @SuppressWarnings("unchecked")
    private void positionHover() throws Exception {
        hoverX = hoverY = -1;
        for (RecipeLayout layout : (List<RecipeLayout>) recipeLayouts.get(recipes)) {
            for (IGuiIngredient<ItemStack> ingredient : layout.getItemStacks().getGuiIngredients().values()) {
                if (ingredient.isInput() || ingredient.getDisplayedIngredient() == null
                        || !(ingredient instanceof GuiIngredient)) continue;
                Rectangle slot = ((GuiIngredient<?>) ingredient).getRect();
                int x = layout.getPosX() + slot.x + slot.width / 2;
                int y = layout.getPosY() + slot.y + slot.height / 2;
                if (layout.getGuiIngredientUnderMouse(x, y) != ingredient) continue;
                hoverX = x;
                hoverY = y;
                return;
            }
        }
        require(hoverX >= 0, "The current result page has no hoverable drop slot");
    }

    private int round() {
        return scene.equals("hei") ? heiRound : (window / 2) % rounds + 1;
    }

    private void writeWindow(long now) throws Exception {
        require(!coldOnly, "Cold recipe queries did not render in time");
        require(sampleCount >= duration / SECOND * 8, "Too few frames in the sampling window");
        if (!scene.equals("hei")) {
            require(overlayFrames > 0 && Minecraft.getMinecraft().currentScreen == null, "HUD did not render");
        } else {
            require(hoverFrames > 0 && pagesChanged > 0,
                    "No rendered hover or page turn: hover=" + hoverFrames + " pageChanges=" + pagesChanged);
        }
        Path report = output().resolve(scene + "-" + round() + "-" + (on ? "on" : "off") + "-frames.csv");
        writeFrameIntervals(report);
        System.out.println("FRAMEBENCH_PASS scene=" + scene + " round=" + round() + " enabled=" + on
                + " frames=" + sampleCount + " elapsedNs=" + (now - started)
                + " hoverFrames=" + hoverFrames + " pageChanges=" + pagesChanged);
    }

    private void writeFrameIntervals(Path report) throws Exception {
        try (BufferedWriter writer = Files.newBufferedWriter(report, StandardCharsets.UTF_8)) {
            writer.write("frame_ns\n");
            for (int i = 0; i < sampleCount; i++) {
                writer.write(Long.toString(intervals[i]));
                writer.newLine();
            }
        }
    }

    private void writeActions() throws Exception {
        try (BufferedWriter writer = Files.newBufferedWriter(output().resolve("actions-" + suite + ".csv"),
                StandardCharsets.UTF_8)) {
            writer.write("scene,round,condition,action,offset_ns,elapsed_ns,dispatch_ns,category_ns,"
                    + "layout_ns,layout_calls,await_draw_ns,draw_ns,frame_tail_ns\n");
            for (int i = 0; i < actionCount; i++) {
                writer.write(scopes[i] + "," + actionRound[i] + "," + conditions[i] + "," + actionNames[i]
                        + "," + actionTimes[i] + "," + actionDurations[i] + "," + actionDispatch[i] + "," + actionCategory[i]
                        + "," + actionPhases[i]);
                writer.newLine();
            }
        }
    }

    private static Path output() throws Exception {
        return Files.createDirectories(Paths.get(System.getProperty("framebench.output", "../measurements")));
    }

    private static Field accessibleField(Class<?> owner, String name) throws Exception {
        Field result = owner.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    private void finish(Minecraft mc, String marker) {
        done = true;
        System.out.println(marker);
        mc.shutdown();
    }

    private static void require(boolean passed, String reason) {
        if (!passed) throw new AssertionError(reason);
    }

    /** Calls are inserted into the disposable pinned HEI JAR for a split cold run. */
    public static final class HeiPhases {
        private static boolean armed;
        private static long startedLayout, layoutTime, drawStart, drawEnd;
        private static int layoutDepth, layoutCalls;

        static void arm() {
            layoutDepth = layoutCalls = 0;
            startedLayout = layoutTime = drawStart = drawEnd = 0;
            armed = true;
        }

        public static void enterLayout() {
            if (armed && layoutDepth++ == 0) startedLayout = System.nanoTime();
        }

        public static void exitLayout() {
            if (armed && --layoutDepth == 0) {
                layoutTime += System.nanoTime() - startedLayout;
                layoutCalls++;
            }
        }

        public static void enterDraw() {
            if (armed && drawStart == 0) drawStart = System.nanoTime();
        }

        public static void exitDraw() {
            if (armed && drawEnd == 0) drawEnd = System.nanoTime();
        }

        static String finish(long opened, long frameEnd) {
            armed = false;
            require(layoutDepth == 0 && layoutCalls > 0 && opened > 0 && drawStart >= opened
                    && drawEnd >= drawStart && frameEnd >= drawEnd, "Incomplete cold HEI phase measurement");
            return layoutTime + "," + layoutCalls + "," + (drawStart - opened) + ","
                    + (drawEnd - drawStart) + "," + (frameEnd - drawEnd);
        }
    }
}
