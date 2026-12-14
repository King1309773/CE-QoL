package smoke;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Exercises DebrisClient's live render camera and the actual CPU culling worker in a disposable world. */
public final class FreeCamSmoke {
    private static final int WARMUP_TICKS = 16;
    private static final int SAMPLE_TICKS = 40;
    private static final int MIN_SAMPLE_FRAMES = 20;
    private static final int MAX_STAGE_TICKS = 240;
    private static final double CAMERA_DISTANCE = 8;
    // The pack lets a ray pass through up to three blocks of opaque material.
    private static final int WALL_THICKNESS = 5;
    private static final int NEAR_WALL = 3;
    private static final int FAR_WALL = 15;

    private enum Stage { MENU, LOADING, NORMAL, FREECAM, RETURNED }

    private Stage stage = Stage.MENU;
    private int stageTicks;
    private volatile int exposedId = -1;
    private volatile int hiddenId = -1;
    private volatile Throwable setupFailure;
    private Entity exposed;
    private Entity hidden;
    private double playerX;
    private double playerY;
    private double playerZ;
    private Object worker;
    private Field workerX;
    private Field workerY;
    private Field workerZ;
    private Method toggle;
    private Method clear;
    private Method camera;
    private Method isActive;
    private Method isCulled;
    private Samples samples = new Samples();
    private Samples normal;
    private Samples detached;
    private boolean renderedExposed;
    private boolean renderedHidden;

    boolean tick(Minecraft mc) throws Exception {
        ++stageTicks;
        switch (stage) {
            case MENU:
                if (mc.currentScreen == null || stageTicks < 12) return false;
                require(mc.gameSettings.getSoundLevel(SoundCategory.MASTER) == 0.0F, "The isolated client must be muted");
                mc.gameSettings.pauseOnLostFocus = false;
                mc.gameSettings.thirdPersonView = 0;
                WorldSettings settings = new WorldSettings(6953L, GameType.CREATIVE, false, false, WorldType.FLAT);
                settings.setGeneratorOptions("3;minecraft:bedrock;1;");
                mc.launchIntegratedServer("ceqol-freecam-" + System.currentTimeMillis(), "CE QoL camera culling", settings);
                enter(Stage.LOADING);
                return false;
            case LOADING:
                if (setupFailure != null) throw new AssertionError("Failed to set up the wall fixture", setupFailure);
                require(stageTicks < 600, "World or fixture entities did not load");
                if (mc.currentScreen != null || mc.world == null || mc.player == null || mc.getIntegratedServer() == null) return false;
                if (worker == null) {
                    connect(mc);
                    return false;
                }
                if (hiddenId < 0) return false;
                exposed = mc.world.getEntityByID(exposedId);
                hidden = mc.world.getEntityByID(hiddenId);
                if (exposed == null || hidden == null || mc.player.getDistanceSq(playerX, playerY, playerZ) >= 0.01
                        || !hasWall(mc, NEAR_WALL) || !hasWall(mc, FAR_WALL)) return false;
                lookEast(mc.player);
                enter(Stage.NORMAL);
                return false;
            default:
                require(mc.world != null && mc.player != null && mc.currentScreen == null, "The fixture left the game view");
                require(stageTicks <= MAX_STAGE_TICKS, "Too few rendered frames in " + stage);
                if (stageTicks < WARMUP_TICKS + SAMPLE_TICKS || samples.frames() < MIN_SAMPLE_FRAMES) return false;
                logSamples(mc);
                if (stage == Stage.NORMAL) {
                    normal = samples;
                    require((boolean) toggle.invoke(null, mc), "DebrisClient did not enable FreeCam");
                    Entity view = (Entity) camera.invoke(null);
                    double detachedX = playerX + CAMERA_DISTANCE;
                    view.setLocationAndAngles(detachedX, playerY, playerZ, -90.0F, 0.0F);
                    view.prevPosX = view.lastTickPosX = detachedX;
                    view.prevPosY = view.lastTickPosY = playerY;
                    view.prevPosZ = view.lastTickPosZ = playerZ;
                    lookEast(view);
                    enter(Stage.FREECAM);
                } else if (stage == Stage.FREECAM) {
                    detached = samples;
                    require((boolean) toggle.invoke(null, mc) && !(boolean) isActive.invoke(null),
                            "DebrisClient did not exit FreeCam");
                    enter(Stage.RETURNED);
                } else {
                    validate();
                    System.out.println("DROPS_SMOKE_FREECAM_PASS playerCamera=true detachedCamera=true "
                            + "exposedEntityVisible=true occludedEntityCulled=true returnsToPlayer=true");
                    return true;
                }
                return false;
        }
    }

    private void connect(Minecraft mc) throws Exception {
        Class<?> freeCam = Class.forName("com.github.debris.debrisclient.feat.FreeCam");
        toggle = freeCam.getMethod("toggle", Minecraft.class);
        clear = freeCam.getMethod("clear", Minecraft.class);
        camera = freeCam.getMethod("getFreeCamera");
        isActive = freeCam.getMethod("isActive");
        Class<?> culling = Class.forName("meldexun.entityculling.EntityCulling");
        require(!(boolean) culling.getMethod("useOpenGlBasedCulling").invoke(null), "Expected the CPU culling path");
        Class<?> config = Class.forName("meldexun.entityculling.config.EntityCullingConfig");
        Object entityOptions = config.getField("entity").get(null);
        require(config.getField("enabled").getBoolean(null)
                        && entityOptions.getClass().getField("skipHiddenEntityRendering").getBoolean(entityOptions),
                "Entity culling must be enabled in the test fixture");
        Field workerField = culling.getDeclaredField("cullingThread");
        workerField.setAccessible(true);
        worker = workerField.get(null);
        require(worker != null && ((Thread) worker).isAlive(), "EntityCulling did not start its worker");
        workerX = workerField("camX");
        workerY = workerField("camY");
        workerZ = workerField("camZ");
        isCulled = Class.forName("meldexun.entityculling.util.ICullable").getMethod("isCulled");
        playerX = 34.5;
        playerY = 128.0;
        playerZ = 40.5;
        UUID playerId = mc.player.getUniqueID();
        mc.getIntegratedServer().addScheduledTask(() -> {
            try {
                EntityPlayerMP player = mc.getIntegratedServer().getPlayerList().getPlayerByUUID(playerId);
                WorldServer world = player.getServerWorld();
                placeStone(world, 0, -1, 0);
                placeWall(world, NEAR_WALL);
                placeWall(world, FAR_WALL);
                player.setPositionAndUpdate(playerX, playerY, playerZ);
                exposedId = spawnSheep(world, 12);
                hiddenId = spawnSheep(world, 22);
            } catch (Throwable failure) {
                setupFailure = failure;
            }
        });
    }

    private Field workerField(String name) throws NoSuchFieldException {
        Field field = worker.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private boolean hasWall(Minecraft mc, int offset) {
        for (int x = offset; x < offset + WALL_THICKNESS; x++) {
            if (mc.world.getBlockState(new BlockPos(playerX + x, playerY + 1, playerZ)).getBlock() != Blocks.STONE) {
                return false;
            }
        }
        return true;
    }

    private void placeWall(WorldServer world, int offset) {
        for (int x = offset; x < offset + WALL_THICKNESS; x++) {
            for (int y = -1; y <= 6; y++) {
                for (int z = -8; z <= 8; z++) {
                    placeStone(world, x, y, z);
                }
            }
        }
    }

    private void placeStone(WorldServer world, double dx, int dy, int dz) {
        world.setBlockState(new BlockPos(playerX + dx, playerY + dy, playerZ + dz), Blocks.STONE.getDefaultState(), 3);
    }

    private int spawnSheep(WorldServer world, double offset) {
        placeStone(world, offset, -1, 0);
        EntitySheep sheep = new EntitySheep(world);
        sheep.setNoAI(true);
        sheep.setSilent(true);
        sheep.setLocationAndAngles(playerX + offset, playerY, playerZ, 90.0F, 0.0F);
        require(world.spawnEntity(sheep), "Could not spawn the fixture sheep");
        return sheep.getEntityId();
    }

    private static void lookEast(Entity entity) {
        entity.prevRotationYaw = entity.rotationYaw = -90.0F;
        entity.prevRotationPitch = entity.rotationPitch = 0.0F;
    }

    private void enter(Stage next) {
        stage = next;
        stageTicks = 0;
        samples = new Samples();
    }

    void close(Minecraft mc) throws Exception {
        if (isActive != null && (boolean) isActive.invoke(null)) clear.invoke(null, mc);
    }

    @SubscribeEvent
    public void rendered(RenderLivingEvent.Post<?> event) {
        if (event.getEntity() == exposed) renderedExposed = true;
        if (event.getEntity() == hidden) renderedHidden = true;
    }

    @SubscribeEvent
    public void renderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            renderedExposed = renderedHidden = false;
            return;
        }
        if (stage.ordinal() < Stage.NORMAL.ordinal() || stageTicks < WARMUP_TICKS) return;
        try {
            double origin = workerX.getDouble(worker);
            if (Math.abs(origin - playerX) < 1.5) samples.playerFrames++;
            else if (Math.abs(origin - (playerX + CAMERA_DISTANCE)) < 1.5) samples.detachedFrames++;
            else samples.otherFrames++;
            if ((boolean) isCulled.invoke(exposed)) samples.exposedCulled++;
            if ((boolean) isCulled.invoke(hidden)) samples.hiddenCulled++;
            if (renderedExposed) samples.exposedDrawn++;
            if (renderedHidden) samples.hiddenDrawn++;
        } catch (ReflectiveOperationException failure) {
            setupFailure = failure;
        }
    }

    private void logSamples(Minecraft mc) throws IllegalAccessException {
        System.out.println("DROPS_SMOKE_FREECAM_SAMPLES " + stage + " player=" + samples.playerFrames
                + " detached=" + samples.detachedFrames + " other=" + samples.otherFrames
                + " exposedCulled=" + samples.exposedCulled + " hiddenCulled=" + samples.hiddenCulled
                + " exposedDrawn=" + samples.exposedDrawn + " hiddenDrawn=" + samples.hiddenDrawn);
        Vec3d origin = new Vec3d(workerX.getDouble(worker), workerY.getDouble(worker), workerZ.getDouble(worker));
        System.out.println("DROPS_SMOKE_FREECAM_GEOMETRY " + stage + " origin=" + origin
                + " exposedRay=" + rayHit(mc, origin, exposed) + " hiddenRay=" + rayHit(mc, origin, hidden));
    }

    private static BlockPos rayHit(Minecraft mc, Vec3d origin, Entity target) {
        RayTraceResult hit = mc.world.rayTraceBlocks(origin, target.getEntityBoundingBox().getCenter());
        return hit == null ? null : hit.getBlockPos();
    }

    private void validate() {
        require(setupFailure == null, "Could not sample the culling worker");
        require(normal.playerFrames == normal.frames() && samples.playerFrames == samples.frames(),
                "The culling worker did not use the player's camera outside FreeCam");
        require(detached.detachedFrames == detached.frames(), "The culling worker switched away from the live FreeCam camera");
        require(detached.exposedCulled == 0 && detached.exposedDrawn > 0,
                "The unobstructed sheep was culled or never rendered in FreeCam");
        require(detached.hiddenCulled == detached.frames() && detached.hiddenDrawn == 0,
                "The sheep behind the second wall was not culled in FreeCam");
        require(normal.exposedCulled == normal.frames() && samples.exposedCulled == samples.frames(),
                "The first wall did not cull the sheep from the player's camera");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class Samples {
        int playerFrames, detachedFrames, otherFrames;
        int exposedCulled, hiddenCulled, exposedDrawn, hiddenDrawn;

        int frames() { return playerFrames + detachedFrames + otherFrames; }
    }
}
