package dev.rlcraftceaddons.ceqol.compat.mining;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.util.math.BlockPos;

/** Only immutable coordinates and identifiers cross threads. Never retain worlds or players. */
final class MiningChecks {
    static final int LIMIT=32, BUDGET=8, DELAY=2;
    static final class Check {
        final int playerId,dimension;
        final BlockPos pos;
        final long due;
        Check(int playerId,int dimension,BlockPos pos,long due) {
            this.playerId=playerId;
            this.dimension=dimension;
            this.pos=pos.toImmutable();
            this.due=due;
        }
    }

    private final Map<BlockPos,Check> pending=new LinkedHashMap<>();
    private long tick;
    private int remaining;

    synchronized void submit(int playerId,int dimension,BlockPos pos) {
        Check old=pending.get(pos);
        if(old!=null && old.playerId==playerId && old.dimension==dimension) return;
        if(old!=null) pending.remove(pos);
        if(pending.size()>=LIMIT) return;
        Check check=new Check(playerId,dimension,pos,tick+DELAY);
        pending.put(check.pos,check);
    }

    // Advance on the server thread. A request arriving just before END still waits one full tick.
    synchronized boolean advance() {
        tick++;
        remaining=BUDGET;
        return !pending.isEmpty();
    }
    synchronized Check poll() {
        if(remaining==0 || pending.isEmpty()) return null;
        Iterator<Check> entries=pending.values().iterator();
        Check first=entries.next();
        if(first.due>tick) return null;
        entries.remove();
        remaining--;
        return first;
    }
    synchronized void clear() { pending.clear(); }
}
