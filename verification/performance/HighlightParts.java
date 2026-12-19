package smoke;

import static smoke.HighlightBench.*;
import java.util.*;
import java.lang.reflect.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityPig;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.GL11;

/** Only used by the disposable comparison JVM. */
public final class HighlightParts {
    static void run(HighlightBench b,Minecraft mc)throws Exception{
        List<Entity> original=new ArrayList<>(mc.world.loadedEntityList);
        try{
            cases(b,mc,"actual");
            Random r=new Random(162);
            for(int i=0;i<416;i++){
                EntityPig e=new EntityPig(mc.world);
                e.setPosition(34+r.nextInt(55)-27,146,40+r.nextInt(55)-27);
                mc.world.loadedEntityList.add(e);
            }
            Collections.shuffle(mc.world.loadedEntityList,r);
            cases(b,mc,"stress");
        }finally{
            mc.world.loadedEntityList.clear();mc.world.loadedEntityList.addAll(original);
        }
        GuiScreen home=new dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen(null);
        mc.displayGuiScreen(home);DropsSmoke.click(home,DropsSmoke.button(home,33));
        GuiScreen page=mc.currentScreen;
        DropsSmoke.shortcutShot(mc,"category-profile",0,0);
        Constructor<?> create=Class.forName(ScanBench.CLIENT+"ProfileCategoryScreen").getDeclaredConstructors()[0];
        create.setAccessible(true);
        GuiScreen probe=(GuiScreen)create.newInstance(home,get(page,"category"),null);
        probe.setWorldAndResolution(mc,page.width,page.height);
        System.out.println("PROFILE_MENU rows="+count(probe,"rowTitles"));
        Constructor<?> prior=Class.forName(ScanBench.CLIENT+"PreviousMenu").getDeclaredConstructors()[0];
        prior.setAccessible(true);
        GuiScreen previous=(GuiScreen)prior.newInstance(home,get(page,"category"),null);
        previous.setWorldAndResolution(mc,page.width,page.height);
        for(int i=0;i<200;i++){probe.drawScreen(0,0,0);previous.drawScreen(0,0,0);GL11.glFinish();}
        String[] modes={"full","noButtons","noRowText","base","previous"};
        for(int i=0;i<6;i++)for(int j=0;j<5;j++){
            int k=(i+(i%2==0?j:4-j))%5;
            if(k==4){
                ScanBench.measure("menu_previous",120,()->{previous.drawScreen(0,0,0);GL11.glFinish();});
                continue;
            }
            set(probe,"skipRows",(k&2)!=0);set(probe,"skipButtons",(k&1)!=0);
            ScanBench.measure("menu_"+modes[k],120,()->{probe.drawScreen(0,0,0);GL11.glFinish();});
        }
        set(probe,"skipRows",false);set(probe,"skipButtons",false);
        for(int i=0;i<12;i++)for(int j=0;j<2;j++){
            boolean old=(i+j)%2==0;
            GuiScreen target=old?previous:probe;
            ScanBench.measure(old?"paired_previous":"paired_full",300,()->{target.drawScreen(0,0,0);GL11.glFinish();});
        }
        System.out.println("PROFILE_PARTS_PASS");
    }
    static void cases(HighlightBench b,Minecraft mc,String name)throws Exception{
        set(b.options,"glowLimit",12);set(b.options,"glowRange",256);
        Object[] variants={b.mobs,Class.forName(ScanBench.CLIENT+"tools.PreviousMobs").newInstance(),
            Class.forName(ScanBench.CLIENT+"tools.SortedMobs").newInstance()};
        Runnable[] tasks=new Runnable[3];
        String[] labels={"stock","previous","sorted"};
        List<Integer> first=new ArrayList<>();
        Map<Integer,Integer> targets=new HashMap<>();
        int purple=0;
        for(int v=0;v<variants.length;v++){
            tasks[v]=ScanBench.baseline(variants[v],"onTick",5,new TickEvent.ClientTickEvent(TickEvent.Phase.END));
            tasks[v].run();
            List<Integer> nearest=new ArrayList<>();
            Map<Integer,Integer> hits=new HashMap<>();
            int count=0;
            for(Object mark:(List<?>)get(variants[v],"marks")){
                int id=((Entity)get(mark,"mob")).getEntityId();
                if(v!=0 && nearest.size()<12)nearest.add(id);
                require(hits.put(id,(Integer)get(mark,"color"))==null,"duplicate");
                if((boolean)get(mark,"blight"))count++;
            }
            // Label ordering is now camera dependent. Check the separate nearest-glow path.
            if(v==0)for(Object mark:(List<?>)get(get(b.mobs,"closest"),"items"))
                nearest.add(((Entity)get(mark,"mob")).getEntityId());
            if(v==0){first=nearest;targets=hits;purple=count;}
            require(hits.equals(targets)&&nearest.equals(first)&&count==purple,"selection mismatch "+labels[v]);
        }
        System.out.println("PROFILE_SCANS "+name+" marks="+targets.size()+" purple="+purple+" nearest="+first);
        require(targets.size()>=("actual".equals(name)?96:512)&&purple>=2,"marker coverage");
        for(int i=0;i<5000;i++)for(Runnable task:tasks)task.run();
        for(int i=0;i<6;i++)for(int j=0;j<3;j++){
            int k=(i+(i%2==0?j:2-j))%3;
            ScanBench.measure(name+"_"+labels[k],500,tasks[k]);
        }
    }
}
