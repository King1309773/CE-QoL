package smoke;

import java.lang.reflect.*;
import java.util.*;
import com.mojang.authlib.GameProfile;
import com.raoulvdberge.refinedstorage.api.network.*;
import com.raoulvdberge.refinedstorage.api.network.grid.*;
import com.raoulvdberge.refinedstorage.api.storage.*;
import com.raoulvdberge.refinedstorage.api.storage.tracker.IStorageTracker;
import com.raoulvdberge.refinedstorage.api.network.security.ISecurityManager;
import com.raoulvdberge.refinedstorage.api.network.security.Permission;
import com.raoulvdberge.refinedstorage.apiimpl.network.grid.CraftingGridBehavior;
import com.raoulvdberge.refinedstorage.api.util.*;
import com.raoulvdberge.refinedstorage.apiimpl.util.StackListItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.*;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Item;
import net.minecraft.item.crafting.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.*;
import net.minecraft.stats.*;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.registries.IForgeRegistryEntry;

/** Isolated local helper timings; deliberately NOT client/server or GUI timings. */
@Mod(modid="rslocalsmoke", name="RS local quality benchmark", version="test", clientSideOnly=true)
public final class RsLocalSmoke {
    private int ticks;
    private Method transfer;
    private WorldClient world;
    private EntityPlayerSP player;
    private static final int EXACT=IComparer.COMPARE_NBT|IComparer.COMPARE_DAMAGE;
    private static Item capItem;

    @Mod.EventHandler public void preInit(FMLPreInitializationEvent event) { MinecraftForge.EVENT_BUS.register(this); }
    @SubscribeEvent public void registerItems(RegistryEvent.Register<Item> event) {
        capItem=new Item(){
            @Override public ICapabilityProvider initCapabilities(ItemStack stack,NBTTagCompound nbt) {
                return new ICapabilitySerializable<NBTTagCompound>() {
                    private int value;
                    @Override public boolean hasCapability(Capability<?> capability,EnumFacing facing){return false;}
                    @Override public <T>T getCapability(Capability<T> capability,EnumFacing facing){return null;}
                    @Override public NBTTagCompound serializeNBT(){NBTTagCompound tag=new NBTTagCompound();tag.setInteger("value",value);return tag;}
                    @Override public void deserializeNBT(NBTTagCompound tag){value=tag.getInteger("value");}
                };
            }
        }.setRegistryName("rslocalsmoke","cap_item");
        event.getRegistry().register(capItem);
    }
    @SubscribeEvent public void registerRecipes(RegistryEvent.Register<IRecipe> event) {
        event.getRegistry().register(new GuardRecipe(false));
        event.getRegistry().register(new GuardRecipe(true));
        event.getRegistry().register(new CapRecipe());
    }
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
        if(event.phase!=TickEvent.Phase.END || Minecraft.getMinecraft().currentScreen==null || ++ticks<20)return;
        MinecraftForge.EVENT_BUS.unregister(this);
        try {
            setup();
            if (Boolean.getBoolean("smoke.rsFeatureSwitch")) {
                verifyFeatureSwitch();
                System.out.println("RS_LOCAL_COMPLETE");
                return;
            }
            regressions();
            for(int size:new int[]{500,5000,50000}) {
                bench(size,"unrelated-miss",0);
                bench(size,"wrong-nbt-miss",0);
                bench(size,"wrong-nbt-hit",8);
                bench(size,"quality-variants-hit",0);
            }
            System.out.println("RS_LOCAL_COMPLETE");
        } catch(Throwable error) {
            error.printStackTrace();
            System.out.println("RS_LOCAL_FAILED");
        } finally { Minecraft.getMinecraft().shutdown(); }
    }

    @SuppressWarnings("rawtypes")
    private void verifyFeatureSwitch() throws Exception {
        Class<?> configType = Class.forName("dev.rlcraftceaddons.ceqol.config.FeatureConfig");
        Class<?> featureType = Class.forName("dev.rlcraftceaddons.ceqol.config.Feature");
        Object config = configType.getMethod("get").invoke(null);
        Method save = configType.getMethod("save", EnumSet.class);
        EnumSet original = (EnumSet) configType.getMethod("saved").invoke(config);
        EnumSet edited = original.clone();
        edited.remove(featureType.getField("RS_QUALITY_TRANSFER").get(null));
        Fixture fixture = new Fixture();
        fixture.storage.add(quality(new ItemStack(Blocks.PLANKS), "quality.legendary.name"), 8);
        try {
            save.invoke(config, edited);
            transfer.invoke(null, fixture.grid, player, fixture.recipe);
            check(fixture.filled() == 0 && fixture.storageReads == 0 && count(fixture.storage) == 8,
                    "Disabled fallback searched or extracted items");
        } finally {
            save.invoke(config, original);
        }
        transfer.invoke(null, fixture.grid, player, fixture.recipe);
        check(fixture.filled() == 8 && count(fixture.storage) == 0, "Re-enabled fallback did not transfer items");
        pass("quality-switch-live-storage-untouched-while-off");
    }
    private void setup() throws Exception {
        Minecraft mc=Minecraft.getMinecraft();
        GameProfile profile=new GameProfile(new UUID(0,44),"RSLocalTest");
        NetHandlerPlayClient handler=new NetHandlerPlayClient(mc,null,new NetworkManager(EnumPacketDirection.CLIENTBOUND),profile);
        world=new WorldClient(handler,new WorldSettings(0,GameType.SURVIVAL,false,false,WorldType.DEFAULT),0,EnumDifficulty.NORMAL,mc.profiler);
        player=new EntityPlayerSP(mc,world,handler,new StatisticsManager(),new RecipeBook());
        transfer=Class.forName("dev.rlcraftceaddons.ceqol.compat.rs.QualityRecipeTransfer")
                .getMethod("fillMissing",IGridNetworkAware.class,EntityPlayer.class,ItemStack[][].class);
    }
    private void bench(int size,String kind,int count) throws Exception {
        Fixture f=new Fixture();
        List<ItemStack> variants=new ArrayList<>();
        for(int i=0;i<size;i++) {
            ItemStack stack;
            if(kind.startsWith("unrelated"))stack=new ItemStack(Items.PAPER,1,i);
            else if(kind.startsWith("quality-variants")) stack=quality(new ItemStack(Blocks.PLANKS),"variant-"+i);
            else {
                stack=quality(new ItemStack(Blocks.PLANKS),"quality.legendary.name");
                stack.getTagCompound().setInteger("unrelated-data",i);
            }
            f.storage.add(stack,1);
            variants.add(stack.copy());
        }
        check(f.storage.getStacks().size()==size,"Distinct entries "+kind);
        ItemStack good=quality(new ItemStack(Blocks.PLANKS),"quality.legendary.name");
        long[] times=new long[20];
        for(int trial=-8;trial<times.length;trial++) {
            f.clear();
            if(count>0)f.storage.add(good.copy(),count);
            long before=count(f.storage);
            long start=System.nanoTime();
            transfer.invoke(null,f.grid,player,f.recipe);
            long elapsed=System.nanoTime()-start;
            if(trial>=0)times[trial]=elapsed;
            int expected=(count>0||kind.startsWith("quality-variants"))?8:0;
            check(f.filled()==expected,"Filled "+kind+": "+f.filled());
            check(count(f.storage)==before-expected,"Exact consumption "+kind);
            check(f.changed==expected,"Tracker "+kind);
            for(int slot=0;slot<9;slot++) {
                ItemStack result=f.matrix.getStackInSlot(slot);
                if(result.isEmpty())continue;
                check(result.getCount()==1 && result.getTagCompound().hasKey("Quality",10),"Quality retained");
                if(!kind.startsWith("quality-variants"))check(ItemStack.areItemStacksEqual(result,good),"Exact quality data retained");
                if(kind.startsWith("quality-variants"))f.storage.add(result.copy(),1);
            }
            check(f.storage.getStacks().size()==size,"Distinct entries restored "+kind);
        }
        for(ItemStack original:variants)check(f.storage.getEntry(original,EXACT)!=null && f.storage.getEntry(original,EXACT).getCount()==1,"Every original entry retained "+kind);
        Arrays.sort(times);
        System.out.printf(Locale.ROOT,"RS_LOCAL entries=%d slots=8 case=%s samples=%d median_us=%.1f p95_us=%.1f%n",
                size,kind,times.length,times[times.length/2]/1000d,times[(int)Math.ceil(times.length*.95)-1]/1000d);
    }
    private void regressions() throws Exception {
        Fixture f=new Fixture();
        ItemStack good=quality(new ItemStack(Blocks.PLANKS),"quality.legendary.name");
        ItemStack wrong=quality(new ItemStack(Blocks.PLANKS),"other");wrong.getTagCompound().setString("custom","bad");
        ItemStack meta=quality(new ItemStack(Blocks.PLANKS,1,1),"other");
        f.storage.add(good,3);f.storage.add(wrong,100);f.storage.add(meta,100);
        ItemStack inventoryGood=quality(new ItemStack(Blocks.PLANKS),"quality.epic.name");inventoryGood.setCount(2);
        player.inventory.setInventorySlotContents(0,inventoryGood);
        transfer.invoke(null,f.grid,player,f.recipe);
        check(f.filled()==5,"Insufficient storage and inventory do not duplicate");
        check(f.changed==3,"Only network extraction tracked");
        check(count(f.storage)==200 && f.storage.getEntry(wrong,EXACT).getCount()==100 && f.storage.getEntry(meta,EXACT).getCount()==100,"Invalid NBT and metadata retained");
        check(player.inventory.getStackInSlot(0).isEmpty(),"Inventory exact count");
        pass("partial-stock-inventory-fallback-no-duplication");

        f=new Fixture();f.storage.add(good,8);
        for(int slot=0;slot<9;slot++)if(slot!=4)f.recipe[slot]=new ItemStack[]{quality(new ItemStack(Blocks.PLANKS),"required-quality")};
        transfer.invoke(null,f.grid,player,f.recipe);
        check(f.filled()==0&&count(f.storage)==8,"Explicit quality must not be ignored");pass("explicit-quality-rejected");

        f=new Fixture();f.storage.add(good,8);
        for(int slot=0;slot<9;slot++)if(slot!=4){ItemStack sample=new ItemStack(Blocks.PLANKS);NBTTagCompound tag=new NBTTagCompound();tag.setTag("Quality",new NBTTagCompound());sample.setTagCompound(tag);f.recipe[slot]=new ItemStack[]{sample};}
        transfer.invoke(null,f.grid,player,f.recipe);
        check(f.filled()==8&&count(f.storage)==0,"Empty sample quality accepted");pass("empty-quality-accepted");

        f=new Fixture();f.storage.add(good,8);
        for(int slot=0;slot<9;slot++)if(slot!=4){ItemStack sample=new ItemStack(Blocks.PLANKS);sample.setTagCompound(new NBTTagCompound());f.recipe[slot]=new ItemStack[]{sample};}
        transfer.invoke(null,f.grid,player,f.recipe);
        check(f.filled()==8&&count(f.storage)==0,"RS treats empty root and absent tag equally");pass("empty-root-equals-absent-tag");

        f=new Fixture();f.storage.add(wrong,8);f.storage.add(good,8);
        for(int slot=0;slot<9;slot++)if(slot!=4){ItemStack sample=new ItemStack(Blocks.PLANKS);NBTTagCompound tag=new NBTTagCompound();tag.setString("custom","bad");sample.setTagCompound(tag);f.recipe[slot]=new ItemStack[]{sample};}
        transfer.invoke(null,f.grid,player,f.recipe);
        check(f.filled()==8&&count(f.storage)==8&&f.storage.getEntry(good,EXACT).getCount()==8,"Other NBT is matched");pass("matching-other-nbt-preserved");

        f=new Fixture();f.storage.add(wrong,8);
        for(int slot=0;slot<9;slot++)if(slot!=4) {
            ItemStack taggedSample=new ItemStack(Blocks.PLANKS);
            NBTTagCompound tag=new NBTTagCompound();tag.setString("custom","bad");taggedSample.setTagCompound(tag);
            f.recipe[slot]=new ItemStack[]{new ItemStack(Blocks.PLANKS),taggedSample};
        }
        transfer.invoke(null,f.grid,player,f.recipe);
        check(f.filled()==8&&count(f.storage)==0,"Tagged alternative remains eligible after a plain alternative");
        pass("tagged-alternative-among-untagged-samples");

        f=new Fixture();f.storage.add(good,8);
        for(int slot=0;slot<9;slot++)if(slot!=4){ItemStack sample=new ItemStack(Blocks.PLANKS);NBTTagCompound tag=new NBTTagCompound();tag.setString("Quality","malformed");sample.setTagCompound(tag);f.recipe[slot]=new ItemStack[]{sample};}
        transfer.invoke(null,f.grid,player,f.recipe);
        check(f.filled()==0&&count(f.storage)==8,"Malformed quality rejected");pass("malformed-quality-rejected");

        f=new Fixture();Arrays.fill(f.recipe,null);f.recipe[4]=new ItemStack[]{new ItemStack(Items.NETHER_STAR)};
        ItemStack guarded=quality(new ItemStack(Items.NETHER_STAR),"quality.legendary.name");f.storage.add(guarded,1);
        f.matrix.setInventorySlotContents(4,new ItemStack(Items.NETHER_STAR));IRecipe expected=CraftingManager.findMatchingRecipe(f.matrix,world);
        f.matrix.setInventorySlotContents(4,guarded.copy());IRecipe actual=CraftingManager.findMatchingRecipe(f.matrix,world);
        check(expected instanceof GuardRecipe && actual instanceof GuardRecipe && expected!=actual,"Guard fixture has distinct recipes");
        f.clear();transfer.invoke(null,f.grid,player,f.recipe);
        check(f.filled()==0&&count(f.storage)==1,"Recipe identity change rejected");pass("recipe-identity-rejected");

        f=new Fixture();Arrays.fill(f.recipe,null);
        ItemStack plainCap=new ItemStack(capItem);
        ItemStack differentCap=capStack(1);
        check(!plainCap.areCapsCompatible(differentCap),"Capability fixture is incompatible");
        ItemStack qualityCap=quality(differentCap.copy(),"quality.legendary.name");
        f.recipe[4]=new ItemStack[]{plainCap};f.storage.add(qualityCap,1);
        transfer.invoke(null,f.grid,player,f.recipe);
        check(f.filled()==0&&count(f.storage)==1,"Capability mismatch rejected");
        f.recipe[4]=new ItemStack[]{differentCap};
        transfer.invoke(null,f.grid,player,f.recipe);
        check(f.filled()==1&&count(f.storage)==0&&ItemStack.areItemStacksEqual(f.matrix.getStackInSlot(4),qualityCap),"Compatible capability accepted and retained");
        pass("capability-mismatch-rejected-match-preserved");

        f=new Fixture();f.storage.add(good,8);f.allow=false;
        ItemStack existing=new ItemStack(Items.DIAMOND);f.matrix.setInventorySlotContents(4,existing);
        new CraftingGridBehavior().onRecipeTransfer(f.grid,player,f.recipe);
        check(f.filled()==1&&ItemStack.areItemStacksEqual(f.matrix.getStackInSlot(4),existing)&&count(f.storage)==8&&f.changed==0&&f.storageReads==0,"Permission guard bypasses original clearing and injected fallback");
        pass("transformed-transfer-permission-guard");
    }
    private final class Fixture {
        final StackListItem storage=new StackListItem();
        final InventoryCrafting matrix=new InventoryCrafting(new Container(){@Override public boolean canInteractWith(EntityPlayer p){return false;}},3,3);
        final ItemStack[][] recipe=new ItemStack[9][];
        final IGridNetworkAware grid;
        int changed;
        int storageReads;
        boolean allow=true;
        Fixture() {
            for(int i=0;i<9;i++)if(i!=4)recipe[i]=new ItemStack[]{new ItemStack(Blocks.PLANKS)};
            IStorageCache<?> cache=proxy(IStorageCache.class,(o,m,a)->{if(m.getName().equals("getList")){storageReads++;return storage;}throw new UnsupportedOperationException(m.getName());});
            IStorageTracker<?> tracker=proxy(IStorageTracker.class,(o,m,a)->{if(m.getName().equals("changed")){changed++;return null;}throw new UnsupportedOperationException(m.getName());});
            ISecurityManager security=proxy(ISecurityManager.class,(o,m,a)->{if(m.getName().equals("hasPermission")){check(a[0]==Permission.EXTRACT,"Extraction permission checked");return allow;}throw new UnsupportedOperationException(m.getName());});
            INetwork network=proxy(INetwork.class,(o,m,a)->{
                switch(m.getName()){
                    case "world":return world;
                    case "getItemStorageCache":return cache;
                    case "getItemStorageTracker":return tracker;
                    case "getSecurityManager":return security;
                    case "extractItem":
                        check(((Integer)a[2])==EXACT && a[3]==Action.PERFORM && ((Long)a[1])==1L,"Exact performed extraction");
                        return storage.remove((ItemStack)a[0],(Long)a[1]);
                    default:throw new UnsupportedOperationException(m.getName());
                }
            });
            grid=proxy(IGridNetworkAware.class,(o,m,a)->{
                switch(m.getName()){
                    case "getGridType":return GridType.CRAFTING;
                    case "getCraftingMatrix":return matrix;
                    case "getNetwork":return network;
                    default:throw new UnsupportedOperationException(m.getName());
                }
            });
        }
        void clear(){matrix.clear();player.inventory.clear();changed=0;}
        int filled(){int n=0;for(int i=0;i<9;i++)if(!matrix.getStackInSlot(i).isEmpty())n++;return n;}
    }
    private static ItemStack quality(ItemStack stack,String name){NBTTagCompound tag=new NBTTagCompound(),quality=new NBTTagCompound();quality.setString("Name",name);tag.setTag("Quality",quality);stack.setTagCompound(tag);return stack;}
    private static ItemStack capStack(int value){NBTTagCompound serialized=new ItemStack(capItem).writeToNBT(new NBTTagCompound());NBTTagCompound caps=new NBTTagCompound(),parent=new NBTTagCompound();parent.setInteger("value",value);caps.setTag("Parent",parent);serialized.setTag("ForgeCaps",caps);return new ItemStack(serialized);}
    private static long count(StackListItem storage){long n=0;for(StackListEntry<ItemStack> e:storage.getStacks())n+=e.getCount();return n;}
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void pass(String name){System.out.println("RS_LOCAL_REGRESSION_PASS "+name);}
    private static <T>T proxy(Class<T> type,InvocationHandler handler){return type.cast(Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},handler));}
    private static final class GuardRecipe extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {
        private final boolean quality;
        GuardRecipe(boolean value){quality=value;setRegistryName(new ResourceLocation("rslocalsmoke",value?"guard_quality":"guard_plain"));}
        @Override public boolean matches(InventoryCrafting matrix,World world){
            if(matrix.getSizeInventory()!=9)return false;
            for(int i=0;i<9;i++)if(i!=4&&!matrix.getStackInSlot(i).isEmpty())return false;
            ItemStack stack=matrix.getStackInSlot(4);
            return stack.getItem()==Items.NETHER_STAR && (stack.hasTagCompound()&&stack.getTagCompound().hasKey("Quality",10))==quality;
        }
        @Override public ItemStack getCraftingResult(InventoryCrafting matrix){return new ItemStack(Items.BLAZE_POWDER);}
        @Override public boolean canFit(int width,int height){return width==3&&height==3;}
        @Override public ItemStack getRecipeOutput(){return new ItemStack(Items.BLAZE_POWDER);}
        @Override public boolean isDynamic(){return true;}
    }
    private static final class CapRecipe extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {
        CapRecipe(){setRegistryName("rslocalsmoke","cap_recipe");}
        @Override public boolean matches(InventoryCrafting matrix,World world){if(matrix.getSizeInventory()!=9)return false;for(int i=0;i<9;i++)if(i!=4&&!matrix.getStackInSlot(i).isEmpty())return false;return matrix.getStackInSlot(4).getItem()==capItem;}
        @Override public ItemStack getCraftingResult(InventoryCrafting matrix){return new ItemStack(Items.BLAZE_POWDER);}
        @Override public boolean canFit(int width,int height){return width==3&&height==3;}
        @Override public ItemStack getRecipeOutput(){return new ItemStack(Items.BLAZE_POWDER);}
        @Override public boolean isDynamic(){return true;}
    }
}
