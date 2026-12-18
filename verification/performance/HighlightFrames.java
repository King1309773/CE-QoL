package smoke;

import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import static smoke.HighlightBench.*;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.ScreenShotHelper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.*;
import dev.rlcraftceaddons.ceqol.client.tools.*;

/** Render ticks in the real game loop. Retrieve GPU timestamps 16 frames later. */
public final class HighlightFrames {
    final HighlightBench b;
    final PrintWriter out;
    static final String[] modes={"off","chests","boxes","glow","both","all","balanced","unfiltered","radius"};
    static final int DEPTH=16;
    final int[] begin=new int[DEPTH],end=new int[DEPTH];
    final long[] dt=new long[DEPTH],cpu=new long[DEPTH],time=new long[DEPTH];
    final ArrayList<String> rows=new ArrayList<>();
    int index=-1,mode,n;
    boolean checked,started,done;
    long steady,stop,last,nowStart;
    final boolean parts;
    HighlightFrames(HighlightBench b,Minecraft mc)throws Exception{
        this.b=b;
        System.out.println("PROFILE_GPU "+GL11.glGetString(GL11.GL_RENDERER)+" version="+GL11.glGetString(GL11.GL_VERSION)
            +" vsync="+mc.gameSettings.enableVsync+" jvm="+System.getProperty("java.version"));
        parts="parts".equals(System.getProperty("drops.profile"));
        if(parts){ out=null; HighlightParts.run(b,mc); done=true; return; }
        out=new PrintWriter(new BufferedWriter(new FileWriter("../frames.csv")));
        out.println("round,mode,ms_epoch,interval_ns,cpu_wall_ns,gpu_span_ns");
        for(int i=0;i<DEPTH;i++){begin[i]=GL15.glGenQueries();end[i]=GL15.glGenQueries();}
        MinecraftForge.EVENT_BUS.register(this);
        next(mc);
    }
    void restart()throws Exception{index--; next(Minecraft.getMinecraft());}
    void next(Minecraft mc)throws Exception{
        if(++index==5*modes.length){
            out.close();
            MinecraftForge.EVENT_BUS.unregister(this);
            for(int i=0;i<DEPTH;i++){GL15.glDeleteQueries(begin[i]);GL15.glDeleteQueries(end[i]);}
            done=true;return;
        }
        int round=index/modes.length, pos=index%modes.length;
        mode=(round%2==0 ? pos+round : modes.length-1-pos+round)%modes.length;
        Method copy=ToolSettings.class.getDeclaredMethod("copy");copy.setAccessible(true);
        Object live=copy.invoke(b.settings),flags=get(live,"mobs");
        set(live,"containers",mode==1||mode==2||mode>=4);
        for(String k:new String[]{"champion","blight","rare"})set(flags,k,mode>=2);
        set(flags,"boxes",mode==2||mode>=4);set(flags,"labels",mode>=5);set(flags,"glow",mode>=3);
        set(flags,"glowRange",mode==6?32:mode==8?12:256);
        set(flags,"glowLimit",mode==6?12:0);
        set(flags,"avoidOverlap",mode!=7);
        ScanBench.field(ToolSettings.class,"live").set(null,live);
        n=0;last=0;checked=started=false;
        rows.clear();
        steady=System.nanoTime()+4000000000L;
        stop=steady+8000000000L;
    }
    void check(Minecraft mc)throws Exception{
        int marks=count(b.mobs,"marks"),boxes=count(b.chests,"boxes");
        int actual=0,drawn=0,expected=0;
        List<?> prefix=(List<?>)get(get(b.mobs,"closest"),"items");
        int labels = mode==7 ? 12 : mode>=5 ? (Integer)get(get(b.mobs,"layout"),"used")/4 : 0;
        if(mode>=5 && mode!=7)require(labels>=1 && labels<12,"unexpected number of labels "+labels);
        Class<?> renderLib=Class.forName("meldexun.renderlib.renderer.entity.EntityRenderer");
        Object renderer=renderLib.getConstructor().newInstance();
        Method outline=renderLib.getDeclaredMethod("shouldRenderOutlines",Entity.class);
        outline.setAccessible(true);
        for(Object mark:(List<?>)get(b.mobs,"marks")){
            boolean glowing=(boolean)outline.invoke(renderer,get(mark,"mob"));
            boolean wanted=mode==6 ? prefix.contains(mark) : mode==8 ? (double)get(mark,"distance")<=12 : mode>=3;
            require(glowing==wanted,"unexpected glowing target in "+modes[mode]);
            if(glowing)actual++;
            if(wanted)expected++;
            if(get(mark,"box")!=null)drawn++;
        }
        System.out.println("PROFILE_CHECK "+index+" "+modes[mode]+" marks="+marks+" boxes="+boxes+" bounds="+drawn+" glow="+actual+" labels="+labels);
        require(marks==(mode>=2?96:0) && boxes==(mode==1||mode==2||mode>=4?96:0) && actual==expected && (mode!=6 || actual==12) && (mode!=8 || actual>0 && actual<96)
                && drawn==(mode==2||mode>=4?96:0),"different targets");
        require(mc.currentScreen==null && !mc.gameSettings.hideGUI,"game obscured");
        if(index<modes.length)javax.imageio.ImageIO.write(ScreenShotHelper.createScreenshot(mc.displayWidth,mc.displayHeight,mc.getFramebuffer()),
                "png",new File("../captures","scene-"+modes[mode]+".png"));
    }
    boolean tick(Minecraft mc)throws Exception{
        if(done)return true;
        mc.player.rotationYaw=mc.player.prevRotationYaw=-90;
        mc.player.rotationPitch=mc.player.prevRotationPitch=3;
        if(System.nanoTime()>stop && !started) {
            require(checked,"no post-render validation");
            for(int i=Math.max(0,n-DEPTH);i<n;i++)read(i%DEPTH);
            for(String row:rows)out.println(row);
            out.flush();
            require(rows.size()>40 && !out.checkError(),"short read");
            System.out.println("PROFILE_FRAMES "+index+" "+modes[mode]+" count="+rows.size());
            next(mc);
        }
        return done;
    }
    void read(int i){
        if(dt[i]<=0)return;
        long start=GL33.glGetQueryObjectui64(begin[i],GL15.GL_QUERY_RESULT);
        long span=GL33.glGetQueryObjectui64(end[i],GL15.GL_QUERY_RESULT)-start;
        require(span>0,"invalid timestamp");
        rows.add((1+index/modes.length)+","+modes[mode]+","+time[i]+","+dt[i]+","+cpu[i]+","+span);
    }
    @SubscribeEvent public void frame(TickEvent.RenderTickEvent tick){
        if(done||b.error!=null)return;
        try{
            int i=n%DEPTH;
            if(tick.phase==TickEvent.Phase.START){
                long timeNs=System.nanoTime();
                if(timeNs>=stop)return;
                if(n>=DEPTH)read(i);
                dt[i]=last>=steady?timeNs-last:0;
                time[i]=System.currentTimeMillis(); last=timeNs;
                nowStart=System.nanoTime();
                GL33.glQueryCounter(begin[i],GL33.GL_TIMESTAMP);
                started=true;
            }else if(started){
                GL33.glQueryCounter(end[i],GL33.GL_TIMESTAMP);
                cpu[i]=System.nanoTime()-nowStart;
                started=false;n++;
                // A scan at ClientTick.END recreates all boxes. Only inspect them after RenderWorldLast.
                if(!checked && nowStart>=steady-2000000000L){
                    check(Minecraft.getMinecraft());
                    checked=true;
                }
            }
        }catch(Throwable ex){b.error=ex;}
    }
}
