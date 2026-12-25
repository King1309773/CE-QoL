package smoke;

import java.util.*;
import java.lang.ref.WeakReference;
import java.lang.management.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.init.Blocks;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.*;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.util.ITeleporter;
import dev.rlcraftceaddons.ceqol.client.tools.*;

/** Isolated client only. Keep no strong references to old worlds or their entities. */
public final class HighlightBench {
    static Object get(Object o,String k)throws Exception{
        return ScanBench.field(o instanceof Class?(Class<?>)o:o.getClass(),k).get(o instanceof Class?null:o);
    }
    static void set(Object o,String k,Object v)throws Exception{ ScanBench.field(o.getClass(),k).set(o,v); }
    static int count(Object o,String key)throws Exception{
        Object v=get(o,key);return v instanceof Map?((Map<?,?>)v).size():((Collection<?>)v).size();
    }
    static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static final String PROFILE=System.getProperty("drops.profile");
    static final boolean DROPS="drops".equals(PROFILE);
    static final boolean FOCUS="focus".equals(PROFILE);
    static final boolean CONTROL="control".equals(PROFILE) || "soak-control".equals(PROFILE);
    static final boolean SOAK="soak".equals(PROFILE) || "soak-control".equals(PROFILE);
    static final boolean MEMORY=SOAK||CONTROL||"memory".equals(System.getProperty("drops.profile"));
    final String folder="ceqol-profile-"+System.currentTimeMillis();
    final long origin=System.nanoTime();
    final List<WeakReference<World>> old=new ArrayList<>();
    Object mobs,chests,spawners,settings,options;
    int ticks,phase,session,swap,dimension;
    long since;
    volatile Throwable error;
    volatile boolean ready;
    HighlightFrames frames;
    static long now(){return System.nanoTime()/1000000;}
    void phase(int p){phase=p;since=now();}
    void launch(Minecraft mc){
        WorldSettings ws=new WorldSettings(6953L,GameType.CREATIVE,false,false,WorldType.FLAT);
        ws.setGeneratorOptions("3;minecraft:bedrock;1;");
        swap=dimension=0; session++; ready=false;
        phase(1);
        mc.launchIntegratedServer(folder,"CE QoL profile",ws);
    }
    void populate(EntityPlayerMP player) throws Exception {
        WorldServer w=player.getServerWorld();
        w.getGameRules().setOrCreateGameRule("doMobSpawning","false");
        w.getGameRules().setOrCreateGameRule("doDaylightCycle","false");
        w.setWorldTime(6000);
        int rows=MEMORY?2:6;
        for(int x=32;x<62;x++) for(int z=24;z<57;z++)
            w.setBlockState(new BlockPos(x,145,z),Blocks.STONE.getDefaultState(),3);
        player.setPositionAndUpdate(34.5,146,40.5);
        for(int r=0;r<rows;r++)for(int col=0;col<16;col++){
            BlockPos pos=new BlockPos(46+r*2,146,25+col*2);
            w.setBlockState(pos,Blocks.CHEST.getDefaultState(),3);
        }
        if(MEMORY || FOCUS) for(int i=0;i<(FOCUS?2:1);i++){
            BlockPos pos=new BlockPos(42+2*i,146,26);
            w.setBlockState(pos,Blocks.MOB_SPAWNER.getDefaultState(),3);
            ((net.minecraft.tileentity.TileEntityMobSpawner)w.getTileEntity(pos)).getSpawnerBaseLogic()
                .setEntityId(new net.minecraft.util.ResourceLocation("minecraft:wither"));
            w.notifyBlockUpdate(pos,w.getBlockState(pos),w.getBlockState(pos),3);
        }
        if(w.getEntities(net.minecraft.entity.passive.EntityPig.class,e->e.posY>=145).isEmpty()){
            if(FOCUS)for(int i=0;i<16;i++){
                EntityPig behind=new EntityPig(w);
                behind.setNoAI(true);behind.setSilent(true);behind.enablePersistence();
                behind.setLocationAndAngles(28,146,33.0+i,90,0);
                require(w.spawnEntity(behind),"cannot spawn behind");
            }
            for(int r=0;r<rows;r++)for(int col=0;col<16;col++){
                EntityPig pig=new EntityPig(w);
                pig.setNoAI(true);pig.setSilent(true);pig.enablePersistence();pig.setEntityInvulnerable(true);
                pig.setLocationAndAngles(45.5+r*2,146,29.25+col*1.5,90,0);
                require(w.spawnEntity(pig),"cannot spawn pig");
                if("parts".equals(System.getProperty("drops.profile")) && col==3 && r<2){
                    Class<?> api=Class.forName("net.silentchaos512.scalinghealth.event.BlightHandler");
                    for(String method:new String[]{"markBlight","spawnBlightFire"})
                        api.getMethod(method,net.minecraft.entity.EntityLivingBase.class).invoke(null,pig);
                }
            }
        }
    }
    void schedule(Minecraft mc,boolean travel){
        final MinecraftServer srv=mc.getIntegratedServer();
        final UUID uuid=mc.player.getUniqueID();
        final int dest=dimension;
        ready=false;
        srv.addScheduledTask(()->{
            try {
                EntityPlayerMP p=srv.getPlayerList().getPlayerByUUID(uuid);
                if(travel) srv.getPlayerList().transferPlayerToDimension(p,dest,
                    (ITeleporter)(world,entity,yaw)->entity.setLocationAndAngles(34.5,146,40.5,-90,3));
                populate(p);
                ready=true;
            }catch(Throwable ex){error=ex;}
        });
        phase(2);
    }
    static long gcCount(){long n=0;for(GarbageCollectorMXBean b:ManagementFactory.getGarbageCollectorMXBeans())n+=b.getCollectionCount();return n;}
    static long used(){return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed()/1048576;}
    void measure(Minecraft mc,boolean menu)throws Exception{
        long before=used(),gc=gcCount();
        System.gc();System.gc();
        long heap=used(),live=old.stream().filter(ref->ref.get()!=null).count();
        long direct=0;
        for(BufferPoolMXBean b:ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class))
            if("direct".equals(b.getName()))direct=b.getMemoryUsed()/1048576;
        int marks=count(mobs,"marks"),boxes=count(chests,"boxes"),sp=count(spawners,"visible");
        int glow=count(Class.forName("dev.rlcraftceaddons.ceqol.client.tools.MobGlow"),"targets");
        int seen=count(get(mobs,"sightings"),"seen");
        int prefix=0,allowed=0;
        if(SOAK){
            prefix=count(get(mobs,"closest"),"items");
            allowed=count(Class.forName("dev.rlcraftceaddons.ceqol.client.tools.MobGlow"),"allowed");
            require(prefix==(menu||CONTROL?0:12) && allowed==(menu||CONTROL?0:12),"bad sorted or glow prefix "+prefix+" "+allowed);
        }
        int stale=0;
        for(Object handler:new Object[]{mobs,chests,spawners})
            if(get(handler,"world")!=((CONTROL && handler!=chests)?null:mc.world))stale++;
        System.out.println(String.format(Locale.ROOT,"PROFILE_MEM sec=%d session=%d swap=%d dim=%s before=%d heap=%d direct=%d gc=%d old=%d alive=%d marks=%d boxes=%d glow=%d seen=%d spawners=%d stale=%d prefix=%d allowed=%d",
            (System.nanoTime()-origin)/1000000000,session,swap,menu?"menu":dimension,before,heap,direct,gcCount()-gc,old.size(),live,marks,boxes,glow,seen,sp,stale,prefix,allowed));
        if (menu && SOAK) {
            StringJoiner retained=new StringJoiner(",");
            for(int i=0;i<old.size();i++) if(old.get(i).get()!=null) retained.add(Integer.toString(i+1));
            System.out.println("PROFILE_RETAINED session="+session+" worldIndices="+retained);
            if(session==1 || session==6 || session==12) {
                javax.management.MBeanServer server=ManagementFactory.getPlatformMBeanServer();
                String histogram=(String)server.invoke(new javax.management.ObjectName("com.sun.management:type=DiagnosticCommand"),
                        "gcClassHistogram",new Object[]{new String[0]},new String[]{"[Ljava.lang.String;"});
                java.nio.file.Files.write(java.nio.file.Paths.get("../histogram-"+session+".txt"),
                        histogram.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
        }
        require(stale==0,"handler world mismatch");
        if(menu||CONTROL)require(marks+boxes+glow+seen+sp+count(spawners,"previous")+count(spawners,"announced")+count(chests,"opened")==0,"retained highlight data");
        else require(marks>=32 && boxes>=32 && glow>=32,"not enough targets");
    }
    boolean tick(Minecraft mc)throws Exception{
        if(error!=null)throw new AssertionError(error);
        if(++ticks<12)return false;
        if(DROPS) require(mc.gameSettings.getSoundLevel(SoundCategory.MASTER)==0f
                && !org.lwjgl.input.Mouse.isGrabbed(),"audio or grab");
        if(phase==0){
            if(mc.currentScreen==null)return false;
            require(mc.gameSettings.getSoundLevel(SoundCategory.MASTER)==0f,"audio");
            mc.gameSettings.pauseOnLostFocus=false;mc.gameSettings.hideGUI=false;mc.gameSettings.thirdPersonView=0;
            mobs=ScanBench.listener(MobHighlights.class); chests=ScanBench.listener(ContainerHighlights.class);
            spawners=ScanBench.listener(SpawnerAlerts.class);
            settings=get(ToolSettings.class,"live");options=get(settings,"mobs");
            ((Set<String>)get(options,"extra")).add("minecraft:pig");
            for(String k:new String[]{"champion","blight","rare","labels","glow","boxes"})set(options,k,!CONTROL);
            if(SOAK||DROPS){set(options,"glowLimit",12);set(options,"glowRange",32);}
            set(options,"notify",MEMORY);set(settings,"containers",!CONTROL);
            System.out.println("PROFILE_BEGIN soak="+SOAK+" memory="+MEMORY+" control="+CONTROL+" size="+mc.displayWidth+"x"+mc.displayHeight+" distance="+mc.gameSettings.renderDistanceChunks+" fps="+mc.gameSettings.limitFramerate);
            launch(mc);return false;
        }
        if(phase==4){
            if(now()-since<7000)return false;
            require(mc.world==null,"world still active");
            if(FOCUS){
                Class<?> glow=Class.forName("dev.rlcraftceaddons.ceqol.client.tools.MobGlow");
                require(get(mobs,"world")==null && get(spawners,"world")==null,"old world");
                require(count(mobs,"marks")+count(mobs,"candidates")+count(get(mobs,"closest"),"items")
                        +count(glow,"allowed")+count(glow,"targets")==0,"retained label or glow");
                for(String key:new String[]{"pins","previous","visible","announced","boxes"})
                    require(count(spawners,key)==0,"retained spawner "+key);
                System.out.println("PROFILE_FOCUS_PASS cleared=true");
                return done();
            }
            if(DROPS) {
                require(count(mobs,"marks")==0 && count(MobGlow.class,"items")==0
                        && count(chests,"boxes")==0,"exit cleanup");
                System.out.println("PERF14 clean exit swaps="+swap);
                return done();
            }
            measure(mc,true);
            if(session==(SOAK?12:4))return done();
            launch(mc);return false;
        }
        if(mc.player!=null && mc.world!=null && mc.currentScreen!=null && mc.currentScreen.getClass().getSimpleName().equals("StarterBaubleChoiceScreen")){
            System.out.println("PROFILE_DISMISS "+mc.currentScreen.getClass().getName());
            mc.displayGuiScreen(null);
            if(phase==5)frames.restart();
            return false;
        }
        if(phase==5) return frames.tick(mc) && done();
        require(now()-since<110000,"phase timeout "+phase+" screen="+mc.currentScreen);
        if(mc.world==null || mc.player==null || mc.currentScreen!=null || mc.getIntegratedServer()==null)return false;
        if(phase==1){schedule(mc,false);return false;}
        if(!ready||mc.player.dimension!=dimension)return false;
        if(mc.player.getDistanceSq(34.5,146,40.5)>1){
            if(ticks%100==0)System.out.println("PROFILE_POSITION "+mc.player.getPosition());
            if(ticks%100==0)mc.getIntegratedServer().addScheduledTask(()->{
                EntityPlayerMP p=mc.getIntegratedServer().getPlayerList().getPlayerByUUID(mc.player.getUniqueID());
                if(p!=null)p.setPositionAndUpdate(34.5,146,40.5);
            });
            return false;
        }
        mc.player.rotationYaw=mc.player.prevRotationYaw=-90;
        mc.player.rotationPitch=mc.player.prevRotationPitch=3;
        if(phase==2){phase(3);return false;}
        if(now()-since<(DROPS?(swap==0?3600:2000):SOAK?30000:MEMORY?16000:7000))return false;
        if(FOCUS) return checkFocus(mc);
        if(!MEMORY && !DROPS){frames=new HighlightFrames(this,mc);phase(5);return false;}
        if(DROPS) {
            if(swap==0) ImportantDropBench.run(this,mc);
        } else measure(mc,false);
        old.add(new WeakReference<>(mc.world));
        if(swap==(DROPS?12:4)){
            phase(4);mc.world.sendQuittingDisconnectingPacket();mc.loadWorld(null);mc.displayGuiScreen(new GuiMainMenu());phase(4);
        }else{
            swap++;dimension=dimension==0?-1:0;schedule(mc,true);
        }
        return false;
    }
    int stage;
    boolean checkFocus(Minecraft mc)throws Exception{
        int labels=(Integer)get(mobs,"drawnLabels");
        int targets=count(mobs,"marks"),pins=count(spawners,"pins");
        Class<?> glow=Class.forName("dev.rlcraftceaddons.ceqol.client.tools.MobGlow");
        Map<?,?> styles=(Map<?,?>)get(options,"display");
        Object rare=styles.values().iterator().next();
        System.out.println("PROFILE_FOCUS stage="+stage+" labels="+labels+" targets="+targets+" pins="+pins+
                " allowed="+count(glow,"allowed"));
        require(targets==112 && count(spawners,"visible")==2,"unexpected targets");
        if(stage==0){
            require(labels>5 && labels<=12,"missing on-screen replacements");
            for(Object mark:(List<?>)get(get(mobs,"closest"),"items"))
                require(((net.minecraft.entity.Entity)get(mark,"mob")).posX<34,"nearest glowing mob not behind");
            require(count(glow,"allowed")==12 && pins>0,"missing marks");
            javax.imageio.ImageIO.write(net.minecraft.util.ScreenShotHelper.createScreenshot(mc.displayWidth,mc.displayHeight,mc.getFramebuffer()),
                    "png",new java.io.File("../captures","focus.png"));
            testPin(mc);
            set(rare,"glow",false);set(rare,"box",false);set(rare,"label",false);
        }else if(stage==1){
            require(labels==0 && count(glow,"allowed")==0,"disabled type still visible");
            for(Object mark:(List<?>)get(mobs,"marks"))require(get(mark,"box")==null,"disabled box");
            set(rare,"box",true);set(rare,"label",true);set(rare,"color",0xff5555);
            set(options,"avoidOverlap",false);
        }else{
            require(labels==12 && count(glow,"allowed")==0,"independent type settings");
            for(Object mark:(List<?>)get(mobs,"marks"))require((Integer)get(mark,"color")==0xff5555,"wrong color");
            mc.world.sendQuittingDisconnectingPacket();
            mc.loadWorld(null);
            mc.displayGuiScreen(new GuiMainMenu());
            phase(4);
            return false;
        }
        stage++;phase(3);return false;
    }
    void testPin(Minecraft mc)throws Exception {
        mc.displayGuiScreen(new net.minecraft.client.gui.GuiChat());
        try {
            Object pin=((Deque<?>)get(spawners,"pins")).getLast();
            Object hover=get(pin,"hover");
            boolean found=false;
            for(int y=25;y<mc.displayHeight/2 && !found;y+=3)
                for(int x=8;x<mc.displayWidth;x+=5) {
                    net.minecraft.util.text.ITextComponent part=mc.ingameGUI.getChatGUI().getChatComponent(x,y);
                    if(part!=null && part.getStyle().getHoverEvent()==hover){found=true;break;}
                }
            require(found,"link not hit-testable in chat");
            java.lang.reflect.Method click=spawners.getClass().getDeclaredMethod("pin",Minecraft.class,
                    net.minecraft.util.text.event.HoverEvent.class);
            click.setAccessible(true);
            net.minecraft.util.text.event.HoverEvent real=(net.minecraft.util.text.event.HoverEvent)hover;
            Object copy=new net.minecraft.util.text.event.HoverEvent(real.getAction(),real.getValue());
            require(!(Boolean)click.invoke(spawners,mc,copy),"foreign chat link accepted");
            require((Boolean)click.invoke(spawners,mc,hover),"pin click");
            BlockPos pos=(BlockPos)get(pin,"pos");
            require(pos.equals(new BlockPos(42,146,26)),"expected nearer spawner, got "+pos);
            java.lang.reflect.Method save=Class.forName("dev.rlcraftceaddons.ceqol.client.tools.QuickWaypoint")
                    .getDeclaredMethod("save",int.class,BlockPos.class,String.class);
            save.setAccessible(true);
            require("pointExists".equals(save.invoke(null,mc.player.dimension,pos,"duplicate")),"missing Xaero pin");
            System.out.println("PROFILE_PIN_PASS "+pos);
        } finally { mc.displayGuiScreen(null); }
    }

    boolean done(){System.out.println("DROPS_SMOKE_PROFILE_PASS memory="+MEMORY);return true;}
}
