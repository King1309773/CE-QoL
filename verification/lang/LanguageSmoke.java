package smoke;

import ichttt.mods.firstaid.api.CapabilityExtendedHealthSystem;
import ichttt.mods.firstaid.api.damagesystem.AbstractPlayerDamageModel;
import ichttt.mods.firstaid.client.gui.GuiHealthScreen;
import java.io.File;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Exercises a real First Aid screen and the client locale in a disposable world. */
@Mod(modid = "languagesmoke", name = "CE QoL language regression", version = "test",
        clientSideOnly = true, dependencies = "required-after:firstaid;required-after:ceqol")
public final class LanguageSmoke {
    private final Minecraft mc = Minecraft.getMinecraft();
    private final long deadline = System.nanoTime() + 180_000_000_000L;
    private int menuTicks;
    private int worldTicks;
    private int stage;
    private int frames;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || stage >= 2) return;
        try {
            require(System.nanoTime() < deadline, "Timed out at stage " + stage);
            if (stage == 0 && isMainMenu(mc.currentScreen) && ++menuTicks >= 12) {
                WorldSettings settings = new WorldSettings(21495L, GameType.SURVIVAL,
                        false, false, WorldType.FLAT);
                settings.setGeneratorOptions("3;minecraft:bedrock;1;");
                mc.gameSettings.pauseOnLostFocus = false;
                stage = 1;
                String name = "language-smoke-" + Long.toHexString(System.currentTimeMillis());
                mc.launchIntegratedServer(name, "CE QoL language test", settings);
            } else if (stage == 1 && mc.player != null && mc.world != null && mc.currentScreen == null
                    && ++worldTicks >= 20) {
                AbstractPlayerDamageModel model = mc.player.getCapability(CapabilityExtendedHealthSystem.INSTANCE, null);
                require(model != null, "First Aid player capability missing");
                mc.displayGuiScreen(new GuiHealthScreen(model));
                stage = 2;
            }
        } catch (Throwable error) {
            fail(error);
        }
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || stage != 2 || ++frames < 3) return;
        try {
            verify();
            System.out.println("LANGUAGE_SMOKE_COMPLETE");
            stage = 3;
            mc.shutdown();
        } catch (Throwable error) {
            fail(error);
        }
    }

    private void verify() throws Exception {
        require(mc.currentScreen instanceof GuiHealthScreen, "First Aid screen did not open");
        GuiHealthScreen screen = (GuiHealthScreen) mc.currentScreen;
        String head = screen.getButtons().stream().filter(button -> button.id == 1)
                .map(button -> button.displayString).findFirst().orElseThrow(AssertionError::new);
        String globalHead = I18n.format("gui.head");
        String mode = System.getProperty("smoke.languageMode", "pack");
        System.out.println("LANGUAGE_HEAD mode=" + mode + " screen=" + head + " global=" + globalHead);

        if ("pack".equals(mode)) {
            require("头颅编辑".equals(globalHead), "Expected original collision in shared gui.head: " + globalHead);
            require("头部".equals(head), "First Aid head label should be 头部; got " + head);
            translated("container.reforging_station", "锻造台");
            translated("quality.mythic.name", "神话的");
        } else if ("custom".equals(mode)) {
            require("自定义头部".equals(globalHead) && globalHead.equals(head), "Custom label was overridden");
            translated("container.reforging_station", "自定义重铸台");
        } else if ("off".equals(mode)) {
            require("头".equals(globalHead) && globalHead.equals(head), "Unexpected First Aid native translation");
            translated("container.reforging_station", "重铸台");
            translated("item.emerald_ring.name", "绿宝石戒指");
            translated("quality.attuned.name", "调谐");
        } else if ("supplements-disabled".equals(mode)) {
            require("头颅编辑".equals(globalHead) && globalHead.equals(head), "First Aid correction was not switched off");
            translated("container.reforging_station", "锻造台");
            translated("hei.tooltip.search.title", "hei.tooltip.search.title");
            require(!I18n.format("ceqol.features.title").startsWith("ceqol."),
                    "Disabling supplements removed CE QoL's own translation");
        } else if ("english".equals(mode)) {
            require("Head".equals(globalHead) && globalHead.equals(head), "English First Aid label changed");
            translated("container.reforging_station", "Reforging Station");
        } else {
            throw new AssertionError("Unknown smoke mode " + mode);
        }

        if (!"english".equals(mode) && !"supplements-disabled".equals(mode)) {
            translated("hei.tooltip.search.title", "搜索配方");
            translated("key.refinedstorage.openWirelessCraftingGrid", "打开无线合成终端");
            translated("item.elementalend.earth_eye.tooltip", "可以在丛林神庙中找到。");
        }
        if (Boolean.getBoolean("smoke.v4")) {
            Item earthEye = Item.getByNameOrId("elementalend:earth_eye");
            require(earthEye != null, "Elemental End eye missing from the full pack");
            require("自然之眼".equals(new ItemStack(earthEye).getDisplayName()), "Elemental End item name not translated");
        }

        for (GuiButton button : screen.getButtons()) {
            if (button.id == 5) require(I18n.format("gui.body").equals(button.displayString), "Body label changed");
        }

        String captures = System.getProperty("smoke.captures");
        if (captures != null) {
            File screenshot = new File(captures, "first-aid.png");
            ImageIO.write(ScreenShotHelper.createScreenshot(mc.displayWidth, mc.displayHeight, mc.getFramebuffer()),
                    "png", screenshot);
        }
    }

    private static void translated(String key, String expected) {
        String actual = I18n.format(key);
        System.out.println("LANGUAGE_TRANSLATION " + key + "=" + actual);
        require(expected.equals(actual), "Expected " + expected + " for " + key + "; got " + actual);
    }

    private static boolean isMainMenu(GuiScreen screen) {
        return screen instanceof GuiMainMenu || (screen != null
                && "lumien.custommainmenu.gui.GuiCustom".equals(screen.getClass().getName()));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private void fail(Throwable error) {
        stage = 3;
        error.printStackTrace();
        System.out.println("LANGUAGE_SMOKE_FAILED");
        mc.shutdown();
    }
}
