package dev.rlcraftceaddons.ceqol.compat.freecam;

import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Publishes DebrisClient's camera for EntityCulling's background ray tracer. */
public final class FreeCamCullingCamera {
    private static final Logger LOG = LogManager.getLogger("CEQoL");
    private static volatile Entity publishedCamera;

    private final Method isActive;
    private final Method getCamera;
    private boolean unavailable;

    private FreeCamCullingCamera(Method isActive, Method getCamera) {
        this.isActive = isActive;
        this.getCamera = getCamera;
    }

    public static void register() {
        if (!Loader.isModLoaded("debrisclient") || !Loader.isModLoaded("entityculling")) return;
        try {
            Class<?> freeCam = Class.forName("com.github.debris.debrisclient.feat.FreeCam", false,
                    FreeCamCullingCamera.class.getClassLoader());
            MinecraftForge.EVENT_BUS.register(new FreeCamCullingCamera(
                    freeCam.getMethod("isActive"), freeCam.getMethod("getFreeCamera")));
        } catch (ReflectiveOperationException | LinkageError failure) {
            LOG.debug("DebrisClient FreeCam API unavailable for EntityCulling", failure);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void updateCamera(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || unavailable) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        try {
            // DebrisClient's state and camera are owned by the client thread.
            Object camera = minecraft.world != null && minecraft.player != null && Boolean.TRUE.equals(isActive.invoke(null))
                    ? getCamera.invoke(null) : null;
            publishedCamera = camera instanceof Entity && ((Entity) camera).world == minecraft.world ? (Entity) camera : null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            publishedCamera = null;
            unavailable = true;
            LOG.warn("Could not track the DebrisClient FreeCam camera", failure);
        }
    }

    public static Entity cameraForCulling(Minecraft minecraft) {
        Entity camera = publishedCamera;
        if (camera != null && minecraft.player != null && camera.world == minecraft.world) return camera;
        return minecraft.getRenderViewEntity();
    }
}
