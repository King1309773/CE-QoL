package smoke;

import java.util.*;
import java.lang.reflect.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.tileentity.*;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import dev.rlcraftceaddons.ceqol.client.tools.*;
import dev.rlcraftceaddons.ceqol.config.Feature;
import org.lwjgl.opengl.GL11;

/** Dedicated disposable client only. Time complete scan periods on the Minecraft thread. */
final class ScanBench {
    static Field field(Class<?> c,String key) throws Exception {
        Field f=c.getDeclaredField(key); f.setAccessible(true); return f;
    }
    static <T> T listener(Class<T> type)throws Exception {
        for(Object o:((Map<?,?>)field(MinecraftForge.EVENT_BUS.getClass(),"listeners").get(MinecraftForge.EVENT_BUS)).keySet())
            if(type.isInstance(o))return type.cast(o);
        throw new AssertionError(type);
    }
    static void measure(String name,int repeats,Runnable task) {
        long[] ns=new long[repeats];
        for(int i=-repeats/2;i<repeats;i++){
            long start=System.nanoTime();
            task.run();
            if(i>=0)ns[i]=System.nanoTime()-start;
        }
        Arrays.sort(ns);
        System.out.println("SCAN_US "+name+" median="+ns[repeats/2]/1000.0+" p95="+ns[repeats*95/100]/1000.0);
    }
    static void pair(String name,int count,Runnable before,Runnable after) {
        // Do not count the JVM's initial compilation of just one of the two implementations.
        int warmup=count==500 ? 8000 : 200;
        for(int i=0;i<warmup;i++){before.run();after.run();}
        System.out.println("SCAN_WARMUP "+name+" "+warmup);
        for(int round=0;round<6;round++){
            if(round%2==0)measure("old_"+name,count,before);
            measure("new_"+name,count,after);
            if(round%2!=0)measure("old_"+name,count,before);
        }
    }
    static final String CLIENT="dev.rlcraftceaddons.ceqol.client.";
    static Runnable baseline(Object listener,String method,int interval,TickEvent.ClientTickEvent end)throws Exception {
        Method fn=listener.getClass().getMethod(method,TickEvent.ClientTickEvent.class);
        return ()->{
            try {for(int i=0;i<interval;i++)fn.invoke(listener,end);}
            catch(Exception failure){throw new AssertionError(failure);}
        };
    }
    static void run(Minecraft mc)throws Exception{
        MobHighlights mobs=listener(MobHighlights.class);
        ContainerHighlights chests=listener(ContainerHighlights.class);
        SpawnerAlerts spawners=listener(SpawnerAlerts.class);
        TickEvent.ClientTickEvent end=new TickEvent.ClientTickEvent(TickEvent.Phase.END);
        ToolSettings original=(ToolSettings)field(ToolSettings.class,"live").get(null);
        Method copy=ToolSettings.class.getDeclaredMethod("copy");copy.setAccessible(true);
        ToolSettings opt=(ToolSettings)copy.invoke(original);
        Object flags=field(ToolSettings.class,"mobs").get(opt);
        field(flags.getClass(),"notify").set(flags,false);
        ((Set<String>)field(flags.getClass(),"extra").get(flags)).add("minecraft:zombie");
        field(ToolSettings.class,"containers").set(opt,true);
        List<Entity> added=new ArrayList<>();
        List<TileEntity> tiles=new ArrayList<>();
        for(int i=0;i<512;i++){
            Entity e=i%8==0?new EntityZombie(mc.world):new net.minecraft.entity.passive.EntityPig(mc.world);
            e.setPosition(19+i%32,128,32+i/32);
            added.add(e);
        }
        for(int i=0;i<1024;i++){
            TileEntity te;
            if(i%16==0){
                TileEntityMobSpawner s=new TileEntityMobSpawner();
                s.getSpawnerBaseLogic().setEntityId(new ResourceLocation("minecraft:wither"));
                te=s;
            }else if(i%4==1)te=new TileEntityChest(){ public net.minecraft.block.Block getBlockType(){return net.minecraft.init.Blocks.CHEST;} };
            else te=new TileEntityFurnace(){ public net.minecraft.block.Block getBlockType(){return net.minecraft.init.Blocks.FURNACE;} };
            te.setWorld(mc.world);te.setPos(new BlockPos(19+i%32,128,24+i/32));tiles.add(te);
        }
        Feature[] warnings={Feature.WARN_WITHER,Feature.WARN_ELDER,Feature.WARN_GORGON};
        for(Feature f:warnings)if(!f.enabled())throw new AssertionError("disabled "+f);
        List<Entity> originalEntities=new ArrayList<>(mc.world.loadedEntityList);
        List<TileEntity> originalTiles=new ArrayList<>(mc.world.loadedTileEntityList);
        try{
            mc.world.loadedEntityList.addAll(added);mc.world.loadedTileEntityList.addAll(tiles);
            field(ToolSettings.class,"live").set(null,opt);
            Runnable m=()->{for(int j=0;j<5;j++)mobs.onTick(end);};
            Runnable c=()->{for(int j=0;j<10;j++)chests.tick(end);};
            Runnable s=()->{for(int j=0;j<20;j++)spawners.tick(end);};
            m.run();c.run();s.run();
            int marks=((Collection<?>)field(MobHighlights.class,"marks").get(mobs)).size();
            int boxes=((Collection<?>)field(ContainerHighlights.class,"boxes").get(chests)).size();
            int seen=((Map<?,?>)field(SpawnerAlerts.class,"visible").get(spawners)).size();
            System.out.println("SCAN_COUNTS marks="+marks+" chests="+boxes+" spawners="+seen);
            if(marks<64||boxes<256||seen<64)throw new AssertionError("missing scan work");
            if(Boolean.getBoolean("drops.compareScans")){
                Object old=Class.forName(CLIENT+"tools.BaselineMobHighlights").newInstance();
                Object oldSpawner=Class.forName(CLIENT+"tools.BaselineSpawnerAlerts").newInstance();
                Runnable oldM=baseline(old,"onTick",5,end),oldS=baseline(oldSpawner,"tick",20,end);
                Runnable newM=baseline(mobs,"onTick",5,end),newS=baseline(spawners,"tick",20,end);
                oldM.run();oldS.run();
                if(((List<?>)field(old.getClass(),"marks").get(old)).size()!=marks ||
                        ((Map<?,?>)field(oldSpawner.getClass(),"visible").get(oldSpawner)).size()!=seen)
                    throw new AssertionError("Different workload");
                pair("mobs",500,oldM,newM);
                pair("spawners",500,oldS,newS);
            }
            for(int round=0;round<5;round++){
                measure("mobs",400,m);measure("containers",400,c);measure("spawners",400,s);
            }
            // Exercise both scan buffers before disabling, including a disappearance and reappearance.
            Field visible=field(SpawnerAlerts.class,"visible"), previous=field(SpawnerAlerts.class,"previous");
            TileEntity sample=tiles.get(0);
            BlockPos position=sample.getPos();
            if (!mc.world.loadedTileEntityList.remove(sample)) throw new AssertionError("missing test spawner");
            s.run();
            if (((Map<?,?>)visible.get(spawners)).containsKey(position) ||
                    !((Map<?,?>)previous.get(spawners)).containsKey(position)) throw new AssertionError("stale spawner");
            mc.world.loadedTileEntityList.add(sample);
            s.run();
            if (!((Map<?,?>)visible.get(spawners)).containsKey(position) ||
                    ((Map<?,?>)previous.get(spawners)).containsKey(position)) throw new AssertionError("lost spawner");
            System.out.println("SCAN_SPAWNER_REFRESH_PASS");
            field(ToolSettings.class,"live").set(null,new ToolSettings());
            for(Feature f:warnings)field(Feature.class,"enabled").set(f,false);
            Runnable idle=()->{for(int k=0;k<100;k++){mobs.onTick(end);chests.tick(end);spawners.tick(end);}};
            measure("disabled100",500,idle);
            for(Object[] pair:new Object[][]{{mobs,"marks"},{chests,"boxes"},{spawners,"visible"},{spawners,"previous"}}){
                Object v=field(pair[0].getClass(),pair[1].toString()).get(pair[0]);
                if(v instanceof Map?!((Map<?,?>)v).isEmpty():!((Collection<?>)v).isEmpty())throw new AssertionError("not idle");
            }
        }finally{
            mc.world.loadedEntityList.clear();mc.world.loadedEntityList.addAll(originalEntities);
            mc.world.loadedTileEntityList.clear();mc.world.loadedTileEntityList.addAll(originalTiles);
            field(ToolSettings.class,"live").set(null,original);
            for(Feature f:warnings)field(Feature.class,"enabled").set(f,true);
        }
        GuiScreen home=new dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen(null);
        mc.displayGuiScreen(home);DropsSmoke.click(home,DropsSmoke.button(home,33));
        GuiScreen page=mc.currentScreen;
        DropsSmoke.shortcutShot(mc,"scan-explore",0,0);
        if(Boolean.getBoolean("drops.compareScans")){
            Constructor<?> create=Class.forName(CLIENT+"BaselineCategoryScreen").getDeclaredConstructors()[0];
            create.setAccessible(true);
            GuiScreen old=(GuiScreen)create.newInstance(home,field(page.getClass(),"category").get(page),null);
            old.setWorldAndResolution(mc,page.width,page.height);
            pair("category",100,()->{old.drawScreen(0,0,0);GL11.glFinish();},
                    ()->{page.drawScreen(0,0,0);GL11.glFinish();});
        }
        for(int i=0;i<5;i++)measure("category",80,()->{page.drawScreen(0,0,0);GL11.glFinish();});
        System.out.println("SCAN_BENCH_PASS");
    }
}
