package dev.rlcraftceaddons.ceqol.compat.mining;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.SPacketBlockChange;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Confirm local instant-break predictions without touching break speed, progress or drops. */
public final class MiningResync {
    private final MiningChecks checks;
    private volatile MinecraftServer server;
    // Only read and written on the client thread.
    private final Set<BlockPos> clicked=new LinkedHashSet<>();

    MiningResync(MiningChecks checks) {
        this.checks=checks;
    }
    public MiningResync() {
        this(new MiningChecks());
    }

    public void starting(MinecraftServer local) {
        checks.clear();
        server=local;
    }
    public void stopped() {
        server=null;
        checks.clear();
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void click(PlayerInteractEvent.LeftClickBlock event) {
        if(!event.getWorld().isRemote || !Feature.MINING_RESYNC.enabled() || server==null) return;
        Minecraft mc=Minecraft.getMinecraft();
        if(!mc.isCallingFromMinecraftThread() || mc.getIntegratedServer()!=server || !mc.isSingleplayer()
                || mc.world!=event.getWorld() || mc.player!=event.getEntityPlayer()
                || mc.player.isSpectator() || mc.player.isCreative()) return;
        recordClick(mc.world,event.getPos());
    }

    void recordClick(World world,BlockPos pos) {
        if(clicked.size()<MiningChecks.LIMIT && matches(world,pos,false)) clicked.add(pos.toImmutable());
    }

    void confirmAir(World world,int playerId,int dimension) {
        for(BlockPos pos:clicked) if(matches(world,pos,true))
            checks.submit(playerId,dimension,pos);
    }

    @SubscribeEvent
    public void clientTick(TickEvent.ClientTickEvent event) {
        if(event.phase!=TickEvent.Phase.END || clicked.isEmpty()) return;
        try {
            Minecraft mc=Minecraft.getMinecraft();
            if(!Feature.MINING_RESYNC.enabled() || server==null || mc.getIntegratedServer()!=server
                    || mc.player==null || mc.world==null || !mc.isSingleplayer()) return;
            // Ordinary mining still has a block at the end of the first client tick.
            confirmAir(mc.world,mc.player.getEntityId(),mc.player.dimension);
        } finally { clicked.clear(); }
    }

    @SubscribeEvent
    public void unload(WorldEvent.Unload event) {
        if(event.getWorld().isRemote) {
            clicked.clear();
            checks.clear();
        }
    }

    @SubscribeEvent
    public void serverTick(TickEvent.ServerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END) return;
        MinecraftServer local=server;
        if(local==null || !local.isCallingFromMinecraftThread() || !checks.advance()) return;
        if(!Feature.MINING_RESYNC.enabled()) { checks.clear();return; }
        MiningChecks.Check check;
        while((check=checks.poll())!=null) {
            for(EntityPlayerMP player:local.getPlayerList().getPlayers()) {
                if(player.getEntityId()!=check.playerId || player.dimension!=check.dimension) continue;
                if(player.connection!=null && player.connection.netManager.isLocalChannel()
                        && player.connection.netManager.isChannelOpen() && player.isEntityAlive()
                        && !player.isSpectator() && !player.isCreative()) reconcile(player,check.pos);
                break;
            }
        }
    }

    static boolean matches(World world,BlockPos pos,boolean air) {
        return !world.isOutsideBuildHeight(pos) && world.isBlockLoaded(pos,false)
                && (world.getBlockState(pos).getMaterial()==Material.AIR)==air;
    }
    static SPacketBlockChange correction(World world,BlockPos pos) {
        return matches(world,pos,false) ? new SPacketBlockChange(world,pos) : null;
    }
    private static void reconcile(EntityPlayerMP player,BlockPos pos) {
        WorldServer world=player.getServerWorld();
        if(!world.getPlayerChunkMap().isPlayerWatchingChunk(player,pos.getX()>>4,pos.getZ()>>4)) return;
        SPacketBlockChange change=correction(world,pos);
        if(change==null) return;
        player.connection.sendPacket(change);
        // The client may have discarded a chest or other tile. Never create a tile for this check.
        if(change.getBlockState().getBlock().hasTileEntity(change.getBlockState())) {
            TileEntity tile=world.getChunk(pos).getTileEntity(pos,Chunk.EnumCreateEntityType.CHECK);
            if(tile!=null && !tile.isInvalid()) {
                SPacketUpdateTileEntity update;
                try { update=tile.getUpdatePacket(); }
                catch(RuntimeException unsupported) {
                    org.apache.logging.log4j.LogManager.getLogger("CE QoL").debug(
                            "Skipping tile update after mining resync at {}",pos,unsupported);
                    return;
                }
                if(update!=null) player.connection.sendPacket(update);
            }
        }
    }
}
