package smoke;

import com.charles445.simpledifficulty.api.SDCapabilities;
import com.charles445.simpledifficulty.api.temperature.ITemperatureCapability;
import com.charles445.simpledifficulty.api.temperature.ITemperatureModifier;
import com.charles445.simpledifficulty.api.temperature.TemperatureRegistry;
import com.northwestwind.forgeautofish.AutoFishSettings;
import com.northwestwind.forgeautofish.handler.AutoFishHandler;
import com.northwestwind.forgeautofish.keybind.KeyBinds;
import com.tmtravlr.qualitytools.QualityToolsHelper;
import com.tmtravlr.qualitytools.config.ConfigLoader;
import com.tmtravlr.qualitytools.config.QualityEntry;
import com.tmtravlr.qualitytools.config.QualityType;
import com.tmtravlr.qualitytools.reforging.BlockReforgingStation;
import com.tmtravlr.qualitytools.reforging.GuiButtonReforgingStation;
import com.tmtravlr.qualitytools.reforging.GuiReforgingStation;
import com.tmtravlr.qualitytools.reforging.TileEntityReforgingStation;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import dev.rlcraftceaddons.sdtemperaturehud.client.HudSettings;
import dev.rlcraftceaddons.sdtemperaturehud.client.TemperatureHudRenderer;
import dev.rlcraftceaddons.sdtemperaturehud.integration.SimpleDifficultyTemperatureSource;
import dev.rlcraftceaddons.sdtemperaturehud.temperature.TemperatureSnapshot;
import dev.rlcraftceaddons.sdtemperaturehud.client.layout.HudBounds;
import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.sdtemperaturehud.temperature.TemperatureWarningLevel;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

/** Test-only client, exercising an actual station in a disposable integrated world. */
@Mod(modid = "reforgesmoke", name = "Reforge candidate regression", version = "test",
        clientSideOnly = true, dependencies = "required-after:qualitytools;required-after:ceqol")
public final class ReforgeSmoke {
    private static final String STATION_SCREEN =
            "dev.rlcraftceaddons.reforgingquality.QualityStationScreen";
    private static final String TOGGLE_KEY = "reforgingquality.preview.toggle";
    private static final String[] POOLS = {"tools", "bows", "trinkets"};
    private static final int[] POOL_COUNTS = {21, 9, 24};
    private static final String LUCK_TAG = "reforgingLuck";
    private static final float FIRST_LUCK = 12.75F;
    private static final float SECOND_LUCK = 27.5F;
    private final Minecraft mc = Minecraft.getMinecraft();
    private final AtomicReference<Throwable> serverError = new AtomicReference<>();
    private final long deadline = System.nanoTime() + 180_000_000_000L;
    private final boolean expectOdds = Boolean.getBoolean("smoke.expectOdds");
    private final boolean expectLuck = Boolean.getBoolean("smoke.expectReforgeLuck");
    private final boolean expectOddsHelp = Boolean.getBoolean("smoke.expectReforgeOddsHelp");
    private final boolean expectReforgeAttempts = Boolean.getBoolean("smoke.expectReforgeAttempts");
    private final boolean expectReforgeSearch = Boolean.getBoolean("smoke.expectReforgeSearch");
    private final boolean expectReforgeTargets = Boolean.getBoolean("smoke.expectReforgeTargets");
    private final boolean expectSavedTargets = Boolean.getBoolean("smoke.expectReforgeSavedTargets");
    private final boolean expectNamedTargets = Boolean.getBoolean("smoke.expectReforgeNamedTargets");
    private final boolean expectTargetNotice = Boolean.getBoolean("smoke.expectReforgeTargetNotice");
    private final boolean expectTargetProtection = Boolean.getBoolean("smoke.expectReforgeTargetProtection");
    private final boolean noticeDisabled = Boolean.getBoolean("smoke.disableTargetNotice");
    private int noticeWaitFrames;
    private int protectionFrames;
    private final boolean checkSavedTargetsRestart = Boolean.getBoolean("smoke.checkReforgeSavedTargetsRestart");
    private final boolean expectSelectionMemory = Boolean.getBoolean("smoke.expectSelectionMemory");
    private final boolean measurePreviewLayout = Boolean.getBoolean("smoke.measurePreviewLayout");
    private final List<String> layoutSamples = new ArrayList<>();
    private long layoutPreviousFrame, layoutOpenedAt;
    private int layoutFrame;
    private int startupTicks;
    private int stage;
    private int scenario;
    private boolean finished;
    private Container originalClient;
    private volatile Container originalServer;
    private volatile TileEntityReforgingStation station;
    private volatile BlockPos stationPos;
    private volatile boolean serverReady;
    private volatile boolean serverVerified;
    private volatile List<ItemStack> serverBefore;
    private volatile Float expectedServerStamp;
    private boolean luckChecked;
    private boolean attemptsChecked;
    private boolean searchChecked;
    private List<ItemStack> clientBefore;
    private ItemStack cursorBefore;
    private Object preview;
    private Object closedStation;
    private GuiButton reforge;
    private List<String> observedHelpTooltip;
    private int rememberedSelection;
    private int rememberedListOffset;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        System.out.println("REFORGE_SMOKE_INIT");
    }

    @SubscribeEvent
    public void start(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || stage != 0 || finished
                || !isMainMenu(mc.currentScreen) || ++startupTicks < 12) return;
        try {
            if (expectSelectionMemory || measurePreviewLayout) {
                require(mc.gameSettings.getSoundLevel(SoundCategory.MASTER) == 0F, "Fixture master volume is not zero");
            }
            System.out.println("REFORGE_SMOKE_MENU screen=" + mc.currentScreen.getClass().getName());
            String name = "reforge-smoke-" + Long.toHexString(System.currentTimeMillis());
            WorldSettings settings = new WorldSettings(874351L, GameType.SURVIVAL,
                    false, false, WorldType.FLAT);
            settings.setGeneratorOptions("3;minecraft:bedrock;1;");
            mc.gameSettings.pauseOnLostFocus = false;
            stage = 1;
            mc.launchIntegratedServer(name, "Reforge candidate fixture", settings);
        } catch (Throwable error) {
            fail(error);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void guiOpen(GuiOpenEvent event) {
        if (event.getGui() != null && event.getGui().getClass() == GuiReforgingStation.class) {
            originalClient = ((GuiContainer) event.getGui()).inventorySlots;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void tooltip(RenderTooltipEvent.Pre event) {
        if (observedHelpTooltip != null) observedHelpTooltip.addAll(event.getLines());
    }

    @SubscribeEvent
    public void tick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        try {
            if (serverError.get() != null) throw new AssertionError("Server fixture", serverError.get());
            require(System.nanoTime() < deadline, "Timed out at stage " + stage);
            step();
        } catch (Throwable error) {
            fail(error);
        }
    }

    @SubscribeEvent
    public void checkStamp(TickEvent.ServerTickEvent event) {
        Float expected = expectedServerStamp;
        if (event.phase != TickEvent.Phase.END || expected == null) return;
        try {
            ItemStack target = originalServer.getSlot(0).getStack();
            if (!hasRecordedLuck(target, expected)) return;
            require(serverPlayer().inventory.getItemStack().isEmpty(), "Server cursor was not cleared on reinsertion");
            requireLuckifiedWeights(target, expected);
            serverBefore = snapshot(originalServer);
            expectedServerStamp = null;
        } catch (Throwable error) {
            expectedServerStamp = null;
            serverError.set(error);
        }
    }

    private int hudWarmup;
    private void step() throws Exception {
        if (stage == 1 && mc.player != null && mc.world != null && mc.isSingleplayer()) {
            stage = 2;
            mc.getIntegratedServer().addScheduledTask(() -> {
                try {
                    WorldServer world = mc.getIntegratedServer().getWorld(0);
                    EntityPlayerMP player = mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
                    world.getGameRules().setOrCreateGameRule("doMobSpawning", "false");
                    world.getGameRules().setOrCreateGameRule("randomTickSpeed", "0");
                    BlockPos pos = player.getPosition().north();
                    if (Boolean.getBoolean("smoke.clientTools")) {
                        world.setBlockState(pos.south(4),net.minecraft.init.Blocks.CHEST.getDefaultState(),3);
                        world.setBlockState(pos.south(4).east(),net.minecraft.init.Blocks.CHEST.getDefaultState(),3);
                        world.setBlockState(pos.south(4).west(2),net.minecraft.init.Blocks.TRAPPED_CHEST.getDefaultState(),3);
                    }
                    Block block = BlockReforgingStation.INSTANCE;
                    world.setBlockState(pos, block.getDefaultState(), 3);
                    station = (TileEntityReforgingStation) world.getTileEntity(pos);
                    require(station != null, "Station tile was missing");
                    prepareInputs(0);
                    stationPos = pos;
                } catch (Throwable error) {
                    serverError.set(error);
                }
            });
        } else if (stage == 2 && stationPos != null
                && mc.world.getTileEntity(stationPos) instanceof TileEntityReforgingStation) {
            if (Boolean.getBoolean("smoke.clientTools")) {
                exerciseClientTools();
                return;
            }
            if (Boolean.getBoolean("smoke.expectHudAreas")) {
                if (hudWarmup++ < 20) return;
                verifyHudAreas();
            }
            if (Boolean.getBoolean("smoke.expectTemperatureFallback")) verifyTemperatureFallback();
            if (Boolean.getBoolean("smoke.expectFishingSummary")) verifyFishingSummary();
            stage = 3;
            mc.getIntegratedServer().addScheduledTask(() -> {
                try {
                    WorldServer world = mc.getIntegratedServer().getWorld(0);
                    EntityPlayerMP player = mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
                    if (expectLuck) setLuck(player, FIRST_LUCK);
                    BlockReforgingStation.INSTANCE.onBlockActivated(world, stationPos, world.getBlockState(stationPos),
                            player, EnumHand.MAIN_HAND, EnumFacing.SOUTH, 0.5f, 0.5f, 0.5f);
                    originalServer = player.openContainer;
                    require(originalServer.getSlot(0).inventory == station, "Real server station did not open");
                    serverBefore = snapshot(originalServer);
                    serverReady = true;
                } catch (Throwable error) {
                    serverError.set(error);
                }
            });
        } else if (stage == 16 && mc.currentScreen == null) {
            reopenStation();
        } else if (stage >= 3 && mc.currentScreen != null
                && STATION_SCREEN.equals(mc.currentScreen.getClass().getName())) {
            if(Boolean.getBoolean("smoke.autoRoll")) testAuto((GuiContainer)mc.currentScreen);
            else driveStation((GuiContainer) mc.currentScreen);
        }
    }

    private void testAuto(GuiContainer screen) throws Exception {
        if(!serverReady || originalClient.getSlot(0).getStack().isEmpty()) return;
        GuiButton control=(GuiButton)field(screen,"autoButton");
        require(control!=null,"Missing batch button");
        Object task=field(screen,"auto");
        if(stage==3) {
            if(originalClient.getSlot(1).getStack().getCount()!=7 || ++toolTicks<10)return;
            click(screen,control.x+4,control.y+4);
            require("noGoal".equals(field(task,"state")),"Missing targets should block");
            Object store=field(screen,"savedTargets");
            store.getClass().getMethod("save",String.class,List.class).invoke(store,"tools",
                    java.util.Collections.singletonList("quality.legendary.name"));
            click(screen,control.x+4,control.y+4);
            require((boolean)field(task,"armed") && originalClient.getSlot(1).getStack().getCount()==7,"arming failed");
            stage=4;
        } else if(stage==4) {
            capture("auto-confirm");
            click(screen,control.x+4,control.y+4);
            require((boolean)field(task,"running"),"batch not started");
            click(screen,control.x+4,control.y+4);
            require(!(boolean)field(task,"running") && originalClient.getSlot(1).getStack().getCount()==7,"cancel failed");
            click(screen,control.x+4,control.y+4);
            click(screen,control.x+4,control.y+4);
            stage=5;
        } else if(stage==5 && !(boolean)field(task,"running")) {
            String state=(String)field(task,"state");
            int count=(int)field(task,"count");
            capture("auto-finish");
            require(("limit".equals(state)&&count==2 || "hit".equals(state)&&count>0 && count<=2)
                    && originalClient.getSlot(1).getStack().getCount()==7-count,"batch "+state+" count="+count);
            System.out.println("AUTO_ROLL_PASS "+state+" count="+count);
            stage=6;
            serverReady=false;
            mc.getIntegratedServer().addScheduledTask(()->{
                try {
                    prepareInputs(0);
                    // Only the temporary test world's pool is adjusted to force a known hit.
                    for(QualityEntry q:ConfigLoader.qualityTypes.get("tools").qualities)
                        if("normal".equalsIgnoreCase(q.name))q.weight=0;
                    originalServer.detectAndSendChanges();
                    serverReady=true;
                } catch(Throwable error){serverError.set(error);}
            });
        } else if(stage==6 && originalClient.getSlot(1).getStack().getCount()==7) {
            List<String> all=new ArrayList<>();
            for(QualityEntry q:ConfigLoader.qualityTypes.get("tools").qualities)
                if(!"normal".equalsIgnoreCase(q.name))all.add(q.name);
            Object store=field(screen,"savedTargets");
            store.getClass().getMethod("save",String.class,List.class).invoke(store,"tools",all);
            click(screen,control.x+4,control.y+4);
            click(screen,control.x+4,control.y+4);
            require((boolean)field(task,"running"),"hit batch did not start");
            stage=7;
        } else if(stage==7 && !(boolean)field(task,"running")) {
            require("hit".equals(field(task,"state")) && (int)field(task,"count")==1,"did not stop at hit");
            click(screen,control.x+4,control.y+4);
            require("already".equals(field(task,"state")) && originalClient.getSlot(1).getStack().getCount()==6,
                    "rerolled a saved target");
            System.out.println("AUTO_ROLL_HIT_PASS one material, no reroll");
            finish("REFORGE_SMOKE_COMPLETE");
        }
    }

    private int toolStage;
    private int toolTicks;
    private Object highlights;
    private void exerciseClientTools() throws Exception {
        if (++toolTicks > 550) throw new AssertionError("Tool test timeout at " + toolStage);
        if (toolTicks < 8) return;
        BlockPos chest = stationPos.south(4);
        if (toolStage == 0) {
            for (Object key : ((Map<?,?>)field(MinecraftForge.EVENT_BUS,"listeners")).keySet()) {
                if (key.getClass().getSimpleName().equals("ContainerHighlights")) highlights=key;
            }
            require(highlights != null,"Missing highlight listener");
            mc.player.rotationYaw = 0;
            mc.player.rotationPitch = 18;
        } else if (toolStage == 1) {
            List<?> boxes = (List<?>)field(highlights,"boxes");
            if (boxes.size()!=1) return;
            net.minecraft.util.math.AxisAlignedBB box=(net.minecraft.util.math.AxisAlignedBB)boxes.get(0);
            require(box.maxX-box.minX>1.8 && box.maxX-box.minX<2,"Double chest should have one outline");
            capture("tools-chests");
            checkMuted(net.minecraft.init.SoundEvents.BLOCK_ANVIL_USE,true);
            checkMuted(net.minecraft.init.SoundEvents.BLOCK_ANVIL_BREAK,false);
            checkMuted(net.minecraft.init.SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP,true);
            checkMuted(net.minecraft.init.SoundEvents.ENTITY_LIGHTNING_THUNDER,true);
            checkMuted(net.minecraft.init.SoundEvents.WEATHER_RAIN,false);
            checkMuted(net.minecraft.init.SoundEvents.ENTITY_VILLAGER_AMBIENT,true);
            checkMuted(net.minecraft.init.SoundEvents.ENTITY_VILLAGER_HURT,false);
            checkMuted(net.minecraft.init.SoundEvents.BLOCK_PORTAL_AMBIENT,true);
            checkMuted(net.minecraft.init.SoundEvents.BLOCK_PORTAL_TRAVEL,false);
            checkMuted(net.minecraft.init.SoundEvents.BLOCK_WATER_AMBIENT,true);
            checkMuted(net.minecraft.init.SoundEvents.ENTITY_BOBBER_SPLASH,false);
            checkMuted(net.minecraft.init.SoundEvents.ENTITY_BOBBER_RETRIEVE,false);
            verifyRecentSounds();
            System.out.println("TOOLS_SOUND_PASS targeted=true othersAllowed=true");
            mc.playerController.processRightClickBlock(mc.player,mc.world,chest,EnumFacing.NORTH,
                    new net.minecraft.util.math.Vec3d(chest).add(0.5,0.5,0.0),EnumHand.MAIN_HAND);
        } else if (toolStage==2) {
            if (!(mc.currentScreen instanceof net.minecraft.client.gui.inventory.GuiChest)
                    || !((List<?>)field(highlights,"boxes")).isEmpty()) return;
            require(((Map<?,?>)field(highlights,"opened")).size()==2,"Double chest");
            mc.player.closeScreen();
        } else if (toolStage==3) {
            require(((List<?>)field(highlights,"boxes")).isEmpty(),"Rehighlighted open chest");
            capture("tools-opened");
            System.out.println("TOOLS_CHEST_PASS listedOnly=true openedBoth=true");
            GuiContainer repair=new net.minecraft.client.gui.GuiRepair(mc.player.inventory,mc.world);
            mc.displayGuiScreen(repair);
            net.minecraft.inventory.ContainerRepair container=(net.minecraft.inventory.ContainerRepair)repair.inventorySlots;
            container.getSlot(0).putStack(new ItemStack(Items.IRON_PICKAXE));
            container.getSlot(2).putStack(new ItemStack(Items.IRON_PICKAXE));
            container.maximumCost=55;
        } else if (toolStage==4) {
            GuiContainer repair=(GuiContainer)mc.currentScreen;
            net.minecraft.inventory.ContainerRepair container=(net.minecraft.inventory.ContainerRepair)repair.inventorySlots;
            capture("tools-anvil");
            require(container.maximumCost==55 && !mc.player.capabilities.isCreativeMode
                    && !container.getSlot(2).canTakeStack(mc.player),"Changed survival cost or access");
            container.getSlot(2).putStack(ItemStack.EMPTY);
            container.maximumCost=55;
        } else {
            capture("tools-anvil-capped");
            finish("TOOLS_WORLD_PASS survival=true cost=55");
            return;
        }
        toolStage++;
        toolTicks=0;
    }
    private void verifyRecentSounds() throws Exception {
        GuiScreen menu=new dev.rlcraftceaddons.ceqol.client.tools.ClientToolsScreen(null,2);
        ScaledResolution scaled=new ScaledResolution(mc);
        menu.setWorldAndResolution(mc,scaled.getScaledWidth(),scaled.getScaledHeight());
        String[] ids=(String[])field(menu,"recent");
        require(ids.length>=4 && ids[0].equals("minecraft:entity.bobber.retrieve"),"Missing recent sound");
        Method action=findMethod(menu,"actionPerformed","func_146284_a",GuiButton.class);
        GuiButton pick=null;
        for (GuiButton b : buttons(menu)) if (b.id==25) pick=b;
        require(pick!=null,"Cannot select a recent sound");
        action.invoke(menu,pick);
        Set<?> rules=(Set<?>)field(field(menu,"draft"),"sounds");
        require(rules.contains(ids[0]),"Picking a sound failed");
        menu.drawScreen(0,0,0);
        capture("tools-recent-sounds");
        action.invoke(menu,pick);
        require(!rules.contains(ids[0]),"Removing a picked sound failed");
        menu.onGuiClosed();
        checkMuted(net.minecraft.init.SoundEvents.ENTITY_BOBBER_RETRIEVE,false);
        System.out.println("TOOLS_RECENTS_PASS add=true remove=true draftOnly=true");
    }

    private void checkMuted(net.minecraft.util.SoundEvent id,boolean expected) throws Exception {
        net.minecraft.client.audio.ISound sound=net.minecraft.client.audio.PositionedSoundRecord.getMasterRecord(id,1f);
        net.minecraftforge.client.event.sound.PlaySoundEvent e =
                new net.minecraftforge.client.event.sound.PlaySoundEvent(null,sound);
        MinecraftForge.EVENT_BUS.post(e);
        require((e.getResultSound()==null)==expected,"Unexpected mute result "+id.getSoundName());
    }

    private void verifyHudAreas() throws Exception {
        net.minecraft.scoreboard.Scoreboard board = mc.world.getScoreboard();
        net.minecraft.scoreboard.ScoreObjective scores = board.addScoreObjective("HUD test",
                net.minecraft.scoreboard.IScoreCriteria.DUMMY);
        board.setObjectiveInDisplaySlot(1, scores);
        board.getOrCreateScore("Player One", scores).setScorePoints(42);
        board.getOrCreateScore("Player Two", scores).setScorePoints(16);
        ScaledResolution scaled = new ScaledResolution(mc);
        GuiScreen editor = new dev.rlcraftceaddons.ceqol.client.UnifiedHudEditor(null);
        try {
            editor.setWorldAndResolution(mc, scaled.getScaledWidth(), scaled.getScaledHeight());
            editor.drawScreen(0, 0, 0);
            capture("hud-world-areas");
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (Object area : (List<?>)field(editor, "references")) {
                String key = (String)field(area, "key");
                seen.add(key);
                System.out.println("HUD_WORLD_AREA " + key + " " + field(area, "bounds"));
            }
            require(seen.contains("map") && seen.contains("scores") && seen.contains("bars"),
                    "Missing live HUD guides: " + seen);
            Method avoid = editor.getClass().getDeclaredMethod("avoidOverlap");
            avoid.setAccessible(true);
            avoid.invoke(editor);
            Method bounds = editor.getClass().getDeclaredMethod("boundsFor", int.class);
            bounds.setAccessible(true);
            HudBounds moved = (HudBounds)bounds.invoke(editor, 0);
            for (Object area : (List<?>)field(editor, "references")) {
                HudBounds target = (HudBounds)field(area, "bounds");
                require(moved.getX() + moved.getWidth() <= target.getX()
                        || moved.getX() >= target.getX() + target.getWidth()
                        || moved.getY() + moved.getHeight() <= target.getY()
                        || moved.getY() >= target.getY() + target.getHeight(), "Overlap with " + field(area, "key"));
            }
            System.out.println("HUD_WORLD_AVOID_PASS " + moved);
            board.setObjectiveInDisplaySlot(1, null);
            for (int tick = 0; tick < 10; tick++) editor.updateScreen();
            for (Object area : (List<?>)field(editor, "references")) {
                require(!"scores".equals(field(area, "key")), "Sidebar guide persisted after removal");
            }
            System.out.println("HUD_AREAS_PASS map=true scores=true bars=true sidebarRemoved=true");
        } finally {
            editor.onGuiClosed();
            board.removeObjective(scores);
        }
    }

    private void verifyFishingSummary() {
        AutoFishHandler handler = new AutoFishHandler();
        int slot = mc.player.inventory.currentItem;
        ItemStack previous = mc.player.inventory.getStackInSlot(slot);
        final boolean protection = AutoFishSettings.protectRod;
        final int reserve = AutoFishSettings.durabilityReserve;
        try {
            ItemStack rod = new ItemStack(Items.FISHING_ROD);
            mc.player.inventory.setInventorySlotContents(slot, rod);
            toggleFishing(handler);
            if (Feature.FISHING_ROD_ONLY.enabled()) {
                mc.player.inventory.setInventorySlotContents(slot, ItemStack.EMPTY);
                handler.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, mc.player));
                require("no_rod".equals(handler.statusKey()) && "off".equals(handler.hudStatusKey()),
                        "Missing rod stopped the session or failed to hide the HUD");
                mc.player.inventory.setInventorySlotContents(slot, rod);
                handler.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, mc.player));
                require("manual_cast".equals(handler.hudStatusKey()), "HUD did not return with the rod");
                System.out.println("HUD_FISHING_VISIBILITY_PASS emptyHandHidden=true rodRestored=true");
            }
            toggleFishing(handler);
            requireFishingSummary(rod.getMaxDamage(), "manual");
            verifyMouseToggle(rod);
            AutoFishSettings.protectRod = true;
            AutoFishSettings.durabilityReserve = 10;
            rod.setItemDamage(rod.getMaxDamage() - 10);
            toggleFishing(handler);
            handler.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, mc.player));
            requireFishingSummary(10, "low_durability");
            require("low_durability".equals(handler.statusKey()), "Protection failed to stop fishing");
            mc.player.inventory.setInventorySlotContents(slot, new ItemStack(Items.FISHING_ROD));
            handler.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, mc.player));
            require("off".equals(handler.hudStatusKey()), "Fresh rod retained the warning or restarted fishing");
            System.out.println("FISHING_ROD_SWAP_PASS warningCleared=true stillStopped=true");
            System.out.println("FISHING_SUMMARY_CLIENT_PASS localized=true manual=true protection=true chat=true");
        } finally {
            mc.player.inventory.setInventorySlotContents(slot, previous);
            AutoFishSettings.protectRod = protection;
            AutoFishSettings.durabilityReserve = reserve;
        }
    }

    private void verifyMouseToggle(ItemStack rod) {
        KeyBinding binding = KeyBinds.autofish;
        int previous = binding.getKeyCode();
        try {
            binding.setKeyCode(-97); // Mouse button 4
            KeyBinding.resetKeyBindingArrayAndHash();
            KeyBinding.onTick(-97);
            MinecraftForge.EVENT_BUS.post(new InputEvent.MouseInputEvent());
            require(!binding.isPressed(), "Side button press was not consumed by the mouse event");
            MinecraftForge.EVENT_BUS.post(new InputEvent.KeyInputEvent());
            mc.ingameGUI.getChatGUI().clearChatMessages(true);
            KeyBinding.onTick(-97);
            MinecraftForge.EVENT_BUS.post(new InputEvent.MouseInputEvent());
            requireFishingSummary(rod.getMaxDamage(), "manual");
            System.out.println("FISHING_MOUSE_CLIENT_PASS button=4 immediate=true keyboardReplay=false");
        } finally {
            binding.setKeyCode(previous);
            KeyBinding.resetKeyBindingArrayAndHash();
        }
    }

    private void toggleFishing(AutoFishHandler handler) {
        KeyBinding.onTick(KeyBinds.autofish.getKeyCode());
        handler.onKeyInput(new InputEvent.KeyInputEvent());
    }

    private void requireFishingSummary(int durability, String stopReason) {
        GuiNewChat chat = mc.ingameGUI.getChatGUI();
        List<ChatLine> lines = ReflectionHelper.getPrivateValue(GuiNewChat.class, chat, "chatLines", "field_146252_h");
        String key = "ceqol.fishing.summary";
        String expected = I18n.format(key, "00:00", 0, durability, I18n.format(key + ".reason." + stopReason));
        String actual = lines.isEmpty() ? "" : lines.get(0).getChatComponent().getUnformattedText();
        require(!expected.startsWith(key) && expected.equals(actual), "Wrong fishing summary: " + actual + " expected=" + expected);
        System.out.println("FISHING_SUMMARY_CHAT " + actual);
    }

    private void verifyTemperatureFallback() throws Exception {
        SimpleDifficultyTemperatureSource source = new SimpleDifficultyTemperatureSource(mc);
        require(source.read().hasBreakdown(), "Initial temperature analysis was unavailable");
        ITemperatureCapability capability = SDCapabilities.getTemperatureData(mc.player);
        require(capability != null, "Missing SimpleDifficulty temperature capability");
        int originalBody = capability.getTemperatureLevel();
        LinkedHashMap<String, ITemperatureModifier> normal = TemperatureRegistry.modifiers;
        LinkedHashMap<String, ITemperatureModifier> missing = new LinkedHashMap<>(normal);
        missing.put("ceqol_smoke_missing", null);
        Thread client = Thread.currentThread();
        // The integrated server still sees the original entries during this scoped client read.
        TemperatureRegistry.modifiers = new LinkedHashMap<String, ITemperatureModifier>(normal) {
            @Override public Set<Map.Entry<String, ITemperatureModifier>> entrySet() {
                return Thread.currentThread() == client ? missing.entrySet() : super.entrySet();
            }
        };
        TemperatureSnapshot partial;
        try {
            capability.setTemperatureLevel(2);
            partial = source.read();
            require(partial.isAvailable() && partial.getBodyTemperature() == 2
                    && !partial.hasTargetTemperature() && !partial.hasBreakdown(),
                    "Missing modifier discarded the available body temperature");
        } finally {
            capability.setTemperatureLevel(originalBody);
            TemperatureRegistry.modifiers = normal;
        }
        require(source.read().hasBreakdown(), "Temperature analysis failed to recover");
        TemperatureHudRenderer renderer = new TemperatureHudRenderer(mc);
        HudSettings settings = HudSettings.current();
        require("2".equals(renderer.measureCompact(partial, settings).getBodyText()),
                "Compact temperature presentation lost the available body reading");
        Object panel = renderer.measureAnalysis(partial, settings);
        require(panel != null, "Analysis did not show its unavailable status");
        Field title = panel.getClass().getDeclaredField("title");
        title.setAccessible(true);
        require(I18n.format("sdtemperaturehud.analysis.unavailable").equals(title.get(panel)),
                "Analysis status text was wrong");
        Class<?> handler = Class.forName("dev.rlcraftceaddons.sdtemperaturehud.client.ClientEventHandler");
        Method sound = handler.getDeclaredMethod("warningLevelForSound", TemperatureSnapshot.class);
        sound.setAccessible(true);
        require(sound.invoke(null, partial) == TemperatureWarningLevel.CRITICAL_COLD,
                "Critical cold warning was lost");
        if (Feature.TEMPERATURE_WARNINGS_ONLY.enabled()) {
            Class<?> visibility = Class.forName("dev.rlcraftceaddons.sdtemperaturehud.client.HudVisibility");
            Method compact = visibility.getDeclaredMethod("showCompact", TemperatureSnapshot.class, boolean.class);
            compact.setAccessible(true);
            require((Boolean) compact.invoke(null, partial, true), "Critical temperature was hidden");
            require(!(Boolean) compact.invoke(null, TemperatureSnapshot.bodyOnly(11), true), "Normal temperature was shown");
            System.out.println("HUD_TEMPERATURE_VISIBILITY_PASS normalHidden=true criticalVisible=true");
        }
        System.out.println("TEMPERATURE_FALLBACK_PASS body=2 analysisUnavailable=true warning=CRITICAL_COLD recovered=true");
    }

    private static boolean isMainMenu(GuiScreen screen) {
        return screen instanceof GuiMainMenu || (screen != null
                && "lumien.custommainmenu.gui.GuiCustom".equals(screen.getClass().getName()));
    }

    private void driveStation(GuiContainer screen) throws Exception {
        require(screen.inventorySlots == originalClient && mc.player.openContainer == originalClient,
                "Original client container changed");
        if (stage == 3) {
            if (!serverReady || originalClient.getSlot(0).getStack().getItem() != item(scenario)
                    || originalClient.getSlot(1).getStack().getCount() != 7) return;
            if (expectLuck && scenario == 0 && !hasRecordedLuck(originalClient.getSlot(0).getStack(), FIRST_LUCK)) {
                if (mc.player.getLuck() != FIRST_LUCK) return;
                stage = 10;
                reinsertTool(FIRST_LUCK);
                return;
            }
            require(originalClient.inventorySlots.size() == 38, "Unexpected station slot count");
            List<GuiButton> buttons = buttons(screen);
            reforge = buttons.stream().filter(GuiButtonReforgingStation.class::isInstance)
                    .findFirst().orElseThrow(() -> new AssertionError("Original reforge action missing"));
            if (scenario == 0) {
                require(reforge.visible && reforge.enabled, "Original reforge action disabled");
                verifyDebris(screen, buttons);
                System.out.println("REFORGE_STATION_READY local=true slots=38 material=7 pools="
                        + ConfigLoader.qualityTypes.keySet());
                capture("station");
            }
            clientBefore = snapshot(originalClient);
            cursorBefore = mc.player.inventory.getItemStack().copy();
            if (measurePreviewLayout) layoutOpenedAt = System.nanoTime();
            toggle(screen);
            require(I18n.hasKey(TOGGLE_KEY), "Candidates action missing");
            String toggle = I18n.format(TOGGLE_KEY);
            require("Candidates".equals(toggle) || "候选品质".equals(toggle), "Unexpected toggle label " + toggle);
            preview = field(screen, "preview");
            require(previewOpen(), "Title row click did not open preview");
            stage = measurePreviewLayout ? 30 : 4;
        } else if (stage == 30) {
            measureLayoutFrame(screen);
        } else if (stage == 4) {
            List<?> candidates = verifyCandidates();
            if (expectOdds && scenario == 0) {
                if (checkSavedTargetsRestart && !attemptsChecked && supportsTargetGroups()) {
                    requireTargetSummary(candidates, 30);
                    clearTargets(screen);
                }
                Float luck = expectLuck ? (luckChecked ? SECOND_LUCK : FIRST_LUCK) : null;
                verifyOdds(candidates, luck);
                verifyOddsHelp(candidates, luck, false);
                if (expectReforgeAttempts && !attemptsChecked) {
                    verifyAttemptsInput(screen);
                    attemptsChecked = true;
                    verifyOddsHelp(candidates, luck, false);
                    verifyOdds(candidates, luck);
                    System.out.println("REFORGE_ATTEMPTS_INPUT_PASS default=30 typed=12 invalidRejected=true");
                }
                if (expectOddsHelp) verifyCumulativeTooltip(screen);
                if (expectLuck && !luckChecked) {
                    if (expectReforgeTargets) {
                        if (!targets().isEmpty()) clearTargets(screen);
                        markFirstTwo(screen);
                    }
                    requireReinsertCue(screen, capture("tools-luck-12.75"), false);
                    stage = 11;
                    mc.getIntegratedServer().addScheduledTask(() -> {
                        try {
                            setLuck(serverPlayer(), SECOND_LUCK);
                        } catch (Throwable error) {
                            serverError.set(error);
                        }
                    });
                    return;
                }
            }
            if (expectReforgeSearch && scenario == 0 && !searchChecked) {
                verifySearch(screen, candidates);
                searchChecked = true;
            }
            if (expectReforgeSearch && scenario == 1) {
                require(((GuiTextField) field(preview, "searchInput")).getText().isEmpty()
                        && candidates.size() == ((List<?>) selectionField("visibleIndices")).size(),
                        "Tool search carried over to the bow pool");
                System.out.println("REFORGE_SEARCH_POOL_RESET_PASS toolsToBow=true");
            }
            require((Integer) selectionField("selected") == 0, "First candidate should be selected");
            if (expectReforgeTargets && scenario == 0) verifyTargets(screen, candidates);
            if (expectNamedTargets && scenario == 0) verifyNamedTargets(screen, candidates);
            if (expectReforgeTargets && scenario == 1) {
                require(targets().isEmpty(), "Another pool retained tool targets");
                if (expectSavedTargets) {
                    clickSavedTargets(screen, false);
                    require(targets().isEmpty(), "Bow pool loaded saved tool targets");
                }
                System.out.println("REFORGE_TARGETS_POOL_RESET_PASS toolsToBow=true");
            }
            if (expectSelectionMemory && scenario == 1) {
                require((Integer) selectionField("listOffset") == 0, "Bow pool inherited the tool pool scroll position");
                System.out.println("REFORGE_SELECTION_POOL_RESET_PASS sameStation=true toolsToBow=true");
            }
            BufferedImage frame = capture(POOLS[scenario] + "-first");
            requireCloseUnobscured(screen, frame);
            int width = Math.min(300, screen.width - 12);
            int height = Math.min(204, screen.height - 12);
            int left = (screen.width - width) / 2;
            int top = (screen.height - height) / 2;
            click(screen, left + 10, top + 27 + mc.fontRenderer.FONT_HEIGHT + 3);
            require((Integer) selectionField("selected") == 1, "Row click did not select second candidate");
            require(candidates.get(0) != candidates.get(1), "Selected candidate details did not change");
            stage = 5;
        } else if (stage == 5) {
            requireDisplayedCandidate(1);
            capture(POOLS[scenario] + "-second");
            int last = POOL_COUNTS[scenario] - 1;
            for (int index = 1; index < last; index++) key(screen, '\u0000', Keyboard.KEY_DOWN);
            require((Integer) selectionField("selected") == last, "Down did not navigate to final candidate");
            if (scenario != 1) {
                require((Integer) selectionField("listOffset") > 0, "Candidate list did not scroll down");
            }
            stage = 6;
        } else if (stage == 6) {
            requireDisplayedCandidate(POOL_COUNTS[scenario] - 1);
            capture(POOLS[scenario] + "-last");
            java.util.BitSet savedTargets = expectReforgeTargets ? (java.util.BitSet) targets().clone() : null;
            int coveredX = reforge.x + reforge.width / 2;
            int coveredY = reforge.y + reforge.height / 2;
            click(screen, coveredX, coveredY);
            require(previewOpen(), "Click on covered reforge dismissed preview");
            if (savedTargets != null && !savedTargets.equals(targets())) {
                // The covered button may be under a target checkbox. Restore that checkbox for the reopen check.
                click(screen, coveredX, coveredY);
                require(savedTargets.equals(targets()), "Covered reforge click changed an unrelated target");
            }
            requireSameSlots(clientBefore, originalClient);
            require(ItemStack.areItemStacksEqual(cursorBefore, mc.player.inventory.getItemStack()),
                    "Preview changed carried stack");
            // The underlying button's position can overlap a selectable row in the modal.
            if (expectSelectionMemory) rememberSelection();
            key(screen, '\u001b', Keyboard.KEY_ESCAPE);
            require(mc.currentScreen == screen && !previewOpen(), "Escape did not close only the preview");
            toggle(screen);
            require(previewOpen(), "Preview could not reopen");
            stage = 14;
        } else if (stage == 14) {
            if (expectReforgeAttempts) requireRollCount("12");
            if (expectSelectionMemory) {
                requireRememberedSelection("reopen");
                System.out.println("REFORGE_SELECTION_REOPEN_PASS pool=" + POOLS[scenario]
                        + " selected=" + rememberedSelection + " offset=" + rememberedListOffset);
            }
            if (expectReforgeSearch && scenario == 0) {
                GuiTextField search = (GuiTextField) field(preview, "searchInput");
                click(screen, search.x + 4, search.y + 4);
                replaceQuery(screen, search, I18n.format("quality.legendary.name"));
                if (expectSelectionMemory) rememberSelection();
            }
            int right = (screen.width + Math.min(300, screen.width - 12)) / 2;
            int top = (screen.height - Math.min(204, screen.height - 12)) / 2;
            click(screen, right - 12, top + 12);
            require(mc.currentScreen == screen && !previewOpen(), "Close button did not return to station");
            requireSameSlots(clientBefore, originalClient);
            serverVerified = false;
            mc.getIntegratedServer().addScheduledTask(() -> {
                try {
                    require(serverPlayer().openContainer == originalServer, "Original server container changed");
                    requireSameSlots(serverBefore, originalServer);
                    require(serverPlayer().inventory.getItemStack().isEmpty(), "Server cursor changed");
                    serverVerified = true;
                } catch (Throwable error) {
                    serverError.set(error);
                }
            });
            stage = 7;
        } else if (stage == 7 && serverVerified) {
            System.out.println("REFORGE_PREVIEW_PASS pool=" + POOLS[scenario] + " candidates="
                    + POOL_COUNTS[scenario] + " selection=true navigation=true escape=true close=true"
                    + " clientSlotsUnchanged=true serverSlotsUnchanged=true sameContainer=true");
            if (scenario == 0) {
                if (expectTargetNotice || expectTargetProtection) {
                    require((int) field(screen, "targetTicks") == 0, "A quality was highlighted before reforge");
                    List<String> targetNames = new ArrayList<>();
                    for (QualityEntry quality : ConfigLoader.qualityTypes.get("tools").qualities) {
                        if (!"normal".equalsIgnoreCase(quality.name)) targetNames.add(quality.name);
                    }
                    Object store = field(screen, "savedTargets");
                    Method write = store.getClass().getDeclaredMethod("save", String.class, List.class);
                    write.setAccessible(true);
                    write.invoke(store, "tools", targetNames);
                }
                click(screen, reforge.x + reforge.width / 2, reforge.y + reforge.height / 2);
                if (expectTargetProtection) {
                    // No client tick or inbound slot sync between the two manual clicks.
                    click(screen, reforge.x + reforge.width / 2, reforge.y + reforge.height / 2);
                }
                stage = 8;
            } else {
                nextScenario();
            }
        } else if (stage == 8 && originalClient.getSlot(1).getStack().getCount() < 6) {
            throw new AssertionError("Rapid clicks spent more than one material: 7 -> "
                    + originalClient.getSlot(1).getStack().getCount());
        } else if (stage == 8 && originalClient.getSlot(1).getStack().getCount() == 6) {
            ItemStack changed = originalClient.getSlot(0).getStack();
            require(!QualityToolsHelper.getQualityTag(changed).isEmpty(), "Real reforge did not apply a quality");
            require(changed.getItemDamage() == 7 && changed.getDisplayName().equals("Reforge fixture target"),
                    "Real reforge changed unrelated tool data");
            if (noticeDisabled) {
                require((int) field(screen, "targetTicks") == 0, "Disabled target notice appeared");
                if (!reforge.enabled) return;
            } else if (expectTargetNotice || expectTargetProtection) {
                if ((int) field(screen, "targetTicks") == 0) {
                    require(++noticeWaitFrames < 120, "Confirmed reforge did not display its saved target notice");
                    return;
                }
                String actual = QualityToolsHelper.getQualityTag(changed).getString("Name");
                require(actual.equals(field(screen, "confirmedTarget")) && I18n.hasKey("reforgingquality.target_hit"),
                        "Notice did not use the real, localized target quality");
                capture("tools-saved-target-hit");
                System.out.println("REFORGE_TARGET_NOTICE_PASS quality=" + actual + " material=7->6");
            }
            System.out.println("REFORGE_ORIGINAL_ACTION_PASS material=7->6 actualQualityChanged=true");
            if (expectTargetProtection) stage = 19;
            else afterReforge(screen);
        } else if (stage == 10 && stampArrived(FIRST_LUCK)) {
            stage = 3;
        } else if (stage == 11 && mc.player.getLuck() == SECOND_LUCK) {
            List<?> candidates = verifyCandidates();
            verifyOdds(candidates, FIRST_LUCK);
            verifyOddsHelp(candidates, FIRST_LUCK, true);
            requireSameSlots(clientBefore, originalClient);
            requireReinsertCue(screen, capture("tools-live-luck-changed-stamp-unchanged"), true);
            if (expectOddsHelp) verifyLuckTooltip(screen);
            if (expectSelectionMemory) {
                for (int index = 1; index < candidates.size(); index++) key(screen, '\u0000', Keyboard.KEY_DOWN);
                rememberSelection();
            }
            key(screen, '\u001b', Keyboard.KEY_ESCAPE);
            require(!previewOpen(), "Escape did not close the preview before reinserting");
            stage = 12;
            reinsertTool(SECOND_LUCK);
        } else if (stage == 12 && stampArrived(SECOND_LUCK)) {
            clientBefore = snapshot(originalClient);
            toggle(screen);
            require(previewOpen(), "Preview did not reopen after updating the slot's luck");
            stage = 13;
        } else if (stage == 13) {
            List<?> candidates = verifyCandidates();
            if (expectReforgeAttempts) requireRollCount("12");
            verifyOdds(candidates, SECOND_LUCK);
            verifyOddsHelp(candidates, SECOND_LUCK, false);
            requireSameSlots(clientBefore, originalClient);
            requireReinsertCue(screen, capture("tools-luck-27.5"), false);
            if (expectReforgeTargets) {
                requireTargetSummary(candidates, 12);
                clearTargets(screen);
                System.out.println("REFORGE_TARGETS_LUCK_PASS targetsRetained=true updatedOdds=true");
            }
            if (expectSelectionMemory) {
                requireRememberedSelection("updated Luckified stamp");
                for (int index = rememberedSelection; index > 0; index--) key(screen, '\u0000', Keyboard.KEY_UP);
                System.out.println("REFORGE_SELECTION_LUCK_PASS selected=" + rememberedSelection
                        + " offset=" + rememberedListOffset);
            }
            System.out.println("REFORGE_LUCK_STAMP_PASS inserted=12.75 live=27.5 refreshed=27.5");
            luckChecked = true;
            stage = 4;
        } else if (stage == 15) {
            if (expectReforgeAttempts) requireRollCount("12");
            requireRememberedSelection("real reforge");
            if (expectReforgeTargets) {
                requireTargetSummary((List<?>) field(field(preview, "data"), "candidates"), 12);
                System.out.println("REFORGE_TARGETS_REOPEN_PASS targetsRetained=true");
            }
            if (expectReforgeSearch) {
                require(((GuiTextField) field(preview, "searchInput")).getText().equals(I18n.format("quality.legendary.name"))
                        && ((List<?>) selectionField("visibleIndices")).size() == 1, "Same-pool reforge lost search");
                System.out.println("REFORGE_SEARCH_REOPEN_PASS samePool=true");
            }
            NBTTagCompound quality = QualityToolsHelper.getQualityTag(originalClient.getSlot(0).getStack());
            TextFormatting color = TextFormatting.getValueByName(quality.getString("Color"));
            String expected = (color == null ? "" : color.toString()) + I18n.format(quality.getString("Name"));
            require(expected.equals(field(field(field(preview, "data"), "current"), "name")),
                    "Reopened preview kept the pre-reforge item details");
            System.out.println("REFORGE_SELECTION_REROLL_PASS selected=" + rememberedSelection
                    + " offset=" + rememberedListOffset + " current=" + expected);
            key(screen, '\u001b', Keyboard.KEY_ESCAPE);
            nextScenario();
        } else if (stage == 17 && serverReady && originalClient.getSlot(0).getStack().getItem() == Items.IRON_PICKAXE) {
            require(screen != closedStation, "Reopen reused the previous station screen");
            if (expectLuck && !hasRecordedLuck(originalClient.getSlot(0).getStack(), SECOND_LUCK)) {
                stage = 18;
                reinsertTool(SECOND_LUCK);
                return;
            }
            clientBefore = snapshot(originalClient);
            toggle(screen);
            preview = field(screen, "preview");
            drawWithTooltip(screen, 0, 0);
            List<?> candidates = verifyCandidates();
            if (supportsTargetGroups()) requireTargetSummary(candidates, 30);
            else require(targets().isEmpty(), "Existing saved targets should require explicit load");
            if (expectNamedTargets) {
                String expectedGroup = I18n.hasKey("reforgingquality.preview.groups_rename") ? "采集计划" : "采集";
                require(expectedGroup.equals(activeTargetGroup(screen)), "Named group was not retained on reopen");
            }
            int width = screen.width;
            int height = screen.height;
            screen.setWorldAndResolution(mc, 256, 184);
            try {
                List<ItemStack> slots = snapshot(originalClient);
                clickSavedTargets(screen, false);
                requireTargetSummary(candidates, 30);
                requireSameSlots(slots, originalClient);
                capture("tools-loaded-targets-256x184");
            } finally {
                screen.setWorldAndResolution(mc, width, height);
            }
            System.out.println("REFORGE_SAVED_TARGETS_PASS newStation=true poolsSeparate=true currentOdds=true smallGui=true"
                    + " restart=" + checkSavedTargetsRestart);
            finish("REFORGE_SMOKE_COMPLETE");
        } else if (stage == 18 && stampArrived(SECOND_LUCK)) {
            stage = 17;
        } else if (stage >= 19) {
            driveTargetProtection(screen);
        }
    }

    private void measureLayoutFrame(GuiContainer screen) throws Exception {
        long now = System.nanoTime();
        if (layoutFrame == 0) {
            verifyCandidates();
            recordLayoutSample("open", now - layoutOpenedAt);
        }
        int measured = layoutFrame - 12;
        if (measured >= 0) recordLayoutSample(measured < 60 ? "steady" : measured < 120 ? "scroll" : "search",
                now - layoutPreviousFrame);
        layoutPreviousFrame = now;
        if (++layoutFrame >= 192) {
            java.nio.file.Path output = mc.gameDir.toPath().resolve("../preview-layout.csv").normalize();
            java.nio.file.Files.write(output, layoutSamples, java.nio.charset.StandardCharsets.UTF_8);
            System.out.println("REFORGE_LAYOUT_COMPLETE samples=" + (layoutSamples.size() - 1) + " file=" + output);
            finish("REFORGE_SMOKE_COMPLETE");
            return;
        }
        if (layoutFrame >= 72 && layoutFrame < 132) {
            Method scroll = preview.getClass().getDeclaredMethod("scroll", net.minecraft.client.gui.FontRenderer.class,
                    int.class, int.class, int.class, int.class, int.class);
            scroll.setAccessible(true);
            int left = (screen.width - Math.min(300, screen.width - 12)) / 2;
            int top = (screen.height - Math.min(204, screen.height - 12)) / 2;
            scroll.invoke(preview, mc.fontRenderer, screen.width, screen.height, left + 10, top + 28,
                    (layoutFrame / 12) % 2 == 0 ? 120 : -120);
        } else if (layoutFrame >= 132) {
            GuiTextField search = (GuiTextField) field(preview, "searchInput");
            if (!search.isFocused()) click(screen, search.x + 4, search.y + 4);
            key(screen, layoutFrame % 2 == 0 ? 'a' : '\b', layoutFrame % 2 == 0 ? Keyboard.KEY_A : Keyboard.KEY_BACK);
        }
    }

    private void recordLayoutSample(String action, long frameNanos) throws Exception {
        if (layoutSamples.isEmpty()) layoutSamples.add("action,frame_ns,preview_draw_ns,layout_ns");
        long draw = (Long) field(preview, "benchmarkDrawNanos");
        long layout = (Long) field(preview, "benchmarkDrawLayoutNanos");
        require(draw > 0 && layout >= 0 && layout <= draw, "Missing preview layout timing");
        layoutSamples.add(action + "," + frameNanos + "," + draw + "," + layout);
    }

    private void driveTargetProtection(GuiContainer screen) throws Exception {
        int forgeX = reforge.x + reforge.width / 2;
        int forgeY = reforge.y + reforge.height / 2;
        int confirmY = screen.height / 2 + 20;
        if (stage == 19) {
            require(originalClient.getSlot(1).getStack().getCount() == 6, "Second click rerolled the new target");
            if ((int) field(screen, "targetTicks") != 0) return;
            BufferedImage frame = capture("tools-saved-target-persistent");
            int scale = new ScaledResolution(mc).getScaleFactor();
            int markerX = screen.getGuiLeft() + screen.getXSize() - 7;
            int markerY = screen.getGuiTop() + screen.getYSize() - 95;
            int markerColor = frame.getRGB(markerX * scale + scale / 2, markerY * scale + scale / 2) & 0xFFFFFF;
            require(noticeDisabled || markerColor == 0xE4E9CC, "Saved target label disappeared after its initial cue");

            clientBefore = snapshot(originalClient);
            click(screen, forgeX, forgeY);
            require(protectionOpen(screen), "Reforging a saved quality did not open confirmation");
            click(screen, forgeX, forgeY);
            require(protectionOpen(screen), "A repeated original click closed or confirmed protection");
            stage = 20;
        } else if (stage == 20) {
            if (++protectionFrames < 12) return;
            requireSameSlots(clientBefore, originalClient);
            capture("tools-saved-target-protection");
            key(screen, '\u001b', Keyboard.KEY_ESCAPE);
            require(mc.currentScreen == screen && !protectionOpen(screen), "Escape did not cancel protection");
            click(screen, forgeX, forgeY);
            click(screen, screen.width / 2 - 30, confirmY);
            require(mc.currentScreen == screen && !protectionOpen(screen), "Cancel button did not dismiss protection");
            click(screen, forgeX, forgeY);
            require(protectionOpen(screen), "Opening a confirmation following cancellation failed");
            List<ItemStack> expectedServerSlots = clientBefore;
            mc.getIntegratedServer().addScheduledTask(() -> {
                try {
                    requireSameSlots(expectedServerSlots, originalServer);
                    ((IInventory) station).setInventorySlotContents(1, new ItemStack(Items.IRON_INGOT, 7));
                } catch (Throwable error) {
                    serverError.set(error);
                }
            });
            stage = 21;
        } else if (stage == 21) {
            if (originalClient.getSlot(1).getStack().getCount() != 7 || protectionOpen(screen)) return;
            click(screen, forgeX, forgeY);
            require(protectionOpen(screen), "Changing material did not allow a freshly reviewed confirmation");
            click(screen, screen.width / 2 + 30, confirmY);
            click(screen, forgeX, forgeY);
            require(!protectionOpen(screen), "Explicit confirmation left the prompt open");
            protectionFrames = 0;
            stage = 22;
        } else if (stage == 22) {
            if (originalClient.getSlot(1).getStack().getCount() != 6 || ++protectionFrames < 12) return;
            require(!protectionOpen(screen), "Confirmation reopened after the server response");
            System.out.println("REFORGE_TARGET_PROTECTION_PASS persistent=true repeatClickIgnored=true "
                    + "escape=true cancel=true staleMaterialRejected=true singleOriginalAction=true rapidClicks=true");
            afterReforge(screen);
        }
    }

    private boolean protectionOpen(GuiScreen screen) throws Exception {
        Object guard = field(screen, "protection");
        Method open = guard.getClass().getDeclaredMethod("isOpen");
        open.setAccessible(true);
        return (boolean) open.invoke(guard);
    }

    private void afterReforge(GuiContainer screen) throws Exception {
        if (expectSelectionMemory) {
            toggle(screen);
            require(previewOpen(), "Preview could not reopen after reforging");
            stage = 15;
        } else {
            nextScenario();
        }
    }

    private void verifyAttemptsInput(GuiContainer screen) throws Exception {
        require(I18n.hasKey("reforgingquality.preview.rolls"), "Localized reforge roll count label missing");
        GuiTextField input = requireRollCount("30");
        int selected = (Integer) selectionField("selected");
        click(screen, input.x + input.width / 2, input.y + input.height / 2);
        key(screen, '1', Keyboard.KEY_1);
        key(screen, '2', Keyboard.KEY_2);
        key(screen, 'x', Keyboard.KEY_X);
        requireRollCount("12");
        key(screen, '\r', Keyboard.KEY_RETURN);
        require((Integer) selectionField("selected") == selected, "Editing rolls changed the selected quality");
        require(mc.currentScreen == screen && previewOpen(), "Entering rolls closed the station or preview");
        requireSameSlots(clientBefore, originalClient);
    }

    private void verifySearch(GuiContainer screen, List<?> candidates) throws Exception {
        boolean zh = "zh_cn".equals(mc.gameSettings.language);
        require(I18n.hasKey("reforgingquality.preview.no_matches"), "Missing localized empty search state");
        GuiTextField search = (GuiTextField) field(preview, "searchInput");
        GuiTextField count = requireRollCount(attemptsChecked ? "12" : "30");
        List<?> odds = new ArrayList<>((List<?>) field(field(preview, "data"), "odds"));
        List<?> cumulative = new ArrayList<>((List<?>) field(field(preview, "data"), "cumulativeOdds"));
        int legendary = candidates.indexOf(namedCandidate(candidates, "quality.legendary.name"));
        click(screen, count.x + 4, count.y + 4);
        click(screen, search.x + 4, search.y + 4);
        require(search.isFocused() && !count.isFocused(), "Typing focus did not switch to search");
        replaceQuery(screen, search, I18n.format("quality.legendary.name"));
        require(java.util.Collections.singletonList(legendary).equals(selectionField("visibleIndices")),
                "Searching the localized quality name did not return the corresponding original row");
        require((Integer) selectionField("selected") == legendary, "Wrong quality after name search");
        drawWithTooltip(screen, 0, 0);
        requireDisplayedCandidate(legendary);
        require(odds.equals(field(field(preview, "data"), "odds"))
                && cumulative.equals(field(field(preview, "data"), "cumulativeOdds")), "Search changed odds");
        capture("tools-search-name");

        String term = zh ? "攻速" : "aTTack sPeed";
        List<Integer> matches = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            QualityEntry quality = (QualityEntry) field(candidates.get(i), "source");
            if (quality.attributeMap.containsKey("generic.attackSpeed")) matches.add(i);
        }
        replaceQuery(screen, search, term);
        require(matches.size() > 1 && matches.size() < candidates.size()
                && matches.equals(selectionField("visibleIndices")), "Wrong attack-speed matches: "
                + selectionField("visibleIndices") + " expected " + matches);
        for (int i = 0; i < matches.size(); i++) key(screen, '\0', Keyboard.KEY_DOWN);
        int lastMatch = matches.get(matches.size() - 1);
        require((Integer) selectionField("selected") == lastMatch, "Arrow keys selected a hidden quality");
        drawWithTooltip(screen, 0, 0);
        requireDisplayedCandidate(lastMatch);
        int listTop = (screen.height - Math.min(204, screen.height - 12)) / 2 + 24;
        int wanted = matches.get((Integer) selectionField("listOffset") + 1);
        click(screen, search.x + 6, listTop + 3 + mc.fontRenderer.FONT_HEIGHT + 3);
        require((Integer) selectionField("selected") == wanted, "Mouse selected the wrong filtered row");
        drawWithTooltip(screen, 0, 0);
        requireDisplayedCandidate(wanted);
        capture("tools-search-attribute");

        click(screen, search.x + search.width - 6, search.y + 4);
        replaceQuery(screen, search, "no-such-quality-937");
        key(screen, '\0', Keyboard.KEY_DOWN);
        drawWithTooltip(screen, 0, 0);
        require(((List<?>) selectionField("visibleIndices")).isEmpty() && (Integer) selectionField("selected") == -1
                && field(field(preview, "candidate"), "lastQuality") == null, "No-match search left stale details");
        requireRollCount(attemptsChecked ? "12" : "30");
        capture("tools-search-empty");
        replaceQuery(screen, search, "");
        key(screen, '\r', Keyboard.KEY_RETURN);
        require(!search.isFocused() && candidates.size() == ((List<?>) selectionField("visibleIndices")).size(),
                "Clearing the query did not restore the full list");
        require((Integer) selectionField("selected") >= 0, "Clearing an empty result did not restore selection");
        for (int i = 0; i < candidates.size(); i++) key(screen, '\0', Keyboard.KEY_UP);
        requireSameSlots(clientBefore, originalClient);
        System.out.println("REFORGE_SEARCH_PASS query=" + term + " attributeMatches=" + matches.size()
                + " localizedName=true oddsPreserved=true attemptsPreserved=true empty=true navigation=true");
    }

    private static void replaceQuery(GuiScreen screen, GuiTextField search, String value) throws Exception {
        key(screen, '\0', Keyboard.KEY_END);
        int length = search.getText().length();
        for (int i = 0; i < length; i++) key(screen, '\b', Keyboard.KEY_BACK);
        for (char character : value.toCharArray()) key(screen, character, Keyboard.KEY_NONE);
        require(search.getText().equals(value), "Search input value mismatch: " + search.getText());
    }

    private GuiTextField requireRollCount(String expected) throws Exception {
        GuiTextField input = (GuiTextField) field(preview, "rollsInput");
        require(expected.equals(input.getText()), "Wrong displayed roll count: expected " + expected + ", got " + input.getText());
        return input;
    }

    private void rememberSelection() throws Exception {
        rememberedSelection = (Integer) selectionField("selected");
        rememberedListOffset = (Integer) selectionField("listOffset");
    }

    private void requireRememberedSelection(String action) throws Exception {
        int actualSelection = (Integer) selectionField("selected");
        int actualOffset = (Integer) selectionField("listOffset");
        require(actualSelection == rememberedSelection, "Selected quality reset after " + action
                + " expected " + rememberedSelection + " got " + actualSelection);
        require(actualOffset == rememberedListOffset, "Candidate list scroll reset after " + action
                + " expected " + rememberedListOffset + " got " + actualOffset);
        requireDisplayedCandidate(rememberedSelection);
    }

    private static void setLuck(EntityPlayerMP player, float luck) {
        IAttributeInstance attribute = player.getEntityAttribute(SharedMonsterAttributes.LUCK);
        attribute.removeAllModifiers();
        attribute.setBaseValue(luck);
        require(player.getLuck() == luck, "Fixture luck differed from requested attribute value: actual="
                + player.getLuck() + " target=" + luck + " base=" + attribute.getBaseValue());
    }

    private void reinsertTool(float expected) {
        require(mc.player.inventory.getItemStack().isEmpty(), "Client cursor was not empty before reinsertion");
        expectedServerStamp = expected;
        mc.playerController.windowClick(originalClient.windowId, 0, 0, ClickType.PICKUP, mc.player);
        require(originalClient.getSlot(0).getStack().isEmpty(), "Window click did not pick up station tool");
        mc.playerController.windowClick(originalClient.windowId, 0, 0, ClickType.PICKUP, mc.player);
        require(mc.player.inventory.getItemStack().isEmpty(), "Client cursor was not cleared on reinsertion");
    }

    private boolean stampArrived(float expected) {
        return expectedServerStamp == null && hasRecordedLuck(originalClient.getSlot(0).getStack(), expected);
    }

    private static boolean hasRecordedLuck(ItemStack stack, float expected) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag != null && tag.hasKey(LUCK_TAG, 5) && tag.getFloat(LUCK_TAG) == expected;
    }

    private static void requireLuckifiedWeights(ItemStack stationStack, float expected) throws Exception {
        QualityType pool = ConfigLoader.qualityTypes.get("tools");
        ItemStack copy = stationStack.copy();
        pool.generateQualityTag(copy, true);
        Method changedWeight = null;
        for (Method method : QualityType.class.getDeclaredMethods()) {
            if (method.getName().contains("changeWeights") && method.getReturnType() == int.class
                    && method.getParameterCount() == 1 && method.getParameterTypes()[0] == QualityEntry.class) {
                changedWeight = method;
                break;
            }
        }
        require(changedWeight != null, "Luckified did not transform QualityType weights");
        changedWeight.setAccessible(true);
        int total = 0;
        for (QualityEntry quality : pool.qualities) {
            if ("normal".equalsIgnoreCase(quality.name)) continue;
            int weight = (Integer) changedWeight.invoke(pool, quality);
            if ("quality.legendary.name".equals(quality.name)) {
                require(weight == (expected == FIRST_LUCK ? 17 : 32), "Wrong transformed legendary weight: " + weight);
            } else if ("quality.mythic.name".equals(quality.name)) {
                require(weight == (expected == FIRST_LUCK ? 14 : 29), "Wrong transformed mythic weight: " + weight);
            }
            total += weight;
        }
        require(total == (expected == FIRST_LUCK ? 228 : 273), "Wrong transformed total weight: " + total);
        System.out.println("REFORGE_TRANSFORMED_WEIGHTS_PASS recordedLuck=" + expected + " total=" + total);
    }

    private void verifyOdds(List<?> candidates, Float expectedLuck) throws Exception {
        Object data = field(preview, "data");
        try {
            require(Objects.equals(expectedLuck, field(data, "recordedLuck")),
                    "Wrong luck displayed for the station's current stack");
            Object legendary = namedCandidate(candidates, "quality.legendary.name");
            Object mythic = namedCandidate(candidates, "quality.mythic.name");
            int denominator = expectedLuck == null ? 192 : expectedLuck == FIRST_LUCK ? 228 : 273;
            int legendaryWeight = expectedLuck == null ? 5 : expectedLuck == FIRST_LUCK ? 17 : 32;
            int mythicWeight = expectedLuck == null ? 2 : expectedLuck == FIRST_LUCK ? 14 : 29;
            requireChance(legendary, (double) legendaryWeight / denominator);
            requireChance(mythic, (double) mythicWeight / denominator);
            List<?> formattedOdds = (List<?>) field(data, "odds");
            String legendaryPercent = expectedLuck == null ? "2.60%" : expectedLuck == FIRST_LUCK ? "7.46%" : "11.72%";
            String mythicPercent = expectedLuck == null ? "1.04%" : expectedLuck == FIRST_LUCK ? "6.14%" : "10.62%";
            require(legendaryPercent.equals(formattedOdds.get(candidates.indexOf(legendary))), "Wrong displayed legendary odds");
            require(mythicPercent.equals(formattedOdds.get(candidates.indexOf(mythic))), "Wrong displayed mythic odds");
            String status = expectedLuck == null ? "" : I18n.format("reforgingquality.preview.luck", expectedLuck.toString());
            require(status.equals(field(data, "oddsStatus")), "Wrong displayed luck label");
            double total = 0D;
            for (Object candidate : candidates) total += (Double) field(candidate, "probability");
            require(Math.abs(total - 1D) < 1E-9, "Candidate odds did not sum to one: " + total);
            System.out.println("REFORGE_ODDS_PASS recordedLuck=" + expectedLuck + " legendary="
                    + legendaryWeight + "/" + denominator + " mythic=" + mythicWeight + "/" + denominator);
        } catch (NoSuchFieldException missing) {
            throw new AssertionError("Candidate odds and recorded luck display missing", missing);
        }
    }

    private static Object namedCandidate(List<?> candidates, String key) throws Exception {
        String expected = I18n.format(key);
        for (Object candidate : candidates) {
            if (net.minecraft.util.text.TextFormatting.getTextWithoutFormattingCodes((String) field(candidate, "name"))
                    .equals(expected)) return candidate;
        }
        throw new AssertionError("Candidate missing for odds check: " + key);
    }

    private void verifyOddsHelp(List<?> candidates, Float recorded, boolean stale) throws Exception {
        if (!expectOddsHelp) return;
        try {
            int rolls = attemptsChecked ? 12 : 30;
            Object data = field(preview, "data");
            List<?> cumulative = (List<?>) field(data, "cumulativeOdds");
            Object legendary = namedCandidate(candidates, "quality.legendary.name");
            String expected = rolls == 12
                    ? (recorded == null ? "27.1%" : recorded == FIRST_LUCK ? "60.5%" : "77.6%")
                    : (recorded == null ? "54.7%" : recorded == FIRST_LUCK ? "90.2%" : "97.6%");
            String cumulativeLabel = cumulativeLabel(expected, rolls);
            require(cumulativeLabel.equals(cumulative.get(candidates.indexOf(legendary))),
                    "Wrong " + rolls + "-roll chance for legendary: " + cumulative);
            Object mythic = namedCandidate(candidates, "quality.mythic.name");
            String mythicExpected = rolls == 12
                    ? (recorded == null ? "11.8%" : recorded == FIRST_LUCK ? "53.3%" : "74.0%")
                    : (recorded == null ? "27.0%" : recorded == FIRST_LUCK ? "85.1%" : "96.6%");
            require(cumulativeLabel(mythicExpected, rolls).equals(cumulative.get(candidates.indexOf(mythic))),
                    "Wrong " + rolls + "-roll chance for mythic: " + cumulative);
            Method staleCheck = preview.getClass().getDeclaredMethod("luckChanged", float.class);
            staleCheck.setAccessible(true);
            require((Boolean) staleCheck.invoke(preview, mc.player.getLuck()) == stale,
                    "Reinsert cue does not match the recorded and live luck");
            boolean adjustable = I18n.hasKey("reforgingquality.preview.rolls");
            Method cumulativeProbability;
            try {
                Class<?> math = Class.forName("dev.rlcraftceaddons.reforgingquality.ReforgeProbability");
                cumulativeProbability = math.getDeclaredMethod("withinRolls", double.class, int.class);
            } catch (ClassNotFoundException olderJar) {
                cumulativeProbability = adjustable
                        ? data.getClass().getDeclaredMethod("cumulativeProbability", double.class, int.class)
                        : data.getClass().getDeclaredMethod("cumulativeProbability", double.class);
            }
            cumulativeProbability.setAccessible(true);
            require((Double) cumulativeProbability.invoke(null, adjustable ? new Object[]{0.9D, Integer.MAX_VALUE} : new Object[]{0.9D}) < 1D
                    && (Double) cumulativeProbability.invoke(null, adjustable ? new Object[]{1D, 1} : new Object[]{1D}) == 1D,
                    "A very likely result must stay distinct from a certain result");
            if (recorded != null) {
                require(I18n.hasKey("reforgingquality.preview.luck_reinsert")
                        && I18n.hasKey("reforgingquality.preview.luck_help"), "Localized luck help missing");
            }
            System.out.println("REFORGE_ODDS_HELP_PASS legendary" + rolls + "=" + expected + " stale=" + stale);
        } catch (NoSuchFieldException | NoSuchMethodException missing) {
            throw new AssertionError("Cumulative odds and recorded luck help missing", missing);
        }
    }

    private static String cumulativeLabel(String probability, int rolls) {
        return I18n.hasKey("reforgingquality.preview.rolls")
                ? I18n.format("reforgingquality.preview.cumulative", probability, rolls)
                : I18n.format("reforgingquality.preview.cumulative", probability);
    }

    private static void requireChance(Object candidate, double expected) throws Exception {
        double actual = (Double) field(candidate, "probability");
        require(Math.abs(actual - expected) < 1E-9, "Wrong chance for " + field(candidate, "name")
                + ": " + actual + " vs " + expected);
    }

    private List<?> verifyCandidates() throws Exception {
        String pool = POOLS[scenario];
        ItemStack target = clientBefore.get(0);
        QualityType upstream = ConfigLoader.qualityTypes.get(pool);
        require(upstream != null && upstream.itemMatches(target), "Missing real upstream pool " + pool);
        Object data = field(preview, "data");
        List<?> candidates = (List<?>) field(data, "candidates");
        require(candidates.size() == POOL_COUNTS[scenario], "Wrong candidate count for " + pool
                + ": " + candidates.size());
        int index = 0;
        for (QualityEntry quality : upstream.qualities) {
            if ("normal".equalsIgnoreCase(quality.name)) continue;
            Object candidate = candidates.get(index++);
            String expectedName = quality.color + I18n.format(quality.name);
            require(expectedName.equals(field(candidate, "name")), "Wrong quality name/color " + quality.name);
            List<?> lines = (List<?>) field(candidate, "lines");
            require(lines.size() > 1 || quality.attributeMap.isEmpty(), "Missing effects for " + quality.name);
        }
        require(index == candidates.size(), "Candidate pool order or length differs from QualityTools");
        Object current = field(data, "current");
        require(I18n.format("reforgingquality.normal").equals(field(current, "name")),
                "Current item quality changed during preview");
        List<?> firstEffects = (List<?>) field(candidates.get(0), "lines");
        if (Boolean.getBoolean("smoke.expectZhTranslations")) {
            require(firstEffects.get(0).toString().contains("被诅咒的"),
                    "Configured custom quality did not use the v涛.3.3 Chinese translation");
        }
        String expectedEffect = scenario == 2 ? "-10%" : "-20%";
        require(firstEffects.stream().anyMatch(line -> line.toString().contains(expectedEffect)),
                "Expected first v3.3 candidate effect was absent: " + firstEffects);
        System.out.println("REFORGE_CANDIDATES_MATCH pool=" + pool + " entries=" + candidates.size()
                + " firstEffects=" + firstEffects);
        return candidates;
    }

    private void requireDisplayedCandidate(int index) throws Exception {
        Object data = field(preview, "data");
        List<?> candidates = (List<?>) field(data, "candidates");
        require(field(field(preview, "candidate"), "lastQuality") == candidates.get(index),
                "Details did not render for the selected candidate");
        if (expectOddsHelp) {
            List<?> cumulative = (List<?>) field(data, "cumulativeOdds");
            Method selectedOdds = preview.getClass().getDeclaredMethod("selectedCumulativeOdds");
            selectedOdds.setAccessible(true);
            require(Objects.equals(cumulative.get(index), selectedOdds.invoke(preview)),
                    "Displayed cumulative chance did not change with candidate selection");
        }
    }

    private void nextScenario() {
        if (++scenario == POOLS.length || (scenario == 2 && !ConfigLoader.qualityTypes.containsKey("trinkets"))) {
            require(!Boolean.getBoolean("smoke.expectTrinkets") || scenario == POOLS.length,
                    "Trinket pool expected in this fixture");
            if (scenario == 2) System.out.println("REFORGE_TRINKETS_UNAVAILABLE upstream config rejected absent mod IDs");
            if (expectSavedTargets) {
                closedStation = mc.currentScreen;
                mc.player.closeScreen();
                stage = 16;
            } else {
                finish("REFORGE_SMOKE_COMPLETE");
            }
            return;
        }
        final int testCase = scenario;
        serverReady = false;
        mc.getIntegratedServer().addScheduledTask(() -> {
            try {
                prepareInputs(testCase);
                serverBefore = snapshot(originalServer);
                serverReady = true;
            } catch (Throwable error) {
                serverError.set(error);
            }
        });
        stage = 3;
    }

    private void reopenStation() {
        scenario = 0;
        serverReady = false;
        stage = 17;
        mc.getIntegratedServer().addScheduledTask(() -> {
            try {
                prepareInputs(0);
                EntityPlayerMP player = serverPlayer();
                WorldServer world = player.getServerWorld();
                BlockReforgingStation.INSTANCE.onBlockActivated(world, stationPos, world.getBlockState(stationPos),
                        player, EnumHand.MAIN_HAND, EnumFacing.SOUTH, 0.5f, 0.5f, 0.5f);
                originalServer = player.openContainer;
                require(originalServer.getSlot(0).inventory == station, "Reopening did not open the server station");
                serverBefore = snapshot(originalServer);
                serverReady = true;
            } catch (Throwable error) {
                serverError.set(error);
            }
        });
    }

    private void prepareInputs(int testCase) {
        ItemStack target = new ItemStack(item(testCase), 1, testCase == 2 ? 0 : 7);
        target.setStackDisplayName("Reforge fixture target");
        target.setTagInfo("Quality", new NBTTagCompound());
        ItemStack material = new ItemStack(Items.IRON_INGOT, 7);
        if (testCase == 0) {
            require(QualityToolsHelper.canReforgeWith(target, material), "Iron repair material rejected");
        }
        IInventory slots = station;
        slots.setInventorySlotContents(0, target);
        slots.setInventorySlotContents(1, material);
    }

    private static Item item(int testCase) {
        if (testCase == 0) return Items.IRON_PICKAXE;
        if (testCase == 1) return Items.BOW;
        Item ring = ForgeRegistries.ITEMS.getValue(new ResourceLocation("qualitytools", "emerald_ring"));
        if (ring == null) throw new AssertionError("QualityTools emerald ring missing");
        return ring;
    }

    private EntityPlayerMP serverPlayer() {
        return mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
    }

    private void verifyDebris(GuiContainer screen, List<GuiButton> buttons) {
        if (!Boolean.getBoolean("smoke.expectDebris")) return;
        GuiButton footer = buttons.stream()
                .filter(button -> button.getClass().getName().equals("com.github.debris.debrisclient.gui.button.GuiBetterButton"))
                .findFirst().orElseThrow(() -> new AssertionError("Actual Debris auto-reforge button missing"));
        require(footer.visible && footer.y > screen.getGuiTop() + 74
                && footer.y + footer.height < screen.getGuiTop() + screen.getYSize() - 95,
                "Actual Debris auto-reforge button is outside its reserved region");
        System.out.println("REFORGE_DEBRIS_PASS actualAutoButton=true xy=" + footer.x + "," + footer.y);
    }

    private void toggle(GuiContainer screen) throws Exception {
        click(screen, screen.getGuiLeft() + screen.getXSize() - 10, screen.getGuiTop() + 8);
    }

    private boolean previewOpen() throws Exception {
        return (Boolean) field(preview, "open");
    }

    private Object selectionField(String name) throws Exception {
        Object owner;
        try {
            owner = field(preview, "selection");
        } catch (NoSuchFieldException olderJar) {
            owner = preview;
        }
        return field(owner, name);
    }

    private java.util.BitSet targets() throws Exception {
        return (java.util.BitSet) selectionField("targets");
    }

    private void markFirstTwo(GuiScreen screen) throws Exception {
        GuiTextField search = (GuiTextField) field(preview, "searchInput");
        int top = (screen.height - Math.min(204, screen.height - 12)) / 2;
        click(screen, search.x + search.width - 10, top + 29);
        key(screen, '\0', Keyboard.KEY_DOWN);
        key(screen, ' ', Keyboard.KEY_SPACE);
        require(targets().cardinality() == 2 && targets().get(0) && targets().get(1),
                "Checkbox and keyboard did not mark the first two targets");
    }

    private void clearTargets(GuiScreen screen) throws Exception {
        int right = (screen.width + Math.min(300, screen.width - 12)) / 2;
        int bottom = (screen.height + Math.min(204, screen.height - 12)) / 2;
        click(screen, right - 14, bottom - 9);
        require(targets().isEmpty() && "".equals(field(preview, "targetSummary")), "Clear targets failed");
    }

    private void verifyTargets(GuiContainer screen, List<?> candidates) throws Exception {
        if (!targets().isEmpty()) clearTargets(screen);
        markFirstTwo(screen);
        requireTargetSummary(candidates, 12);
        GuiTextField search = (GuiTextField) field(preview, "searchInput");
        click(screen, search.x + 5, search.y + 5);
        replaceQuery(screen, search, "no-such-quality-937");
        require(((List<?>) selectionField("visibleIndices")).isEmpty(), "Expected hidden marked targets");
        requireTargetSummary(candidates, 12);
        GuiTextField rollsInput = requireRollCount("12");
        click(screen, rollsInput.x + 5, rollsInput.y + 5);
        key(screen, '3', Keyboard.KEY_3);
        requireTargetSummary(candidates, 3);
        drawWithTooltip(screen, 0, 0);
        capture("tools-multiple-targets-filtered");
        click(screen, search.x + 5, search.y + 5);
        replaceQuery(screen, search, "");
        key(screen, '\r', Keyboard.KEY_RETURN);
        clearTargets(screen);
        click(screen, rollsInput.x + 5, rollsInput.y + 5);
        key(screen, '1', Keyboard.KEY_1);
        key(screen, '2', Keyboard.KEY_2);
        key(screen, '\r', Keyboard.KEY_RETURN);
        for (int i = 0; i < candidates.size(); i++) key(screen, '\0', Keyboard.KEY_UP);
        markFirstTwo(screen);
        if (expectSavedTargets) {
            if (!checkSavedTargetsRestart) clickSavedTargets(screen, true);
            clearTargets(screen);
            clickSavedTargets(screen, false);
            requireTargetSummary(candidates, 12);
        }
        drawWithTooltip(screen, 0, 0);
        capture("tools-multiple-targets");
        key(screen, '\0', Keyboard.KEY_UP);
        System.out.println("REFORGE_TARGETS_PASS checkbox=true keyboard=true filtered=true rolls=true clear=true");
    }

    private void clickSavedTargets(GuiContainer screen, boolean save) throws Exception {
        require(I18n.hasKey("reforgingquality.preview.targets_save"), "Missing saved target controls");
        GuiTextField search = (GuiTextField) field(preview, "searchInput");
        click(screen, search.x + (save ? 6 : search.width - 6), search.y - 8);
    }

    private boolean supportsTargetGroups() {
        try {
            preview.getClass().getDeclaredField("groups");
            return true;
        } catch (NoSuchFieldException oldArtifact) {
            return false;
        }
    }

    private void verifyNamedTargets(GuiContainer screen, List<?> candidates) throws Exception {
        require(supportsTargetGroups(), "Missing target group panel");
        requireTargetSummary(candidates, 12);
        saveNamedGroup(screen, "采集");
        require("采集".equals(activeTargetGroup(screen)), "Save as did not activate the new group");
        key(screen, ' ', Keyboard.KEY_SPACE);
        require(targets().cardinality() == 1 && targets().get(1), "Could not change marked targets for second group");
        saveNamedGroup(screen, "战斗.伤害");
        require("战斗.伤害".equals(activeTargetGroup(screen)), "Second group was not activated");
        @SuppressWarnings("unchecked")
        List<String> ids = (List<String>) field(field(preview, "data"), "candidateIds");
        require(targetMatch(screen, ids.get(0)) == null && ids.get(1).equals(targetMatch(screen, ids.get(1))),
                "Inactive group's target was used for the reforge marker or guard");

        Object groups = openGroups(screen);
        GuiTextField name = (GuiTextField) field(groups, "nameInput");
        replaceQuery(screen, name, "采集");
        key(screen, '\r', Keyboard.KEY_RETURN);
        String duplicate = I18n.format("reforgingquality.preview.groups_duplicate");
        require(I18n.hasKey("reforgingquality.preview.groups_duplicate") && duplicate.equals(field(groups, "message")),
                "Duplicate group was not rejected with a localized explanation");
        drawWithTooltip(screen, 0, 0);
        capture("tools-target-groups");
        key(screen, '\u001b', Keyboard.KEY_ESCAPE);
        require(previewOpen() && field(groups, "nameInput") == null, "Escape closed the wrong panel");

        groups = openGroups(screen);
        click(screen, name.x + 18, targetGroupRow(screen, groups, "采集"));
        require(field(groups, "nameInput") == null && "采集".equals(activeTargetGroup(screen)),
                "Group row did not activate and return to preview");
        requireTargetSummary(candidates, 12);
        require(ids.get(0).equals(targetMatch(screen, ids.get(0))), "Active group's quality did not drive the marker and guard");
        System.out.println("REFORGE_NAMED_TARGETS_PASS twoGroups=true localizedNames=true duplicateRejected=true "
                + "previewOdds=true activeMarkerAndProtection=true");
        if (I18n.hasKey("reforgingquality.preview.groups_rename")) verifyTargetGroupManagement(screen);
    }

    private void verifyTargetGroupManagement(GuiContainer screen) throws Exception {
        Object groups = openGroups(screen);
        int width = Math.min(300, screen.width - 12);
        int right = (screen.width - width) / 2 + width - 7;
        click(screen, right - 17, targetGroupRow(screen, groups, "采集"));
        GuiTextField name = (GuiTextField) field(groups, "nameInput");
        require("采集".equals(name.getText()), "Manage action did not select the named group");
        replaceQuery(screen, name, "采集计划");
        key(screen, '\r', Keyboard.KEY_RETURN);
        require("采集计划".equals(activeTargetGroup(screen)), "Renaming lost the active target group");
        click(screen, right - 12, name.y + 5);
        require(((java.util.Set<?>) field(groups, "archived")).contains("采集计划")
                        && !"采集计划".equals(activeTargetGroup(screen)),
                "Archiving a target group did not move the active selection");
        drawWithTooltip(screen, 0, 0);
        capture("tools-target-group-archive");
        click(screen, right - 12, name.y + 5);
        require(!((java.util.Set<?>) field(groups, "archived")).contains("采集计划"),
                "Restoring the archived group did not make it available");
        click(screen, name.x + 18, targetGroupRow(screen, groups, "采集计划"));
        require("采集计划".equals(activeTargetGroup(screen)) && field(groups, "nameInput") == null,
                "The restored target group could not be reactivated");
        System.out.println("REFORGE_MANAGED_TARGETS_PASS rename=true archive=true restore=true activeFallback=true");
    }

    private int targetGroupRow(GuiContainer screen, Object groups, String label) throws Exception {
        List<?> entries = (List<?>) field(groups, "entries");
        int offset = (Integer) field(groups, "offset");
        int top = (screen.height - Math.min(204, screen.height - 12)) / 2;
        for (int i = offset; i < entries.size(); i++) {
            if (label.equals(((Map.Entry<?, ?>) entries.get(i)).getKey())) {
                return top + 27 + (i - offset) * (mc.fontRenderer.FONT_HEIGHT + 3);
            }
        }
        throw new AssertionError("Missing target group " + label);
    }

    private Object openGroups(GuiContainer screen) throws Exception {
        GuiTextField search = (GuiTextField) field(preview, "searchInput");
        click(screen, search.x + search.width / 2, search.y - 8);
        Object groups = field(preview, "groups");
        require(field(groups, "nameInput") != null, "Could not open the target group panel");
        return groups;
    }

    private void saveNamedGroup(GuiContainer screen, String group) throws Exception {
        Object groups = openGroups(screen);
        replaceQuery(screen, (GuiTextField) field(groups, "nameInput"), group);
        key(screen, '\r', Keyboard.KEY_RETURN);
        require(field(groups, "nameInput") == null, "Could not save target group " + group
                + ": " + field(groups, "message"));
    }

    private String activeTargetGroup(GuiContainer screen) throws Exception {
        Object store = field(screen, "savedTargets");
        Map<?, ?> names = (Map<?, ?>) store.getClass().getMethod("activeGroupNames").invoke(store);
        return (String) names.get("tools");
    }

    private String targetMatch(GuiContainer screen, String id) throws Exception {
        ItemStack test = originalClient.getSlot(0).getStack().copy();
        NBTTagCompound quality = new NBTTagCompound();
        quality.setString(QualityToolsHelper.TAG_NAME_NAME, id);
        test.setTagInfo(QualityToolsHelper.TAG_NAME_QUALITY, quality);
        Method savedTarget = screen.getClass().getDeclaredMethod("savedTarget", ItemStack.class);
        savedTarget.setAccessible(true);
        return (String) savedTarget.invoke(screen, test);
    }

    private void requireTargetSummary(List<?> candidates, int rolls) throws Exception {
        require(targets().cardinality() == 2 && targets().get(0) && targets().get(1),
                "Marked targets changed unexpectedly");
        double first = (Double) field(candidates.get(0), "probability");
        double second = (Double) field(candidates.get(1), "probability");
        double chance = 1 - Math.pow(1 - first - second, rolls);
        String expected = I18n.format("reforgingquality.preview.targets", 2,
                String.format(java.util.Locale.ROOT, "%.1f%%", chance * 100), rolls);
        require(expected.equals(field(preview, "targetSummary")),
                "Target summary mismatch: expected " + expected + ", got " + field(preview, "targetSummary"));
    }

    private static Object field(Object owner, String name) throws Exception {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    private static List<ItemStack> snapshot(Container container) {
        List<ItemStack> stacks = new ArrayList<>();
        container.inventorySlots.forEach(slot -> stacks.add(slot.getStack().copy()));
        return stacks;
    }

    private static void requireSameSlots(List<ItemStack> original, Container current) {
        require(original.size() == current.inventorySlots.size(), "Slot count changed");
        for (int index = 0; index < original.size(); index++) {
            require(ItemStack.areItemStacksEqual(original.get(index), current.getSlot(index).getStack()),
                    "Slot changed during preview: " + index);
        }
    }

    @SuppressWarnings("unchecked")
    private static List<GuiButton> buttons(GuiScreen screen) throws ReflectiveOperationException {
        Field field = ReflectionHelper.findField(GuiScreen.class, "buttonList", "field_146292_n");
        field.setAccessible(true);
        return (List<GuiButton>) field.get(screen);
    }

    private static void click(GuiScreen screen, int x, int y) throws Exception {
        findMethod(screen, "mouseClicked", "func_73864_a", int.class, int.class, int.class)
                .invoke(screen, x, y, 0);
        findMethod(screen, "mouseReleased", "func_146286_b", int.class, int.class, int.class)
                .invoke(screen, x, y, 0);
    }

    private static void key(GuiScreen screen, char typed, int code) throws Exception {
        findMethod(screen, "keyTyped", "func_73869_a", char.class, int.class)
                .invoke(screen, typed, code);
    }

    private static Method findMethod(GuiScreen screen, String mcp, String srg, Class<?>... args)
            throws NoSuchMethodException {
        for (Class<?> type = screen.getClass(); type != null; type = type.getSuperclass()) {
            for (String name : new String[]{mcp, srg}) {
                try {
                    Method method = type.getDeclaredMethod(name, args);
                    method.setAccessible(true);
                    return method;
                } catch (NoSuchMethodException ignored) {
                }
            }
        }
        throw new NoSuchMethodException(mcp);
    }

    private BufferedImage capture(String name) throws Exception {
        File out = new File(System.getProperty("smoke.captures"), name + ".png");
        GL11.glFinish();
        BufferedImage frame = ScreenShotHelper.createScreenshot(mc.displayWidth, mc.displayHeight,
                mc.getFramebuffer());
        ImageIO.write(frame, "png", out);
        System.out.println("REFORGE_CAPTURE " + name + " " + out.getAbsolutePath());
        return frame;
    }

    private void requireCloseUnobscured(GuiContainer screen, BufferedImage frame) {
        int right = (screen.width - Math.min(300, screen.width - 12)) / 2
                + Math.min(300, screen.width - 12);
        int top = (screen.height - Math.min(204, screen.height - 12)) / 2;
        int scale = new ScaledResolution(mc).getScaleFactor();
        for (int y = top + 6; y < top + 18; y++) {
            for (int x = right - 19; x < right - 7; x++) {
                int pixel = frame.getRGB(x * scale + scale / 2, y * scale + scale / 2);
                int blue = pixel & 255;
                int green = (pixel >> 8) & 255;
                int red = (pixel >> 16) & 255;
                require(red == green && green == blue,
                        "Colored pixels cover the gray modal close control (JEI/HEI overlay)");
            }
        }
    }

    private void requireReinsertCue(GuiContainer screen, BufferedImage frame, boolean expected) {
        if (!expectOddsHelp) return;
        int width = Math.min(300, screen.width - 12);
        int right = (screen.width + width) / 2;
        int top = (screen.height - Math.min(204, screen.height - 12)) / 2;
        int scale = new ScaledResolution(mc).getScaleFactor();
        boolean amber = false;
        for (int y = (top + 8) * scale; y < (top + 8 + mc.fontRenderer.FONT_HEIGHT) * scale; y++) {
            for (int x = (right - width / 2) * scale; x < (right - 25) * scale; x++) {
                amber |= (frame.getRGB(x, y) & 0xFFFFFF) == 0x805100;
            }
        }
        require(amber == expected, "Rendered reinsert cue does not match the luck record");
    }

    private void verifyLuckTooltip(GuiContainer screen) throws Exception {
        int right = (screen.width + Math.min(300, screen.width - 12)) / 2;
        int top = (screen.height - Math.min(204, screen.height - 12)) / 2;
        List<String> tooltip = drawWithTooltip(screen, right - 30, top + 9);
        require(tooltip.contains(I18n.format("reforgingquality.preview.luck_help"))
                && tooltip.contains(I18n.format("reforgingquality.preview.luck_current", Float.toString(SECOND_LUCK))),
                "Recorded-luck hover did not explain the stale record: " + tooltip);
        capture("tools-luck-hover");
    }

    private void verifyCumulativeTooltip(GuiContainer screen) throws Exception {
        int bottom = (screen.height + Math.min(204, screen.height - 12)) / 2;
        List<String> tooltip = drawWithTooltip(screen, screen.width / 2, bottom - 9);
        Object data = field(preview, "data");
        List<?> cumulative = (List<?>) field(data, "cumulativeOdds");
        require(tooltip.contains(cumulative.get((Integer) selectionField("selected")))
                && tooltip.contains(I18n.format("reforgingquality.preview.cumulative_help", attemptsChecked ? 12 : 30)),
                "Cumulative odds hover did not explain independent rolls: " + tooltip);
    }

    private List<String> drawWithTooltip(GuiContainer screen, int x, int y) throws Exception {
        List<String> tooltip = new ArrayList<>();
        observedHelpTooltip = tooltip;
        try {
            findMethod(screen, "drawStationOverlay", "drawCandidatePreview", int.class, int.class)
                    .invoke(screen, x, y);
        } finally {
            observedHelpTooltip = null;
        }
        return tooltip;
    }

    private void finish(String marker) {
        finished = true;
        System.out.println(marker);
        mc.shutdown();
    }

    private void fail(Throwable error) {
        error.printStackTrace();
        finish("REFORGE_SMOKE_FAILED");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
