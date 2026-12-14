package smoke;

import java.io.BufferedWriter;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import jeresources.jei.JEIConfig;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JEIPlugin;
import mezz.jei.gui.recipes.IRecipeGuiLogic;
import mezz.jei.gui.recipes.RecipesGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

@Mod(modid = "ceqolvariantbench", name = "CE QoL variant query benchmark", version = "test",
        clientSideOnly = true, dependencies = "required-after:ceqol;required-after:jei")
@JEIPlugin
public final class VariantQueryBench implements IModPlugin {
    private static final int WARMUP = 12;
    private static final int BLOCK = 16;
    private static final int SAMPLES = 4 * BLOCK;
    private static final long WAIT_NS = 4_000_000_000L;
    private static IJeiRuntime runtime;

    private final List<String> samples = new ArrayList<>();
    private final RayTraceResult[] targets = new RayTraceResult[2];
    private boolean joining, done;
    private int menuTicks, ticks, settledTicks, nextQueryTick, completed, key;
    private int originalKey;
    private KeyModifier originalModifier;
    private KeyBinding binding;
    private RecipesGui recipes;
    private IRecipeGuiLogic logic;
    private Field preparation;
    private long pressedAt, handlerNs, prepNs, drawStartedAt, drawnAt;
    private boolean alternating;
    private int variant;

    @Mod.EventHandler public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Override public void onRuntimeAvailable(IJeiRuntime value) {
        runtime = value;
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done || runtime == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        ticks++;
        try {
            if (!joining) {
                prepareWorld(mc);
                return;
            }
            if (mc.world == null || mc.player == null || !mc.isSingleplayer()) return;
            if (pressedAt != 0) {
                require(System.nanoTime() - pressedAt < WAIT_NS, "Timed out awaiting HEI draw");
                return;
            }
            if (mc.currentScreen != null) return;
            if (recipes == null) {
                if (!mc.player.onGround || ++settledTicks < 140) return;
                prepareQueries(mc);
            }
            if (ticks >= nextQueryTick) query(mc);
        } catch (Throwable failure) {
            fail(mc, failure);
        }
    }

    private void prepareWorld(Minecraft mc) {
        GuiScreen screen = mc.currentScreen;
        if (!(screen instanceof GuiMainMenu) && (screen == null
                || !"lumien.custommainmenu.gui.GuiCustom".equals(screen.getClass().getName()))) return;
        if (++menuTicks < 30) return;
        require(mc.gameSettings.getSoundLevel(SoundCategory.MASTER) == 0, "Benchmark must run muted");
        mc.gameSettings.pauseOnLostFocus = false;
        joining = true;
        WorldSettings settings = new WorldSettings(874351L, GameType.SURVIVAL, false, false, WorldType.FLAT);
        settings.setGeneratorOptions("3;minecraft:bedrock;1;");
        mc.launchIntegratedServer("ceqol-variant-bench-" + System.currentTimeMillis(),
                "CE QoL variant query benchmark", settings);
    }

    private void prepareQueries(Minecraft mc) throws Exception {
        binding = Arrays.stream(mc.gameSettings.keyBindings)
                .filter(candidate -> "key.ceqol.mob_drops".equals(candidate.getKeyDescription()))
                .findFirst().orElseThrow(() -> new AssertionError("Missing crosshair key binding"));
        originalKey = binding.getKeyCode();
        originalModifier = binding.getKeyModifier();
        key = Keyboard.KEY_F8;
        while (key < 255 && keyUsed(mc.gameSettings.keyBindings, key)) key++;
        require(key < 255, "No unused test key");
        binding.setKeyModifierAndCode(KeyModifier.NONE, key);
        KeyBinding.resetKeyBindingArrayAndHash();
        targets[0] = new RayTraceResult(targetDawon(mc, 1));
        targets[1] = new RayTraceResult(targetDawon(mc, 2));
        recipes = (RecipesGui) runtime.getRecipesGui();
        logic = (IRecipeGuiLogic) field(RecipesGui.class, "logic").get(recipes);
        preparation = field(Class.forName("dev.rlcraftceaddons.ceqol.compat.drops.TargetedMobDrops"),
                "benchmarkVariantPreparationNanos");
        System.out.println("VARIANT_BENCH_READY title=" + mc.getLanguageManager().getCurrentLanguage().getLanguageCode()
                + " resolution=" + mc.displayWidth + "x" + mc.displayHeight + " warmups=" + WARMUP
                + " samplesPerCase=" + 2 * BLOCK);
    }

    private void query(Minecraft mc) throws Exception {
        int sample = completed - WARMUP;
        int block = sample < 0 ? 1 : sample / BLOCK;
        alternating = block == 1 || block == 2;
        variant = alternating ? (completed & 1) : 0;
        mc.objectMouseOver = targets[variant];
        preparation.setLong(null, -1);
        drawStartedAt = drawnAt = 0;
        pressedAt = System.nanoTime();
        KeyBinding.onTick(key);
        MinecraftForge.EVENT_BUS.post(new InputEvent.KeyInputEvent());
        handlerNs = System.nanoTime() - pressedAt;
        prepNs = preparation.getLong(null);
        require(mc.currentScreen == recipes && prepNs > 0, "The real hotkey did not open the measured HEI path");
        require(logic.getSelectedRecipeCategory().getUid().equals(JEIConfig.MOB), "Unexpected HEI category");
        if (completed < 2) {
            Object value = logic.getRecipeLayouts(0, 0, 0).get(0).getFocus().getValue();
            require("LiveVariantFocus".equals(value.getClass().getSimpleName())
                    && ((String) field(value.getClass(), "id").get(value)).endsWith("/0/" + (variant + 1)),
                    "Timed path did not use the selected live variant");
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void beforeDraw(GuiScreenEvent.DrawScreenEvent.Pre event) {
        if (pressedAt != 0 && event.getGui() == recipes && drawStartedAt == 0) drawStartedAt = System.nanoTime();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void afterDraw(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (pressedAt != 0 && event.getGui() == recipes && drawnAt == 0) drawnAt = System.nanoTime();
    }

    @SubscribeEvent public void frame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done || pressedAt == 0 || drawnAt == 0) return;
        long endedAt = System.nanoTime();
        Minecraft mc = Minecraft.getMinecraft();
        try {
            require(prepNs <= handlerNs && drawStartedAt > pressedAt && drawnAt >= drawStartedAt,
                    "Invalid query timing");
            if (completed >= WARMUP) {
                String mode = alternating ? "alternating" : "same";
                samples.add(mode + "," + (completed - WARMUP) + "," + (variant + 1) + "," + prepNs + "," + handlerNs
                        + "," + (drawnAt - drawStartedAt) + "," + (drawnAt - pressedAt) + "," + (endedAt - pressedAt));
            }
            pressedAt = 0;
            recipes.close();
            nextQueryTick = ticks + 3;
            if (++completed == WARMUP + SAMPLES) {
                Path file = Paths.get("../variant-query.csv");
                try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                    writer.write("mode,sample,variant,prep_ns,handler_ns,gui_draw_ns,gui_complete_ns,frame_ns\n");
                    for (String sample : samples) {
                        writer.write(sample);
                        writer.newLine();
                    }
                }
                System.out.println("VARIANT_BENCH_COMPLETE rows=" + samples.size() + " file=" + file);
                stop(mc);
            }
        } catch (Throwable failure) {
            fail(mc, failure);
        }
    }

    @SuppressWarnings("unchecked")
    private static Entity targetDawon(Minecraft mc, int variant) throws Exception {
        Entity entity = EntityList.createEntityByIDFromName(new ResourceLocation("lycanitesmobs:dawon"), mc.world);
        require(entity != null, "Missing Dawon fixture");
        entity.getClass().getMethod("setSubspecies", int.class).invoke(entity, 0);
        entity.getClass().getMethod("setVariant", int.class).invoke(entity, variant);
        Class<?> creature = Class.forName("com.lycanitesmobs.core.entity.BaseCreatureEntity");
        DataParameter<Byte> data = (DataParameter<Byte>) field(creature, "VARIANT").get(null);
        entity.getDataManager().set(data, (byte) variant);
        return entity;
    }

    private static boolean keyUsed(KeyBinding[] bindings, int key) {
        return Arrays.stream(bindings).anyMatch(candidate -> candidate.getKeyCode() == key);
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private void fail(Minecraft mc, Throwable failure) {
        failure.printStackTrace();
        System.out.println("VARIANT_BENCH_FAILED " + failure);
        stop(mc);
    }

    private void stop(Minecraft mc) {
        done = true;
        if (binding != null) {
            binding.setKeyModifierAndCode(originalModifier, originalKey);
            KeyBinding.resetKeyBindingArrayAndHash();
        }
        mc.shutdown();
    }
}
