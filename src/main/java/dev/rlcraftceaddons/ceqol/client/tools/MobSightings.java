package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;

/** Retain recent UUIDs across chunk unloads, entity ID reuse and brief trips out of range. */
final class MobSightings {
    private static final int FORGET_TICKS = 20 * 60;
    private final Map<UUID, Integer> seen = new HashMap<>();
    private Integer stamp;

    boolean first(UUID id, int tick) {
        if(stamp==null || stamp.intValue()!=tick) stamp=tick;
        Integer last = seen.put(id, stamp);
        return last == null || tick - last >= FORGET_TICKS;
    }

    void expire(int tick) { seen.values().removeIf(last -> tick - last >= FORGET_TICKS); }
    void clear() { seen.clear(); }
}
