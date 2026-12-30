package dev.rlcraftceaddons.ceqol.client.tools;
import org.junit.Test;
import static org.junit.Assert.*;

public class PackPerformanceTest {
    @Test public void rollingWindowForgetsOldStalls() {
        FrameWindow w=new FrameWindow();
        w.add(100000000L);
        for(int i=1;i<100;i++)w.add(10000000L);
        assertEquals(10,w.low(),.01);
        assertEquals(10.9,w.millis(),.01);
        for(int i=0;i<501;i++)w.add(10000000L);
        assertEquals(100,w.low(),.01);
        assertEquals(100,w.fps(),.01);
        w.clear();
        assertEquals(0,w.fps(),0);
    }
    @Test public void budgetAndRangeAreIndependent() {
        PackRender.Budget b=new PackRender.Budget();
        for(int i=0;i<100;i++)assertFalse(b.skip(64,true,true));
        assertTrue(b.skip(1025,false,true));
        for(int i=0;i<80;i++)assertFalse(b.skip(1024,true,true));
        assertTrue(b.skip(65,true,false));
        assertFalse(b.skip(65,false,true));
        assertFalse(b.skip(4096,false,false));
    }
    @Test public void excludesAlphaAndUnlistedCreatures() {
        assertTrue(PackRender.animal("maka"));
        assertFalse(PackRender.animal("makaalpha"));
        assertFalse(PackRender.animal("grue"));
    }
}
