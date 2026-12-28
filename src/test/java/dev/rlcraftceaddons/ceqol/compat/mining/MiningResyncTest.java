package dev.rlcraftceaddons.ceqol.compat.mining;

import io.netty.buffer.Unpooled;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.SPacketBlockChange;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.storage.WorldInfo;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.*;

public class MiningResyncTest {
    private static final BlockPos POS=new BlockPos(3,64,-12);
    @BeforeClass public static void bootstrap() { Bootstrap.register(); }

    private static final class Cell extends World {
        boolean loaded=true;
        IBlockState state=Blocks.COBBLESTONE.getDefaultState();
        Cell(boolean client) { super(null,new WorldInfo(){},new WorldProviderSurface(),new Profiler(),client); }
        @Override protected IChunkProvider createChunkProvider() { throw new AssertionError("chunk load"); }
        @Override protected boolean isChunkLoaded(int x,int z,boolean allowEmpty) { return loaded; }
        @Override public IBlockState getBlockState(BlockPos pos) {
            assertTrue(loaded);
            assertEquals(POS,pos);
            return state;
        }
    }

    @Test public void predictedAirReceivesActualCobblestoneOverVanillaPacket() throws Exception {
        Cell client=new Cell(true),server=new Cell(false);
        MiningChecks queue=new MiningChecks();
        MiningResync listener=new MiningResync(queue);
        listener.recordClick(client,POS);
        client.state=Blocks.AIR.getDefaultState();
        listener.confirmAir(client,123,0);
        queue.advance();
        assertNull(queue.poll());
        queue.advance();
        SPacketBlockChange sent=MiningResync.correction(server,queue.poll().pos);
        assertNotNull(sent);
        PacketBuffer buf=new PacketBuffer(Unpooled.buffer());
        try {
            sent.writePacketData(buf);
            SPacketBlockChange received=new SPacketBlockChange();
            received.readPacketData(buf);
            assertEquals(POS,received.getBlockPosition());
            assertSame(Blocks.COBBLESTONE,received.getBlockState().getBlock());
            assertSame(Blocks.COBBLESTONE,server.state.getBlock());
        } finally { buf.release(); }
        assertNull(queue.poll());
    }

    @Test public void completedMiningAndUnloadedPositionsAreSkipped() {
        Cell server=new Cell(false);
        server.state=Blocks.AIR.getDefaultState();
        assertNull(MiningResync.correction(server,POS));
        server.state=Blocks.STONE.getDefaultState();
        assertSame(Blocks.STONE,MiningResync.correction(server,POS).getBlockState().getBlock());
        assertNull(MiningResync.correction(server,new BlockPos(3,256,-12)));
        server.loaded=false;
        assertNull(MiningResync.correction(server,POS));
    }

    @Test public void repeatedClicksDoNotPostponeOrDuplicateChecks() {
        MiningChecks checks=new MiningChecks();
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos(3,64,-12);
        checks.submit(2,0,pos);
        pos.setPos(0,1,2);
        checks.advance();
        checks.submit(2,0,POS);
        checks.advance();
        assertEquals(POS,checks.poll().pos);
        assertNull(checks.poll());
    }

    @Test public void burstsAreBoundedAndClearedOnWorldChange() {
        MiningChecks checks=new MiningChecks();
        for(int i=0;i<500;i++) checks.submit(1,0,POS.east(i));
        checks.advance(); checks.advance();
        for(int i=0;i<MiningChecks.LIMIT;i++) {
            if(i>0 && i%MiningChecks.BUDGET==0) {
                assertNull(checks.poll());
                assertTrue(checks.advance());
            }
            assertEquals(POS.east(i),checks.poll().pos);
        }
        assertFalse(checks.advance());
        assertNull(checks.poll());
        checks.submit(1,0,POS);
        checks.advance();
        checks.clear();
        assertFalse(checks.advance());
        assertNull(checks.poll());
    }

    @Test public void ordinaryMiningAndClickingAirNeverSubmit() {
        Cell client=new Cell(true);
        MiningChecks checks=new MiningChecks();
        MiningResync listener=new MiningResync(checks);
        listener.recordClick(client,POS);
        listener.confirmAir(client,123,0);
        assertFalse(checks.advance());
        listener.unload(new net.minecraftforge.event.world.WorldEvent.Unload(client));
        client.state=Blocks.AIR.getDefaultState();
        listener.recordClick(client,POS);
        listener.confirmAir(client,123,0);
        assertFalse(checks.advance());
    }

    @Test public void sameCoordinatesInAnotherDimensionMustWaitAgain() {
        MiningChecks checks=new MiningChecks();
        checks.submit(1,0,POS); checks.advance();
        checks.submit(2,-1,POS); checks.advance();
        assertNull(checks.poll());
        checks.advance();
        MiningChecks.Check next=checks.poll();
        assertEquals(2,next.playerId);
        assertEquals(-1,next.dimension);
    }
}
