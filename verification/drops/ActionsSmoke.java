package smoke;

import java.lang.reflect.*;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.ContainerEnchantment;
import net.minecraft.item.*;
import net.minecraft.enchantment.*;
import net.minecraft.init.*;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.*;
import net.minecraftforge.common.MinecraftForge;

public final class ActionsSmoke {
    private static final String ROOT="dev.rlcraftceaddons.ceqol.client.tools.";
    private int stage,ticks;
    private volatile Throwable failure;
    private Object actions,preview,mouse;
    private BlockPos playerPos;
    private final List<String> errors=new ArrayList<>();
    private final Map<Enchantment,Integer> expected=new HashMap<>();
    private boolean offerDrawn;
    private Object auto;
    private GuiScreen station;
    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent(priority=net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST)
    public void draw(net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent.Post event) {
        if(stage!=6 || ticks<22 || offerDrawn || !(event.getGui() instanceof net.minecraft.client.gui.GuiEnchantment))return;
        try {
            net.minecraft.client.gui.GuiEnchantment gui=(net.minecraft.client.gui.GuiEnchantment)event.getGui();
            Method draw=preview.getClass().getDeclaredMethod("draw",net.minecraft.client.gui.GuiEnchantment.class,int.class,int.class);
            draw.setAccessible(true);
            draw.invoke(preview,gui,gui.getGuiLeft()+80,gui.getGuiTop()+60);
            capture(Minecraft.getMinecraft(),"enchant-preview");
            offerDrawn=true;
        }catch(Throwable t){failure=t;}
    }
    private static Object field(Object obj,String name)throws Exception{
        Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(obj);
    }
    private static Object listener(String type)throws Exception{
        for(Object o:((Map<?,?>)field(MinecraftForge.EVENT_BUS,"listeners")).keySet())
            if(o.getClass().getName().equals(ROOT+type))return o;
        throw new AssertionError(type);
    }
    private void key(String which)throws Exception{
        Field f=actions.getClass().getDeclaredField("KEYS");f.setAccessible(true);
        for(Map.Entry<?,?> entry:((Map<?,?>)f.get(null)).entrySet()) if(entry.getKey().toString().equals(which)){
            KeyBinding key=(KeyBinding)entry.getValue();
            int old=key.getKeyCode();
            key.setKeyCode(242);KeyBinding.resetKeyBindingArrayAndHash();KeyBinding.onTick(242);
            Method m=actions.getClass().getDeclaredMethod("poll");m.setAccessible(true);m.invoke(actions);
            key.setKeyCode(old);KeyBinding.resetKeyBindingArrayAndHash();
            return;
        }
        throw new AssertionError(which);
    }
    private void check(boolean ok,String name) {
        System.out.println("ACTION_CHECK "+name+" "+ok);
        if(!ok)errors.add(name);
    }
    private void capture(Minecraft mc,String name)throws Exception{
        ImageIO.write(ScreenShotHelper.createScreenshot(mc.displayWidth,mc.displayHeight,mc.getFramebuffer()),
                "png",new File(System.getProperty("drops.captures"),name+".png"));
    }
    private void next(){stage++;ticks=0;}
    boolean tick(Minecraft mc)throws Exception {
        if(failure!=null)throw new AssertionError(failure);
        if(++ticks>800)throw new AssertionError("timeout stage "+stage+" "+errors);
        if(stage==0) {
            if(mc.currentScreen==null || ticks<12)return false;
            if(mc.gameSettings.getSoundLevel(SoundCategory.MASTER)!=0)throw new AssertionError("not muted");
            mc.gameSettings.pauseOnLostFocus=false;
            actions=listener("QuickActions"); preview=listener("EnchantOffers");
            MinecraftForge.EVENT_BUS.register(this);
            WorldSettings ws=new WorldSettings(6953L,GameType.CREATIVE,false,false,WorldType.FLAT);
            ws.setGeneratorOptions("3;minecraft:bedrock;1;");
            next();mc.launchIntegratedServer("ceqol-actions-"+System.currentTimeMillis(),"CE QoL actions",ws);
        } else if(stage==1) {
            if(mc.player==null || mc.world==null || mc.currentScreen!=null || mc.getIntegratedServer()==null)return false;
            next(); mc.getIntegratedServer().addScheduledTask(()->{
                try{
                    EntityPlayerMP p=mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
                    WorldServer w=p.getServerWorld();
                    w.getGameRules().setOrCreateGameRule("doMobSpawning","false");
                    for(int x=30;x<40;x++)for(int z=35;z<45;z++)w.setBlockState(new BlockPos(x,127,z),Blocks.STONE.getDefaultState(),3);
                    p.setPositionAndUpdate(34.5,128,40.5);
                    p.inventory.currentItem=0;
                    p.inventory.setInventorySlotContents(0,new ItemStack(Items.DIAMOND_PICKAXE));
                    p.inventory.setInventorySlotContents(1,ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(Enchantments.EFFICIENCY,4)));
                    p.inventory.setInventorySlotContents(2,ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(Enchantments.UNBREAKING,3)));
                    p.inventory.setInventorySlotContents(3,ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(Enchantments.FORTUNE,3)));
                    p.inventoryContainer.detectAndSendChanges();
                    w.setBlockState(new BlockPos(34,128,39),Blocks.ENCHANTING_TABLE.getDefaultState(),3);
                    net.minecraft.block.Block block=(net.minecraft.block.Block)Class.forName(
                      "com.tmtravlr.qualitytools.reforging.BlockReforgingStation").getField("INSTANCE").get(null);
                    w.setBlockState(new BlockPos(36,128,40),block.getDefaultState(),3);
                }catch(Throwable t){failure=t;}
            });
        } else if(stage==2){
            if(ticks<55 || mc.currentScreen!=null || mc.player.inventory.getStackInSlot(3).isEmpty()
                 || mc.world.getTileEntity(new BlockPos(36,128,40))==null || mc.player.getDistanceSq(34.5,128,40.5)>.02)return false;
            mc.player.inventory.currentItem=0;
            playerPos=new BlockPos(mc.player);mouse=mc.mouseHelper;
            try {
                Method save=Class.forName(ROOT+"QuickWaypoint").getDeclaredMethod("save",int.class,BlockPos.class,String.class);
                save.setAccessible(true);
                net.minecraft.util.math.RayTraceResult previous=mc.objectMouseOver;
                try { mc.objectMouseOver=null; key("POINT"); }
                finally {mc.objectMouseOver=previous;}
                check("pointExists".equals(save.invoke(null,mc.player.dimension,playerPos,"CE Test")),"waypoint key placed correct block and duplicate blocked "+playerPos);
            }catch(Exception ex){ex.printStackTrace();check(false,"waypoint");}
            key("CAMERA");check(mc.getRenderViewEntity()!=mc.player,"enter camera");
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(),true);
            next();
        } else if(stage==3 && ticks<=14) {
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(),true);
        } else if(stage==3 && ticks>14) {
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(),false);
            Entity eye=mc.getRenderViewEntity();
            check(eye.getDistance(mc.player)>2 && playerPos.equals(new BlockPos(mc.player)),"camera moves alone "+eye.getPosition()+" from "+playerPos+" body "+new BlockPos(mc.player));
            key("CAMERA");check(mc.getRenderViewEntity()==mc.player && mouse==mc.mouseHelper,"return camera");
            key("PLAN");next();
        } else if(stage==4 && ticks>10) {
            capture(mc,"anvil-plan");
            check(mc.currentScreen!=null && mc.currentScreen.getClass().getName().equals(ROOT+"EnchantPlanScreen")
                    && ((List<?>)field(mc.currentScreen,"books")).size()==3,"anvil plan");
            mc.displayGuiScreen(null);
            next();
        } else if(stage==5 && ticks>8) {
            next();mc.getIntegratedServer().addScheduledTask(()->{
                try {
                    EntityPlayerMP p=mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
                    WorldServer w=p.getServerWorld();
                    BlockPos pos=new BlockPos(34,128,39);
                    p.addExperienceLevel(40);
                    Blocks.ENCHANTING_TABLE.onBlockActivated(w,pos,w.getBlockState(pos),p,EnumHand.MAIN_HAND,EnumFacing.UP,.5f,.5f,.5f);
                    ContainerEnchantment c=(ContainerEnchantment)p.openContainer;
                    c.tableInventory.setInventorySlotContents(0,new ItemStack(Items.DIAMOND_PICKAXE));
                    c.tableInventory.setInventorySlotContents(1,new ItemStack(Items.DYE,3,4));
                    c.onCraftMatrixChanged(c.tableInventory);
                    c.detectAndSendChanges();
                }catch(Throwable t){failure=t;}
            });
        } else if(stage==6 && ticks>=40){
            if(!(mc.player.openContainer instanceof ContainerEnchantment))throw new AssertionError("no vanilla table "+mc.currentScreen);
            ContainerEnchantment c=(ContainerEnchantment)mc.player.openContainer;
            Object offers=field(preview,"offers");
            System.out.println("ACTION_TABLE seed="+c.xpSeed+" levels="+Arrays.toString(c.enchantLevels)+" offers="+offers);
            if(offers==null && ticks<65)return false;
            if(offers!=null){
                Method describe=preview.getClass().getDeclaredMethod("describe",int.class);describe.setAccessible(true);
                for(int i=0;i<3;i++)System.out.println("ACTION_OFFER "+i+" "+describe.invoke(preview,i));
                for(Object o:(List<?>)((List<?>)offers).get(2)){
                    EnchantmentData d=(EnchantmentData)o;expected.put(d.enchantment,d.enchantmentLevel);
                }
            }
            check(!expected.isEmpty(),"full preview");
            mc.playerController.sendEnchantPacket(c.windowId,2);
            next();
        } else if(stage==7 && ticks>20){
            ItemStack actual=mc.player.openContainer.getSlot(0).getStack();
            Map<Enchantment,Integer> got=EnchantmentHelper.getEnchantments(actual);
            check(!got.isEmpty() && got.equals(expected),"offer equals result "+got+" vs "+expected);
            check(offerDrawn,"preview renderer");
            mc.player.closeScreen();
            next();
        } else if(stage==8 && ticks>10) {
            next();
            mc.getIntegratedServer().addScheduledTask(()->{
                try{
                    EntityPlayerMP p=mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
                    WorldServer w=p.getServerWorld();
                    p.setGameType(GameType.SURVIVAL);
                    BlockPos pos=new BlockPos(36,128,40);
                    net.minecraft.block.Block b=(net.minecraft.block.Block)Class.forName(
                      "com.tmtravlr.qualitytools.reforging.BlockReforgingStation").getField("INSTANCE").get(null);
                    net.minecraft.inventory.IInventory te=(net.minecraft.inventory.IInventory)w.getTileEntity(pos);
                    ItemStack pick=new ItemStack(Items.IRON_PICKAXE);
                    pick.setTagInfo("Quality",new net.minecraft.nbt.NBTTagCompound());
                    te.setInventorySlotContents(0,pick);
                    te.setInventorySlotContents(1,new ItemStack(Items.IRON_INGOT,7));
                    b.onBlockActivated(w,pos,w.getBlockState(pos),p,EnumHand.MAIN_HAND,EnumFacing.UP,.5f,.5f,.5f);
                    System.out.println("ACTION_STATION "+p.getPosition()+" "+p.openContainer.getClass().getName());
                }catch(Throwable t){failure=t;}
            });
        } else if(stage==9 && ticks>24) {
            station=mc.currentScreen;
            if(station==null)throw new AssertionError("station not opened "+mc.player.getPosition()+" "+mc.player.openContainer.getClass().getName());
            Object saved=field(station,"savedTargets");
            saved.getClass().getMethod("save",String.class,List.class).invoke(saved,"tools",Collections.singletonList("quality.legendary.name"));
            auto=field(station,"auto");
            pressAuto(mc);
            check((boolean)field(auto,"armed"),"confirm batch "+field(auto,"state"));
            next();
        } else if(stage==10 && ticks>8) {
            capture(mc,"auto-confirm");
            pressAuto(mc);
            next();
        } else if(stage==11 && ticks>20 && !(boolean)field(auto,"running")) {
            int count=(int)field(auto,"count");
            String state=(String)field(auto,"state");
            int remain=mc.player.openContainer.getSlot(1).getStack().getCount();
            check((count==2 && state.equals("limit") || count>0 && count<=2 && state.equals("hit"))
                    && remain==7-count,"auto batch "+state+" "+count+" remaining "+remain);
            capture(mc,"auto-done");
            if(!errors.isEmpty())throw new AssertionError(errors);
            System.out.println("DROPS_SMOKE_ACTIONS_PASS");
            return true;
        }
        return false;
    }

    private void pressAuto(Minecraft mc) throws Exception {
        net.minecraft.client.gui.GuiButton button=(net.minecraft.client.gui.GuiButton)field(station,"autoButton");
        Method act=net.minecraftforge.fml.common.ObfuscationReflectionHelper.findMethod(GuiScreen.class,
                "func_146284_a",void.class,net.minecraft.client.gui.GuiButton.class);
        act.invoke(station,button);
    }
}
