package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;
import java.io.*;
import java.lang.reflect.*;
import java.lang.invoke.*;
import net.minecraft.init.*;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import static dev.rlcraftceaddons.ceqol.client.tools.DropOptions.Rule;

public class DropPerfBench {
    interface Work { void run()throws Throwable; }
    static volatile Object sink;
    static void measure(String name,int warm,int count, Work work)throws Throwable{
        long[] samples=new long[count];
        for(int i=-warm;i<count;i++){
            long start=System.nanoTime();
            work.run();
            if(i>=0) samples[i]=System.nanoTime()-start;
        }
        Arrays.sort(samples);
        System.out.println("PERF "+name+" n="+count+" p50="+samples[count/2]+" p95="+samples[count*95/100]);
    }
    static Field field(Class<?> c,String key)throws Exception{
        Field f=c.getDeclaredField(key);f.setAccessible(true);return f;
    }
    static MethodHandle method(Class<?> c,String name,Class<?>... types)throws Exception {
        Method m=c.getDeclaredMethod(name,types);m.setAccessible(true);return MethodHandles.lookup().unreflect(m);
    }
    public static void main(String[] args)throws Throwable {
        // Standalone JVM only. Never touch the installed pack or create a Minecraft window.
        File dir=java.nio.file.Files.createTempDirectory("ceqol-offline").toFile();
        field(FMLInjectionData.class,"minecraftHome").set(null,dir);
        Bootstrap.register();
        if(args.length>0 && args[0].equals("lifetime")) {
            lifetime();
            return;
        }
        List<ItemStack> variants=new ArrayList<>();
        for(int n=0;n<2400;n++)variants.add(new ItemStack(Items.APPLE).setStackDisplayName("测试果实"+n));
        DropShortcut.ingredients(()->variants);
        Set<String> ids=new LinkedHashSet<>(Arrays.asList("minecraft:diamond","minecraft:apple"));
        measure("index",8,40,()->{
            DropCatalog index=new DropCatalog(Rule.ITEMS,ids,id->id);
            DropCatalog.Matches result=index.search("ceshiguoshi2399",ids,false);
            while(index.loading()) index.advance(result);
            sink=result.hits;
            if(((List<?>)sink).size()!=1)throw new AssertionError("variants "+sink);
        });
        DropCatalog completed=new DropCatalog(Rule.ITEMS,ids,id->id);
        while(completed.loading())completed.advance();
        DropCatalogCache cache=new DropCatalogCache();
        cache.remember(completed,cache.version());
        measure("reuse",40,150,()->{
            DropCatalog open=cache.open(Rule.ITEMS,ids);
            if(open!=completed) throw new AssertionError();
            sink=open.find("ceshiguoshi2399",ids,false);
        });
        List<ItemStack> additions=new ArrayList<>();
        for(net.minecraft.item.Item item:net.minecraft.item.Item.REGISTRY) {
            String id=String.valueOf(item.getRegistryName());
            if(item!=Items.AIR && !id.equals("minecraft:diamond") && additions.size()<12) additions.add(new ItemStack(item));
        }
        measure("12adds",2,16,()->{
            File temp=java.nio.file.Files.createTempDirectory(dir.toPath(),"config").toFile();
            ToolSettings.load(temp);ToolSettings.live.copy().save();
            DropEdits batch=new DropEdits();
            for(ItemStack stack:additions) {
                batch.add(stack);
                if(batch.due())throw new AssertionError();
            }
            if(batch.flush()!=12) throw new AssertionError();
            if(ToolSettings.forBackup(temp).drops.rules.get(Rule.ITEMS).size()!=14)throw new AssertionError();
        });
        MobOptions opts=new MobOptions();opts.rare=true;opts.champion=true;
        MobHighlights h=new MobHighlights();
        field(MobHighlights.class,"options").set(h,opts);
        ((Set)field(MobHighlights.class,"rareIds").get(h)).add(new ResourceLocation("minecraft:pig"));
        List<?> marks=(List<?>)field(MobHighlights.class,"marks").get(h);
        EntityLiving[] animals=new EntityLiving[96];
        for(int i=0;i<animals.length;i++) animals[i]=new EntityPig(null);
        MethodHandle classify=method(MobHighlights.class,"classify",EntityLiving.class,double.class,boolean.class);
        measure("classify",2500,5000,()->{
            marks.clear(); MobGlow.reset(opts);
            for(int i=0;i<animals.length;i++)classify.invokeExact(h,animals[i],(double)i,false);
            if(marks.size()!=96)throw new AssertionError("marks "+marks.size());
        });
        AxisAlignedBB body=new AxisAlignedBB(1,2,3,4,5,6);
        AxisAlignedBB[] out=new AxisAlignedBB[96];
        measure("bounds",2000,5000,()->{
            for(int i=0;i<out.length;i++)out[i]=((MobHighlights.Mark)marks.get(i)).bounds(body,.04,0,0,0);
            sink=out;
        });
    }

    private static void lifetime() throws Exception {
        List<java.lang.ref.WeakReference<DropCatalog>> references=new ArrayList<>();
        DropCatalogCache cache=DropCatalogCache.INSTANCE;
        Set<String> ids=Collections.singleton("minecraft:diamond");
        List<ItemStack> examples=new ArrayList<>();
        for(int i=0;i<300;i++) examples.add(new ItemStack(Items.APPLE).setStackDisplayName("测试"+i));
        DropShortcut.ingredients(()->examples);
        for(int i=1;i<=600;i++) {
            references.add(session(cache,ids));
            if(i%100==0) {
                System.gc();
                Thread.sleep(100);
                long alive=references.stream().filter(ref->ref.get()!=null).count();
                long heap=Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory();
                System.out.println("LIFETIME cycles="+i+" heap="+heap+" oldCatalogs="+alive);
            }
        }
    }
    static java.lang.ref.WeakReference<DropCatalog> session(DropCatalogCache cache, Set<String> ids) {
        DropCatalog index=new DropCatalog(Rule.ITEMS,ids,id->id);
        int version=cache.version();
        DropCatalog.Matches matches=index.search("ceshi",ids,false);
        while(index.loading()) index.advance(matches);
        cache.remember(index,version);
        if(cache.open(Rule.ITEMS,ids)!=index || matches.hits.size()!=1)throw new AssertionError();
        for(int i=0;i<20;i++) index.find("测试"+i,ids,false);
        cache.invalidate();
        return new java.lang.ref.WeakReference<>(index);
    }
}
