package dev.rlcraftceaddons.ceqol.client.tools;

import java.nio.FloatBuffer;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class HighlightBudgetTest {
    @Test public void stablePrefixMatchesFullSortWithTies() {
        Random r = new Random(163);
        NearestTargets<int[]> prefix = new NearestTargets<>(v -> v[0]);
        for (int limit : new int[]{0,1,12,32,256}) {
            List<int[]> all = new ArrayList<>();
            for (int i = 0; i < 4000; i++) {
                int[] pair = {r.nextInt(120),i};
                all.add(pair);
                prefix.offer(pair,limit);
            }
            all.sort(Comparator.comparingInt(v -> v[0]));
            assertEquals(limit,prefix.size());
            for (int i = 0; i < limit; i++) assertSame(all.get(i),prefix.get(i));
            prefix.clear();
            assertEquals(0,prefix.size());
        }
    }

    @Test public void projectionRejectsBehindOffscreenAndOverlappingQuads() {
        FloatBuffer model = FloatBuffer.allocate(16), projection = FloatBuffer.allocate(16);
        for (int i = 0; i < 16; i += 5) model.put(i,1);
        projection.put(0,1).put(5,1).put(11,-1);
        LabelLayout layout = new LabelLayout(12);
        layout.begin(model,projection,0,0);
        assertFalse(layout.accept(0,0,1,.01f,40,9));
        assertFalse(layout.accept(2,0,-1,.01f,40,9));
        assertTrue(layout.accept(0,0,-1,.01f,40,9));
        assertFalse(layout.accept(.1,0,-2,.02f,40,9));
        assertTrue(layout.accept(.7,0,-1,.01f,40,9));
        assertTrue(layout.accept(0,.3,-1,.01f,40,9));
        layout.begin(model,projection,0,0);
        assertTrue(layout.accept(0,0,-1,.01f,40,9));
        model.put(12,-3);
        layout.begin(model,projection,0,0);
        assertFalse(layout.accept(0,0,-1,.01f,40,9));
        assertTrue(layout.accept(3,0,-1,.01f,40,9));
    }

    @Test public void stylesKeepDetectionAndNotificationSettings() {
        MobOptions o = new MobOptions();
        o.champion = o.blight = true;
        o.stars = 6;
        o.notify = false;
        o.range = 19;
        o.extra.add("test:pig");
        for (MobOptions.Style s : MobOptions.Style.values()) {
            s.apply(o);
            assertTrue(s.matches(o));
            assertTrue(o.champion && o.blight && !o.rare && !o.notify);
            assertEquals(6,o.stars);
            assertEquals(19,o.range);
            assertTrue(o.extra.contains("test:pig"));
            o.avoidOverlap = false;
            assertFalse(s.matches(o));
        }
    }
}
