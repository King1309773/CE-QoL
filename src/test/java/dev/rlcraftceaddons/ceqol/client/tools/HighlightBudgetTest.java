package dev.rlcraftceaddons.ceqol.client.tools;

import java.nio.FloatBuffer;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class HighlightBudgetTest {
    @Test public void interpolatedBoundsTrackMovementAndSize() {
        MobHighlights.Mark m=new MobHighlights.Mark(null,true,0,false,1,new MobOptions(),0);
        net.minecraft.util.math.AxisAlignedBB raw=new net.minecraft.util.math.AxisAlignedBB(-1,2,3,4,5,6);
        for(double pad:new double[]{.04,.10}) for(double delta:new double[]{0,.2,-.5,1}) {
            net.minecraft.util.math.AxisAlignedBB expected=raw.grow(pad).offset(delta,-delta,delta);
            assertEquals(expected,m.bounds(raw,pad,delta,-delta,delta));
            assertSame(m.box,m.bounds(raw,pad,delta,-delta,delta));
            assertEquals(raw.grow(1).grow(pad),m.bounds(raw.grow(1),pad,0,0,0));
        }
    }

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
        assertFalse(layout.onScreen(0,0,1));
        assertFalse(layout.onScreen(4,0,-1));
        assertFalse(layout.onScreen(0,-2,-1));
        assertTrue(layout.onScreen(0,0,-1));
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

    @Test public void overlappingTypesRespectIndividualMasksAndKeepAllArrivalTags() {
        MobOptions o=new MobOptions();
        MobOptions.Display rare=o.display.get(MobOptions.Layer.RARE);
        MobOptions.Display champion=o.display.get(MobOptions.Layer.CHAMPION);
        MobOptions.Display blight=o.display.get(MobOptions.Layer.BLIGHT);
        rare.color=123;
        champion.color=456;
        blight.color=789;
        MobHighlights.Mark m=new MobHighlights.Mark(null,true,4,true,2,o,0);
        assertEquals(789,m.color);
        blight.box=blight.glow=blight.label=false;
        champion.glow=champion.label=false;
        rare.glow=false;
        m=new MobHighlights.Mark(null,true,4,true,2,o,0);
        assertEquals(456,m.color);
        assertFalse(m.showGlow);
        assertTrue(m.tagRare && !m.tagBlight && m.tagStars==0);
        assertTrue(m.rare && m.blight && m.stars==4);
        champion.box=false;
        rare.label=false;
        m=new MobHighlights.Mark(null,true,4,true,2,o,0);
        assertEquals(123,m.color);
        assertFalse(m.showLabel);
        rare.box=false;
        assertEquals(-1,new MobHighlights.Mark(null,true,4,true,2,o,0).color);
    }

    @Test public void labelPriorityOnlyConsidersEnabledTagsThenDistanceThenScanOrder() {
        for(MobOptions.Priority order:MobOptions.Priority.values()) {
            MobOptions o=new MobOptions();
            o.priority=order;
            PriorityQueue<MobHighlights.Mark> q=new PriorityQueue<>();
            q.add(new MobHighlights.Mark(null,false,2,false,2,o,0));
            q.add(new MobHighlights.Mark(null,true,0,false,7,o,1));
            q.add(new MobHighlights.Mark(null,false,5,false,9,o,2));
            q.add(new MobHighlights.Mark(null,false,5,false,9,o,3));
            assertEquals(order.ordinal(),q.remove().order);
        }
        MobOptions o=new MobOptions();
        o.priority=MobOptions.Priority.STARS;
        o.display.get(MobOptions.Layer.CHAMPION).label=false;
        assertEquals(0,new MobHighlights.Mark(null,true,5,true,8,o,0).priority);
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
