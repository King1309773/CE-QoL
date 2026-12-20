package dev.rlcraftceaddons.ceqol.compat.memory;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class SessionCleanupTest {
    @Test public void onlyEmptyListenersForExactProgressAreReleased() {
        Object departed = new String("player"), rejoined = new String("player");
        Map<Object, Set<?>> listeners = new IdentityHashMap<>();
        listeners.put(departed, Collections.singleton("active"));
        listeners.put(rejoined, Collections.emptySet());
        SessionCleanup.removeEmpty(listeners, departed);
        assertEquals(2, listeners.size());
        listeners.put(departed, Collections.emptySet());
        SessionCleanup.removeEmpty(listeners, departed);
        SessionCleanup.removeEmpty(listeners, departed);
        assertFalse(listeners.containsKey(departed));
        assertTrue(listeners.containsKey(rejoined));
    }

    @Test public void bothCarpetIndexesRetainOtherSessions() {
        Object old = new String("same"), current = new String("same");
        Map<Object,String> remote = new IdentityHashMap<>();
        Set<Object> valid = Collections.newSetFromMap(new IdentityHashMap<>());
        remote.put(old,"a"); remote.put(current,"b");
        valid.add(old); valid.add(current);
        SessionCleanup.removePlayers(remote, valid, p -> p == old);
        assertEquals(Collections.singleton(current),remote.keySet());
        assertSame(current, valid.iterator().next());
        assertEquals(1, valid.size());
        assertEquals("b",remote.get(current));
    }
}
