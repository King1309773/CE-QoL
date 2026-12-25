package smoke;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import dev.rlcraftceaddons.ceqol.client.tools.*;
import static smoke.HighlightBench.*;

/** Runs only inside the generated test world. No item or lock data is read from a live account. */
final class ImportantDropBench {
    interface Work {void run()throws Exception;}
    static void time(String name,int n,Work work)throws Exception {
        long[] ns=new long[n];
        for(int j=-40;j<n;j++){
            long start=System.nanoTime();work.run();
            if(j>=0)ns[j]=System.nanoTime()-start;
        }
        Arrays.sort(ns);System.out.println("PERF14 "+name+" p50="+ns[n/2]+" p95="+ns[n*95/100]);
    }
    static void run(HighlightBench state, Minecraft mc)throws Exception{
        Object mobs=state.mobs,chests=state.chests,settings=state.settings,options=state.options;
        TickEvent.ClientTickEvent tick=new TickEvent.ClientTickEvent(TickEvent.Phase.END);
        MobHighlights mh=(MobHighlights)mobs;
        ContainerHighlights ch=(ContainerHighlights)chests;
        java.lang.reflect.Field scan=ScanBench.field(ContainerHighlights.class,"scanTicks");
        java.lang.reflect.Field counter=ScanBench.field(MobHighlights.class,"tick");
        set(settings,"containers",true);
        set(settings,"range",64);
        ch.tick(tick);
        time("chests",260,()->{scan.setInt(chests,0);ch.tick(tick);});
        time("mobs",260,()->{counter.setInt(mobs,100);mh.onTick(tick);});
        System.out.println("PERF14 counts="+count(chests,"boxes")+" mobs="+count(mobs,"marks")+" tiles="+mc.world.loadedTileEntityList.size());
        net.minecraftforge.client.event.RenderWorldLastEvent render=new net.minecraftforge.client.event.RenderWorldLastEvent(mc.renderGlobal,0.5f);
        time("submitSync",100,()->{mh.render(render);ch.render(render);org.lwjgl.opengl.GL11.glFinish();});
        GuiScreen home=new dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen(null);
        home.setWorldAndResolution(mc,512,320);
        time("homeSync",100,()->{home.drawScreen(0,0,0);org.lwjgl.opengl.GL11.glFinish();});
        Object drops=get(settings,"drops");
        ((Set)get(drops,"flags")).addAll(Arrays.asList(Class.forName("dev.rlcraftceaddons.ceqol.client.tools.DropOptions$Flag").getEnumConstants()));
        ((Set)get(settings,"locks")).addAll(Arrays.asList(Class.forName("dev.rlcraftceaddons.ceqol.client.tools.ToolSettings$Lock").getEnumConstants()));
        Class<?> locks=Class.forName("dev.rlcraftceaddons.ceqol.client.tools.ItemLocks");
        locks.getMethod("tick",TickEvent.ClientTickEvent.class).invoke(ScanBench.listener(locks),
                new TickEvent.ClientTickEvent(TickEvent.Phase.START));
        Object book=get(locks,"book");
        java.lang.reflect.Method toggle=book.getClass().getDeclaredMethod("toggle",String.class,int.class,NBTTagCompound.class);
        toggle.setAccessible(true);
        toggle.invoke(book,"minecraft:apple",0,null);
        ItemStack tool=new ItemStack(Items.IRON_PICKAXE);
        NBTTagCompound tag=new NBTTagCompound(),quality=new NBTTagCompound();
        quality.setString("Name","quality.legendary.name");tag.setTag("Quality",quality);tool.setTagCompound(tag);
        ItemStack[] samples={new ItemStack(Items.DIAMOND,3),tool,
            net.minecraft.item.ItemEnchantedBook.getEnchantedItemStack(new net.minecraft.enchantment.EnchantmentData(net.minecraft.init.Enchantments.MENDING,1)),
            new ItemStack(Items.APPLE),new ItemStack(Items.STICK),new ItemStack(Items.NETHER_STAR),
            net.minecraft.item.ItemEnchantedBook.getEnchantedItemStack(new net.minecraft.enchantment.EnchantmentData(net.minecraft.init.Enchantments.POWER,1))};
        set(mobs,"options",null);
        for(int i=0;i<207;i++){
            ItemStack stack=i<7?samples[i]:new ItemStack(i%3==0?Items.DIAMOND:Items.STICK);
            net.minecraft.entity.item.EntityItem drop=new net.minecraft.entity.item.EntityItem(mc.world,34.5+(i==5?40:i==3?28:i%12),146,43+i%9,stack);
            mc.world.addEntityToWorld(-25000-i,drop);
            if(i==6){
                counter.setInt(mobs,100);mh.onTick(tick);
                Set<Integer> found=new TreeSet<>();
                for(Object m:(List<?>)get(mobs,"marks")){
                    net.minecraft.entity.Entity entity=(net.minecraft.entity.Entity)get(m,"mob");
                    if(entity instanceof net.minecraft.entity.item.EntityItem){
                        int sample=-25000-entity.getEntityId();
                        found.add(sample);require(MobGlow.visible(entity),"glow");
                        require(((Integer)get(m,"priority")<0)==(sample==3),"lock priority");
                    }
                }
                System.out.println("PERF14 matches="+found);
                require(found.equals(new TreeSet<>(Arrays.asList(0,1,2,3))),"wrong item matches");
            }
        }
        time("items",260,()->{counter.setInt(mobs,100);mh.onTick(tick);});
        int n=0;boolean locked=false;
        for(Object m:(List<?>)get(mobs,"marks")) if(get(m,"mob") instanceof net.minecraft.entity.item.EntityItem){
            n++;locked|=(Integer)get(m,"priority")<0;
        }
        System.out.println("PERF14 drops="+n+" glow="+count(MobGlow.class,"items")+" locked="+locked);
        require(n==24 && count(MobGlow.class,"items")==6 && locked,"item limits");
        time("mixedSync",100,()->{mh.render(render);ch.render(render);org.lwjgl.opengl.GL11.glFinish();});
        GuiScreen old=mc.currentScreen;
        GuiScreen page=(GuiScreen)Class.forName("dev.rlcraftceaddons.ceqol.client.tools.DropScreen")
                .getConstructor(GuiScreen.class).newInstance((Object)null);
        mc.currentScreen=page;page.setWorldAndResolution(mc,512,320);
        DropsSmoke.shortcutShot(mc,"drops",0,0);mc.currentScreen=old;
        for(String key:new String[]{"champion","blight","rare"})set(options,key,false);
        set(mobs,"options",null);counter.setInt(mobs,100);mh.onTick(tick);
        require(count(mobs,"marks")==24,"drop only");
        Set flags=(Set)get(drops,"flags");
        Set snapshot=new HashSet(flags);
        flags.removeIf(f->!"ENABLED".equals(f.toString()) && !"GLOW".equals(f.toString()));
        set(mobs,"options",null);counter.setInt(mobs,100);mh.onTick(tick);
        require(count(mobs,"marks")==0 && count(MobGlow.class,"items")==6,"glow only");
        flags.clear();
        set(mobs,"options",null);counter.setInt(mobs,100);mh.onTick(tick);
        require(count(MobGlow.class,"items")==0,"disable drops");
        flags.addAll(snapshot);
        for(String key:new String[]{"champion","blight","rare"})set(options,key,true);
        set(mobs,"options",null);
        System.out.println("PERF14 isolated switches passed, warnings="+ToolSettings.class.getMethod("dropWarnings").invoke(null));
        for(int i=0;i<207;i++)mc.world.removeEntityFromWorld(-25000-i);
        counter.setInt(mobs,100);mh.onTick(tick);
        require(count(MobGlow.class,"items")==0,"pickup cleanup");
    }
}
