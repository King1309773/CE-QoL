package smoke;

import java.io.File;
import java.lang.reflect.Field;
import java.util.*;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.*;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.*;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.*;
import net.minecraftforge.common.MinecraftForge;

/** Fresh integrated server. Only the server writes mob metadata, never the client. */
public final class MobHighlightsSmoke {
    private int ticks, sample;
    private int displayTick;
    private boolean displayMismatch;
    private final Set<Integer> drawn = new HashSet<>();

    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
    public void afterFrame(net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent event) {
        if (event.phase != net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END || ids == null) return;
        try {
            if (!(boolean)read(options,"boxes")) return;
            for (Object mark:(List<?>)read(listener,"marks")) {
                if(read(mark,"box")!=null) drawn.add(((Entity)read(mark,"mob")).getEntityId());
            }
        } catch (Exception error) { failure=error; }
    }
    private boolean launched, started;
    private volatile Throwable failure;
    private volatile int[] ids;
    private Object listener;
    private Object options;
    private static final String PREFIX = "dev.rlcraftceaddons.ceqol.client.tools.";

    private static Object read(Object obj, String name) throws Exception {
        Field f = (obj instanceof Class ? (Class<?>)obj : obj.getClass()).getDeclaredField(name);
        f.setAccessible(true);
        return f.get(obj instanceof Class ? null : obj);
    }
    private void option(String name, Object value) throws Exception {
        Field f = options.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(options,value);
    }
    private static void check(boolean pass,String text) { if (!pass) throw new AssertionError(text); }

    boolean tick(Minecraft mc) throws Exception {
        check(++ticks < 1200, "fixture timed out");
        if (failure != null) throw new AssertionError(failure);
        if (!launched) {
            if (ticks < 12 || mc.currentScreen == null) return false;
            check(mc.gameSettings.getSoundLevel(SoundCategory.MASTER)==0f,"not muted");
            mc.gameSettings.pauseOnLostFocus=false;
            mc.gameSettings.thirdPersonView=0;
            mc.gameSettings.hideGUI=false;
            for(Object o : ((Map<?,?>)read(MinecraftForge.EVENT_BUS,"listeners")).keySet())
                if(o.getClass().getName().equals(PREFIX+"MobHighlights"))listener=o;
            check(listener!=null,"listener missing");
            MinecraftForge.EVENT_BUS.register(this);
            options=read(read(Class.forName(PREFIX+"ToolSettings"),"live"),"mobs");
            option("champion",true); option("blight",true); option("rare",true);
            option("stars",3); option("range",20);
            Class<?> rare=Class.forName(PREFIX+"MobOptions$Rare");
            for(Object entry:rare.getEnumConstants()) {
                for(Object key:(List<?>)read(entry,"ids"))
                    System.out.println("MOB_REGISTRY "+key+" "+EntityList.isRegistered(new ResourceLocation(key.toString())));
            }
            WorldSettings ws=new WorldSettings(6953L,GameType.CREATIVE,false,false,WorldType.FLAT);
            ws.setGeneratorOptions("3;minecraft:bedrock;1;");
            launched=true;
            mc.launchIntegratedServer("ceqol-mobs-"+System.currentTimeMillis(),"CE QoL mobs",ws);
            return false;
        }
        if(sample>=135) {
            if(++sample<150)return false;
            check(mc.currentScreen!=null,"settings not opened");
            ImageIO.write(ScreenShotHelper.createScreenshot(mc.displayWidth,mc.displayHeight,mc.getFramebuffer()),
                    "png",new File(System.getProperty("drops.captures"),"mob-settings.png"));
            System.out.println("DROPS_SMOKE_MOBS_PASS golden=true tier=2/3/5 fire=true blight=true combined=true range=true");
            return true;
        }
        if(mc.world==null || mc.player==null || mc.currentScreen!=null || mc.getIntegratedServer()==null)return false;
        if(!started) {
            started=true;
            UUID player=mc.player.getUniqueID();
            mc.getIntegratedServer().addScheduledTask(()->{
                try { setup(mc.getIntegratedServer().getPlayerList().getPlayerByUUID(player)); }
                catch(Throwable ex){ failure=ex; }
            });
            return false;
        }
        if(ids==null || mc.player.getDistanceSq(34.5,128,40.5)>0.05)return false;
        mc.player.rotationYaw=mc.player.prevRotationYaw=-90;
        mc.player.rotationPitch=mc.player.prevRotationPitch=3;
        if (sample==79 && displayTick<=60) {
            if (displayTick%15==0) display(mc,displayTick/15);
            displayTick++;
            if (displayTick<=60) return false;
        }
        if(++sample==80 || sample==110 || sample==135) {
            Set<Integer> marked=new TreeSet<>();
            for(Object mark : (List<?>)read(listener,"marks")) {
                Entity mob=(Entity)read(mark,"mob");
                int idx=-1;
                for(int i=0;i<ids.length;i++) if(ids[i]==mob.getEntityId())idx=i;
                if(idx>=0) {
                    check(marked.add(idx),"duplicate "+idx);
                    System.out.println("MOB_MARK "+sample+" "+idx+" "+read(mark,"text")+" "+read(mark,"color"));
                    check(drawn.contains(mob.getEntityId()),"no frame rendered a box for "+idx);
                }
            }
            if(sample==80) {
                ImageIO.write(ScreenShotHelper.createScreenshot(mc.displayWidth,mc.displayHeight,mc.getFramebuffer()),
                        "png",new File(System.getProperty("drops.captures"),"mob-world.png"));
                check(marked.equals(new TreeSet<>(Arrays.asList(1,2,4,5))),"expected [1,2,4,5] got "+marked);
                option("stars",5); option("blight",false);
                drawn.clear();
            } else if(sample==110) {
                check(marked.equals(new TreeSet<>(Arrays.asList(2,4))),"raised cutoff "+marked);
                check(!displayMismatch,"unexpected render-pass glow, see MOB_DISPLAY");
                option("range",4);
            } else {
                check(marked.isEmpty(),"range "+marked);
                option("range",64); option("stars",3); option("blight",true);
                if (Boolean.getBoolean("drops.scanBench")) ScanBench.run(mc);
                mc.displayGuiScreen((GuiScreen)Class.forName(PREFIX+"ClientToolsScreen")
                        .getConstructor(GuiScreen.class,int.class).newInstance(null,7));
            }
        }
        return false;
    }

    private void display(Minecraft mc,int phase) throws Exception {
        String name=new String[]{"boxes","glow","both","neither","labels"}[phase];
        ImageIO.write(ScreenShotHelper.createScreenshot(mc.displayWidth,mc.displayHeight,mc.getFramebuffer()),
                "png",new File(System.getProperty("drops.captures"),"mob-"+name+".png"));
        java.lang.reflect.Method query=net.minecraftforge.fml.common.ObfuscationReflectionHelper.findMethod(
                net.minecraft.client.renderer.RenderGlobal.class,"func_184383_a",boolean.class,
                Entity.class,Entity.class,net.minecraft.client.renderer.culling.ICamera.class);
        boolean glow=phase==1 || phase==2;
        Class<?> renderLib=Class.forName("meldexun.renderlib.renderer.entity.EntityRenderer");
        Object renderer=renderLib.getConstructor().newInstance();
        java.lang.reflect.Method outline=renderLib.getDeclaredMethod("shouldRenderOutlines",Entity.class);
        outline.setAccessible(true);
        for(int idx:new int[]{0,1,2,4,5}) {
            Entity e=mc.world.getEntityByID(ids[idx]);
            boolean actual=(boolean)query.invoke(mc.renderGlobal,e,mc.player,null);
            boolean pack=(boolean)outline.invoke(renderer,e);
            System.out.println("MOB_DISPLAY "+name+" idx="+idx+" original="+e.isGlowing()+" render="+actual+" pack="+pack);
            if(actual!=(idx!=0 && glow) || actual!=pack) displayMismatch=true;
            if(idx==4 && phase==0){
                e.setGlowing(true);
                try { check((boolean)query.invoke(mc.renderGlobal,e,mc.player,null)
                        && (boolean)outline.invoke(renderer,e),"vanilla glow lost"); }
                finally { e.setGlowing(false); }
            }
        }
        option("boxes",phase==1 || phase==4);
        option("glow",phase==0 || phase==1);
        option("labels",phase!=2);
    }

    private void setup(EntityPlayerMP p) throws Exception {
        WorldServer w=p.getServerWorld();
        w.getGameRules().setOrCreateGameRule("doMobSpawning","false");
        for(int x=34;x<=46;x++) for(int z=32;z<=48;z++)
            w.setBlockState(new BlockPos(x,127,z),Blocks.STONE.getDefaultState(),3);
        p.setPositionAndUpdate(34.5,128,40.5);
        String root="c4.champions.common.";
        Class<?> caps=Class.forName(root+"capability.CapabilityChampionship");
        Class<?> api=Class.forName(root+"capability.IChampionship");
        Class<?> ranks=Class.forName(root+"rank.RankManager");
        Class<?> blight=Class.forName("net.silentchaos512.scalinghealth.event.BlightHandler");
        int[] test=new int[7];
        for(int i=0;i<test.length;i++){
            EntityLiving mob;
            if(i==4 || i==6) {
                mob=(EntityLiving)EntityList.createEntityByIDFromName(new ResourceLocation("defiledlands:book_wyrm"),w);
                mob.getClass().getMethod("setGolden",boolean.class).invoke(mob,i==4);
            } else {
                mob=new EntityZombie(w);
                mob.setItemStackToSlot(EntityEquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
                Object data=caps.getMethod("getChampionship",EntityLiving.class).invoke(null,mob);
                int tier=new int[]{2,3,5,0,0,0,0}[i];
                Object rank=ranks.getMethod(tier==0?"getEmptyRank":"getRankForTier",tier==0?new Class[0]:new Class[]{int.class})
                        .invoke(null,tier==0?new Object[0]:new Object[]{tier});
                api.getMethod("setRank",Class.forName(root+"rank.Rank")).invoke(data,rank);
                api.getMethod("setName",String.class).invoke(data,"Fixture");
                api.getMethod("setAffixes",Set.class).invoke(data,Collections.emptySet());
            }
            mob.setNoAI(true);
            mob.setSilent(true);
            mob.setLocationAndAngles(44.5,128,40.5+new int[]{-8,-2,2,0,-5,6,8}[i],90,0);
            if(i==3) mob.setFire(30);
            check(w.spawnEntity(mob),"spawn "+i);
            if(i==2 || i==5) {
                blight.getMethod("markBlight",EntityLivingBase.class).invoke(null,mob);
                blight.getMethod("spawnBlightFire",EntityLivingBase.class).invoke(null,mob);
            }
            test[i]=mob.getEntityId();
        }
        ids=test;
    }
}
