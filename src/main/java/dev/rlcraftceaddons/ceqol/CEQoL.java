package dev.rlcraftceaddons.ceqol;

import com.northwestwind.forgeautofish.AutoFishModule;
import dev.rlcraftceaddons.ceqol.client.tools.ClientTools;
import dev.rlcraftceaddons.ceqol.client.tools.ToolSettings;
import dev.rlcraftceaddons.ceqol.compat.drops.MobDropLookupShortcut;
import dev.rlcraftceaddons.ceqol.compat.freecam.FreeCamCullingCamera;
import dev.rlcraftceaddons.ceqol.compat.ime.FullscreenIme;
import dev.rlcraftceaddons.ceqol.compat.lang.FirstAidHeadLabel;
import dev.rlcraftceaddons.ceqol.compat.lang.SupplementalChinesePack;
import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.config.FeatureConfig;
import dev.rlcraftceaddons.reforgingquality.ReforgingQuality;
import dev.rlcraftceaddons.sdtemperaturehud.SDTemperatureHud;
import dev.rlcraftceaddons.thirstpreview.ThirstPreview;
import dev.rlcraftceaddons.visualcontrols.VisualControls;
import dev.rlcraftceaddons.ceqol.compat.memory.SessionCleanup;
import dev.rlcraftceaddons.ceqol.compat.mining.MiningResync;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.event.FMLConstructionEvent;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/** The CE QoL features retain their existing resources and settings. */
@Mod(modid = CEQoL.MODID, name = "CE QoL", version = "1.7.5",
        acceptedMinecraftVersions = "[1.12.2]", clientSideOnly = true,
        acceptableRemoteVersions = "*",
        dependencies = "required-after:simpledifficulty@[0.3.9,0.4);required-after:qualitytools@[1.0.7_for_1.12.2];after:appleskin;after:controlling",
        guiFactory = "dev.rlcraftceaddons.ceqol.client.CEQoLGuiFactory")
public final class CEQoL {
    public static final String MODID = "ceqol";
    private static dev.rlcraftceaddons.ceqol.presets.PresetService presetService;
    public static dev.rlcraftceaddons.ceqol.presets.PresetService presets() {
        if(presetService==null)throw new IllegalStateException("CE QoL is not initialized");return presetService;
    }

    private final MiningResync mining = new MiningResync();
    private final SessionCleanup cleanup = new SessionCleanup();

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        mining.starting(event.getServer());
        cleanup.starting(event.getServer());
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        dev.rlcraftceaddons.ceqol.compat.rs.TransferGuard.clear();
        mining.stopped();
        cleanup.stopped();
    }

    @Mod.EventHandler
    public void construct(FMLConstructionEvent event) {
        if (!FMLCommonHandler.instance().getSide().isClient()) return;
        // Forge refreshes the initial resource packs before sending pre-init.
        FeatureConfig.get();
        if (Feature.CHINESE_TRANSLATIONS.enabled()) SupplementalChinesePack.install();
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        if (event.getSide().isClient()) {
            presetService=new dev.rlcraftceaddons.ceqol.presets.PresetService(event.getModConfigurationDirectory().toPath(),
                    new dev.rlcraftceaddons.ceqol.presets.TemperaturePresetBridge());
            new ThirstPreview().preInit(event);
            ToolSettings.load(event.getModConfigurationDirectory());
            try {dev.rlcraftceaddons.ceqol.config.AutoFishConfig.load(new java.io.File(event.getModConfigurationDirectory(),"ceqol.cfg"));}
            catch(java.io.IOException | RuntimeException failure) {event.getModLog().error("Fishing preferences could not be saved; using current defaults",failure);}
        }
    }

    private static long step(String feature,long start) {
        long now=System.nanoTime();
        org.apache.logging.log4j.LogManager.getLogger("CE QoL").debug("Init {} took {} us",feature,(now-start)/1000);
        return System.nanoTime();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (!event.getSide().isClient()) return;
        long start=System.nanoTime();
        new ReforgingQuality().init(event);
        start=step("reforge",start);
        new VisualControls().init(event);
        start=step("controls",start);
        new SDTemperatureHud().initialize(event);
        start=step("temperature",start);
        MobDropLookupShortcut.register();
        start=step("drops",start);
        FreeCamCullingCamera.register();
        start=step("camera",start);
        FullscreenIme.register();
        start=step("ime",start);
        AutoFishModule.initialize();
        start=step("fishing",start);
        ClientTools.register();
        start=step("tools",start);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(mining);
        cleanup.register();
        step("cleanup",start);
        if (Feature.CHINESE_TRANSLATIONS.enabled()) FirstAidHeadLabel.register();
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        // Keep thirst preview registration after other HUD owners' initialization.
        if (event.getSide().isClient()) new ThirstPreview().postInit(event);
    }
}
