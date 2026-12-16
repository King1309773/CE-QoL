package smoke;

import java.lang.reflect.*;
import java.util.*;
import java.io.File;
import javax.imageio.ImageIO;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.entity.player.*;
import net.minecraft.init.*;
import net.minecraft.inventory.*;
import net.minecraft.item.*;
import net.minecraft.item.crafting.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.*;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.crafting.IShapedRecipe;
import net.minecraftforge.fml.client.config.GuiUtils;
import net.minecraftforge.items.*;

public final class HelpersSmoke {
    private static final String ROOT="dev.rlcraftceaddons.ceqol.";
    private static final String BB="cursedflames.bountifulbaubles.";
    private final BlockPos table=new BlockPos(36,128,40);
    private volatile Throwable failure;
    private int stage,ticks;
    private Object station;
    private Item item;
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static Object field(Object o,String key)throws Exception{
        Field f=(o instanceof Class?(Class<?>)o:o.getClass()).getDeclaredField(key);
        f.setAccessible(true);return f.get(o instanceof Class?null:o);
    }
    private static Object listener(String type)throws Exception{
        for(Object o:((Map<?,?>)field(MinecraftForge.EVENT_BUS,"listeners")).keySet())
            if(o.getClass().getName().equals(ROOT+"client.tools."+type))return o;
        throw new AssertionError(type);
    }
    private static Method method(Class<?> type,String name,Class<?>... args)throws Exception{
        Method m=type.getDeclaredMethod(name,args);m.setAccessible(true);return m;
    }
    private static void menu(Minecraft mc)throws Exception {
        GuiScreen prev=mc.currentScreen;
        GuiScreen home=new dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen(prev);
        mc.displayGuiScreen(home);
        DropsSmoke.shortcutShot(mc,"home",0,0);
        for(int i=30;i<38;i++) {
            DropsSmoke.click(home,DropsSmoke.button(home,i));
            GuiScreen page=mc.currentScreen;
            check(page.getClass().getSimpleName().equals("CategoryScreen"),"wrong page "+i);
            DropsSmoke.shortcutShot(mc,"category-"+i,0,0);
            if(i==33) {
                DropsSmoke.click(page,DropsSmoke.categoryLink(page,"CHAMPION"));
                DropsSmoke.shortcutShot(mc,"category-mobs",0,0);
                DropsSmoke.click(mc.currentScreen,DropsSmoke.button(mc.currentScreen,1));
                check(mc.currentScreen==page,"return from mob options");
            }
            if(i==32) {
                DropsSmoke.click(page,DropsSmoke.categoryLink(page,"AUTO_ROLL"));
                DropsSmoke.shortcutShot(mc,"category-auto",0,0);
                DropsSmoke.click(mc.currentScreen,DropsSmoke.button(mc.currentScreen,1));
                check(mc.currentScreen==page,"return from reforge options");
            }
            DropsSmoke.click(page,DropsSmoke.button(page,1));
            check(mc.currentScreen==home,"return to home");
        }
        mc.displayGuiScreen(prev);
        System.out.println("HELPERS categories=8 details=2");
    }
    private void wheel(Minecraft mc)throws Exception{
        Class<?> c=Class.forName(ROOT+"client.tools.LongTooltips");
        boolean owns=(boolean)method(c,"ownsWheel").invoke(null);
        check(owns==Boolean.getBoolean("drops.withoutHelpers"),"wheel owner "+owns);
        GuiScreen g=mc.currentScreen;
        mc.getFramebuffer().bindFramebuffer(true);mc.entityRenderer.setupOverlayRendering();
        for(Item test:new Item[]{Items.DIAMOND,Items.EMERALD}){
            List<String> lines=new ArrayList<>();
            for(int i=0;i<90;i++)lines.add("Line "+i);
            GuiUtils.drawHoveringText(new ItemStack(test),lines,120,130,g.width,g.height,-1,mc.fontRenderer);
            check((int)field(c,"offset")==0,"offset reset");
            check((field(c,"screen")==g)==owns,"tooltip hook "+owns);
            if(!owns)continue;
            Method scroll=method(c,"scroll",GuiScreen.class,int.class,int.class,int.class,boolean.class);
            check(!(boolean)scroll.invoke(null,g,120,130,-120,false),"plain wheel");
            check((boolean)scroll.invoke(null,g,120,130,-120,true) && (int)field(c,"offset")==20,"scroll");
        }
        System.out.println("HELPERS wheel CE="+owns);
    }
    private void recipe(Minecraft mc)throws Exception{
        Class<?> refill=Class.forName(ROOT+"compat.rs.BaubleRefill");
        Method cmp=method(refill,"refill",ItemStack.class,ItemStack.class,boolean.class);
        ItemStack a=new ItemStack(item),b=a.copy();b.getOrCreateSubCompound("test").setInteger("v",3);
        check((boolean)cmp.invoke(null,a,b,false) && !(boolean)cmp.invoke(null,a,new ItemStack(Items.APPLE),false)
                && !(boolean)cmp.invoke(null,new ItemStack(Items.APPLE),new ItemStack(Items.APPLE),false),"refill");
        Method matches=method(Class.forName(ROOT+"compat.rs.QualityRecipeTransfer"),"matches",InventoryCrafting.class,
                int.class,ItemStack[].class,ItemStack.class,World.class,boolean.class);
        for(IRecipe r:CraftingManager.REGISTRY){
            if(r.getIngredients().size()>9)continue;
            int width=r instanceof IShapedRecipe?((IShapedRecipe)r).getRecipeWidth():3;
            if(width<1 || width>3)continue;
            InventoryCrafting grid=new InventoryCrafting(new Container(){
                public boolean canInteractWith(EntityPlayer player){return false;}
            },3,3);
            int pos=-1,i=0;
            for(Ingredient in:r.getIngredients()){
                int index=i/width*3+i%width;i++;
                if(index>8){pos=-1;break;}
                ItemStack[] options=in.getMatchingStacks();
                if(options.length==0)continue;
                ItemStack s=options[0].copy();
                grid.setInventorySlotContents(index,s);
                if(!s.isEmpty() && "bountifulbaubles".equals(s.getItem().getRegistryName().getNamespace()))pos=index;
            }
            if(pos<0 || !r.matches(grid,mc.world))continue;
            ItemStack s=grid.getStackInSlot(pos), tagged=s.copy();
            tagged.getOrCreateSubCompound("extra").setInteger("foo",32);
            if(!(boolean)matches.invoke(null,grid,pos,new ItemStack[]{s},tagged,mc.world,false))continue;
            check(grid.getStackInSlot(pos)==s,"recipe restored");
            storage(mc,grid,pos,s,tagged);
            System.out.println("HELPERS recipe "+r.getRegistryName()+" slot "+pos);return;
        }
        throw new AssertionError("no pack recipe matched");
    }
    private static Object proxy(Class<?> t,InvocationHandler h) {
        return Proxy.newProxyInstance(t.getClassLoader(),new Class<?>[]{t},h);
    }
    // Use the pack's real stack index and recipe. Only the surrounding network is a fixture.
    private void storage(Minecraft mc,InventoryCrafting matrix,int pos,ItemStack sample,ItemStack tagged)throws Exception{
        String rs="com.raoulvdberge.refinedstorage.";
        Class<?> list=Class.forName(rs+"apiimpl.util.StackListItem");
        Object stacks=list.newInstance();
        list.getMethod("add",ItemStack.class,long.class).invoke(stacks,tagged.copy(),1L);
        Class<?> net=Class.forName(rs+"api.network.INetwork");
        int[] moved={0};
        Object network=proxy(net,(o,m,a)->{
            switch(m.getName()){
                case "world":return mc.world;
                case "getItemStorageCache":return proxy(m.getReturnType(),(q,get,args)->stacks);
                case "getItemStorageTracker":return proxy(m.getReturnType(),(q,get,args)->{moved[0]++;return null;});
                case "extractItem":
                    check(ItemStack.areItemStacksEqual((ItemStack)a[0],tagged) && (Long)a[1]==1L,"exact extraction");
                    return list.getMethod("remove",ItemStack.class,long.class).invoke(stacks,a[0],a[1]);
                default:throw new UnsupportedOperationException(m.getName());
            }
        });
        Class<?> grid=Class.forName(rs+"api.network.grid.IGridNetworkAware");
        Object terminal=proxy(grid,(o,m,a)->{
            switch(m.getName()){
                case "getGridType":return m.getReturnType().getField("CRAFTING").get(null);
                case "getCraftingMatrix":return matrix;
                case "getNetwork":return network;
                default:throw new UnsupportedOperationException(m.getName());
            }
        });
        ItemStack[][] recipe=new ItemStack[9][];
        recipe[pos]=new ItemStack[]{sample};
        matrix.setInventorySlotContents(pos,ItemStack.EMPTY);
        method(Class.forName(ROOT+"compat.rs.QualityRecipeTransfer"),"fillMissing",grid,EntityPlayer.class,ItemStack[][].class)
                .invoke(null,terminal,mc.player,recipe);
        check(moved[0]==1 && ItemStack.areItemStacksEqual(matrix.getStackInSlot(pos),tagged),"storage transfer");
    }
    private void server(Minecraft mc,boolean setup){
        mc.getIntegratedServer().addScheduledTask(()->{
            try{
                EntityPlayerMP p=mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
                WorldServer w=p.getServerWorld();
                if(!setup){
                    p.setGameType(GameType.SURVIVAL);
                    Class<?> xp=Class.forName(BB+"util.XpUtil");
                    int balance=(int)method(xp,"getPlayerXP",EntityPlayer.class).invoke(null,p);
                    method(xp,"addPlayerXP",EntityPlayer.class,int.class).invoke(null,p,160-balance);
                    w.getBlockState(table).getBlock().onBlockActivated(w,table,w.getBlockState(table),p,EnumHand.MAIN_HAND,EnumFacing.UP,.5f,.5f,.5f);
                    return;
                }
                w.getGameRules().setOrCreateGameRule("doMobSpawning","false");
                for(int x=30;x<40;x++)for(int z=35;z<45;z++)w.setBlockState(new BlockPos(x,127,z),Blocks.STONE.getDefaultState(),3);
                p.setPositionAndUpdate(34.5,128,40.5);
                Block block=(Block)Class.forName(BB+"block.ModBlocks").getField("reforger").get(null);
                w.setBlockState(table,block.getDefaultState(),3);
                IItemHandler handler=w.getTileEntity(table).getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY,null);
                ItemStack stack=new ItemStack(item);
                NBTTagCompound tag=new NBTTagCompound();tag.setString("baubleModifier","hard");tag.setInteger("reforgeCost",10);
                stack.setTagCompound(tag);((IItemHandlerModifiable)handler).setStackInSlot(0,stack);
                w.notifyBlockUpdate(table,w.getBlockState(table),w.getBlockState(table),3);
                int x=55;
                for(String id:new String[]{"minecraft:wither","iceandfire:gorgon","minecraft:elder_guardian","minecraft:pig"}){
                    BlockPos pos=new BlockPos(x++,128,40);
                    w.setBlockState(pos,Blocks.MOB_SPAWNER.getDefaultState(),3);
                    TileEntityMobSpawner te=(TileEntityMobSpawner)w.getTileEntity(pos);
                    te.getSpawnerBaseLogic().setEntityId(new ResourceLocation(id));te.markDirty();
                    w.notifyBlockUpdate(pos,w.getBlockState(pos),w.getBlockState(pos),3);
                }
            }catch(Throwable t){failure=t;}
        });
    }
    private void press(int id)throws Exception{
        if(id==-1){
            GuiButton b=(GuiButton)field(station,"open");
            method(station.getClass(),"click",int.class,int.class).invoke(station,b.x+3,b.y+3);
            check((boolean)field(station,"selecting"),"open overlay");return;
        }
        method(station.getClass(),"action",int.class).invoke(station,id);
    }
    private void next(){stage++;ticks=0;System.out.println("HELPERS stage "+stage);}
    private int xp(Minecraft mc)throws Exception{
        return (int)method(Class.forName(BB+"util.XpUtil"),"getPlayerXP",EntityPlayer.class).invoke(null,mc.player);
    }
    private int cost(Minecraft mc){return mc.player.openContainer.getSlot(0).getStack().getTagCompound().getInteger("reforgeCost");}
    @SuppressWarnings("unchecked")
    boolean tick(Minecraft mc)throws Exception{
        if(failure!=null)throw new AssertionError(failure);
        if(++ticks>900)throw new AssertionError("timeout "+stage+" "+mc.currentScreen);
        if(stage==0){
            if(mc.currentScreen==null || ticks<12)return false;
            check(mc.gameSettings.getSoundLevel(SoundCategory.MASTER)==0,"not muted");
            mc.gameSettings.pauseOnLostFocus=false;
            mc.mouseHelper=new MouseHelper(){
                public void grabMouseCursor(){} public void ungrabMouseCursor(){} public void mouseXYChange(){deltaX=deltaY=0;}
            };
            wheel(mc);
            menu(mc);
            item=(Item)Class.forName(BB+"item.ModItems").getField("balloon").get(null);
            station=listener("BaubleReroll");
            WorldSettings ws=new WorldSettings(6953L,GameType.CREATIVE,false,false,WorldType.FLAT);
            ws.setGeneratorOptions("3;minecraft:bedrock;1;");
            next();mc.launchIntegratedServer("ceqol-helpers-"+System.currentTimeMillis(),"CE helpers",ws);
        }else if(stage==1){
            if(mc.player==null || mc.currentScreen!=null || mc.player.ticksExisted<70)return false;
            recipe(mc);next();server(mc,true);
        }else if(stage==2 && ticks>60){
            Map<?,?> visible=(Map<?,?>)field(listener("SpawnerAlerts"),"visible");
            System.out.println("HELPERS spawners "+visible);
            check(visible.size()==3 && !visible.containsKey(new BlockPos(58,128,40)),"spawners");
            next();server(mc,false);
        }else if(stage==3 && ticks>20 && mc.currentScreen!=null){
            check(field(station,"gui")==mc.currentScreen,"station "+mc.currentScreen);
            check(cost(mc)==10,"initial price "+cost(mc));
            ImageIO.write(ScreenShotHelper.createScreenshot(mc.displayWidth,mc.displayHeight,mc.getFramebuffer()),
                "png",new File(System.getProperty("drops.captures"),"bauble-open.png"));
            press(-1);next();
        }else if(stage==4 && ticks>10){
            ImageIO.write(ScreenShotHelper.createScreenshot(mc.displayWidth,mc.displayHeight,mc.getFramebuffer()),
                "png",new File(System.getProperty("drops.captures"),"bauble-roll.png"));
            List<String> choices=(List<String>)field(station,"choices");
            Set<String> goals=(Set<String>)field(station,"goals");
            System.out.println("HELPERS choices "+choices+" goals "+goals);
            for(int i=0;i<choices.size();i++)if(goals.contains(choices.get(i))!=choices.get(i).equals("hard"))press(i);
            press(104);next();
        }else if(stage==5 && ticks>10){
            check(cost(mc)==10 && field(station,"roll")==null && xp(mc)==160,"already hit "+xp(mc));press(-1);
            press(((List<?>)field(station,"choices")).indexOf("hard"));
            press(((List<?>)field(station,"choices")).indexOf("hearty"));
            while((int)field(station,"limit")>1)press(100);
            press(104);next();
        }else if(stage==6 && ticks>20 && field(station,"roll")==null){
            check(cost(mc)!=10,"roll not sent");
            check(xp(mc)==150,"incorrect expense "+xp(mc));
            System.out.println("DROPS_SMOKE_PASS Helpers cost="+cost(mc)+" XP=160->150");return true;
        }
        return false;
    }
}
