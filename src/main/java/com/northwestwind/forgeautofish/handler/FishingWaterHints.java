package com.northwestwind.forgeautofish.handler;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Reports the landing conditions of a player's current cast, independently of automation. */
public final class FishingWaterHints {
    private static final String MESSAGE_PREFIX = "ceqol.fishing.water.";
    private enum Landing { MOVING, WATER, DRY, ENTITY }

    private final Cast singleplayer = new Cast();
    private final Cast multiplayer = new Cast();

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Feature.FISHING_WATER_HINT.enabled()) return;
        if (event.side.isClient()) {
            Minecraft mc = Minecraft.getMinecraft();
            if (event.player == mc.player && !mc.isIntegratedServerRunning()) {
                multiplayer.observe(event.player, false);
            }
        } else if (event.player instanceof EntityPlayerMP) {
            EntityPlayerMP player = (EntityPlayerMP) event.player;
            if (player.connection != null && player.connection.getNetworkManager().isLocalChannel()) {
                singleplayer.observe(player, true);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLocalStatus(ClientChatReceivedEvent event) {
        if (event.getType() != ChatType.GAME_INFO || !(event.getMessage() instanceof TextComponentTranslation)
                || !Feature.FISHING_WATER_HINT.enabled()) return;
        TextComponentTranslation message = (TextComponentTranslation) event.getMessage();
        Minecraft mc = Minecraft.getMinecraft();
        if (!mc.isIntegratedServerRunning() || !message.getKey().startsWith(MESSAGE_PREFIX)) return;
        // FTBLib replaces the normal packet listener with its own notification overlay.
        mc.ingameGUI.setOverlayMessage(message, false);
        event.setCanceled(true);
    }

    private static final class Cast {
        private WeakReference<EntityFishHook> previousHook = new WeakReference<>(null);
        private Landing previousLanding = Landing.MOVING;
        private int stableTicks;
        private boolean reported;

        void observe(EntityPlayer player, boolean authoritative) {
            EntityFishHook hook = player.fishEntity;
            if (hook != previousHook.get()) {
                previousHook = new WeakReference<>(hook);
                previousLanding = Landing.MOVING;
                stableTicks = 0;
                reported = false;
            }
            if (reported || !player.isEntityAlive() || !FishingCycle.isLiveHook(hook, player)
                    || hook.getClass() != EntityFishHook.class) return;

            World world = player.world;
            BlockPos pos = new BlockPos(hook);
            Landing landing = landing(world, pos, hook, authoritative);
            if (landing != previousLanding) {
                previousLanding = landing;
                stableTicks = 0;
            }
            if (landing == Landing.MOVING || ++stableTicks < 3) return;

            ITextComponent message;
            switch (landing) {
                case WATER:
                    message = EternalAbyssFishingPool.warning(world, pos);
                    if (message == null) message = hint("ready");
                    if (!authoritative) message = hint("local", message);
                    break;
                case DRY:
                    message = hint("dry");
                    break;
                case ENTITY:
                    message = hint("entity");
                    break;
                default:
                    return;
            }
            reported = true;
            player.sendStatusMessage(message, true);
        }
    }

    private static Landing landing(World world, BlockPos pos, EntityFishHook hook, boolean authoritative) {
        if (hook.caughtEntity != null && hook.caughtEntity.isEntityAlive()) return Landing.ENTITY;
        if (!world.isBlockLoaded(pos, false)) return Landing.MOVING;
        IBlockState state = world.getBlockState(pos);
        Material material = state.getMaterial();
        if (material == Material.WATER) {
            // The vanilla bobber starts its bite cycle only with a positive liquid height.
            return state.getPropertyKeys().contains(BlockLiquid.LEVEL)
                    && BlockLiquid.getBlockLiquidHeight(state, world, pos) > 0 ? Landing.WATER : Landing.MOVING;
        }
        if (material == Material.LAVA || hook.onGround || authoritative && GroundState.embedded(hook)) {
            return Landing.DRY;
        }
        return Landing.MOVING;
    }

    static ITextComponent hint(String key, Object... arguments) {
        return new TextComponentTranslation(MESSAGE_PREFIX + key, arguments);
    }

    private static final class GroundState {
        private static final Field IN_GROUND = findField();

        private static Field findField() {
            try {
                return ObfuscationReflectionHelper.findField(EntityFishHook.class, "field_146051_au");
            } catch (RuntimeException absent) {
                return null;
            }
        }

        static boolean embedded(EntityFishHook hook) {
            if (IN_GROUND == null) return false;
            try {
                return IN_GROUND.getBoolean(hook);
            } catch (IllegalAccessException ignored) {
                return false;
            }
        }
    }
}
