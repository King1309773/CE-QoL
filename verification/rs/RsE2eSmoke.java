package smoke;

import java.io.File;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import net.minecraftforge.fml.relauncher.Side;
import com.raoulvdberge.refinedstorage.RSBlocks;
import com.raoulvdberge.refinedstorage.RSItems;
import com.raoulvdberge.refinedstorage.apiimpl.API;
import com.raoulvdberge.refinedstorage.apiimpl.network.node.NetworkNodeGrid;
import com.raoulvdberge.refinedstorage.api.network.grid.GridType;
import com.raoulvdberge.refinedstorage.api.storage.disk.IStorageDisk;
import com.raoulvdberge.refinedstorage.api.storage.disk.IStorageDiskManager;
import com.raoulvdberge.refinedstorage.api.util.Action;
import com.raoulvdberge.refinedstorage.api.util.StackListEntry;
import com.raoulvdberge.refinedstorage.block.BlockController;
import com.raoulvdberge.refinedstorage.block.BlockGrid;
import com.raoulvdberge.refinedstorage.block.enums.ControllerType;
import com.raoulvdberge.refinedstorage.container.ContainerGrid;
import com.raoulvdberge.refinedstorage.tile.TileController;
import com.raoulvdberge.refinedstorage.tile.TileDiskDrive;
import com.raoulvdberge.refinedstorage.tile.grid.TileGrid;

/**
 * Isolated single-player benchmark. Uses actual RS controller, disk and crafting grid,
 * actual JEI/HEI recipe screen mouse click and client/server packets.
 * Synthetic warehouse contents are prepared outside the timed interval.
 */
@Mod(modid="rs_e2e_smoke", name="RS actual grid benchmark", version="test", clientSideOnly=true,
        dependencies="required-after:refinedstorage;required-after:jei;after:ceqol")
public final class RsE2eSmoke {
    private static final int WARMUPS=8, SAMPLES=20;
    private static final BlockPos CONTROL=new BlockPos(0,4,0), GRID=new BlockPos(1,4,0), DRIVE=new BlockPos(-1,4,0);
    private static final String[] SCENARIOS={"normal", "eight_quality_nbt_hit", "eight_quality_nbt_all_missing", "all_item_missing"};
    private static final int[] SIZES={500,5000,50000};
    private static final SimpleNetworkWrapper CHANNEL=NetworkRegistry.INSTANCE.newSimpleChannel("rs_e2e_test");
    private static final AtomicReference<Throwable> FAILURE=new AtomicReference<>();
    private static volatile long handlerStarted, handlerElapsed;
    private static volatile int handlerSequence, requestedSequence, ackReceived, ackSent;
    private static volatile boolean measuring, serverReady, sampleCleared;
    private static volatile int serverTicks;
    private static TileController controller;
    private static TileDiskDrive drive;
    private static NetworkNodeGrid grid;
    private static EntityPlayerMP serverPlayer;
    private static IStorageDisk<ItemStack> disk;
    private static UUID diskId;
    private final Minecraft mc=Minecraft.getMinecraft();
    private boolean launched, finished;
    private int state, scenario, size, iteration=-WARMUPS, frameCounter;
    private long stateAt=System.nanoTime(), startAt=System.nanoTime(), clickAt, clientReadyAt;
    private final long[] total=new long[SAMPLES], handlers=new long[SAMPLES];
    private Object recipesGui;
    private GuiButton transferButton;
    private Method mouseClick;
    private int baselineCount;
    private long baselineStored;

    @Mod.EventHandler public void init(FMLInitializationEvent event) {
        CHANNEL.registerMessage(AckHandler.class,Ack.class,0,Side.CLIENT);
        MinecraftForge.EVENT_BUS.register(this);
        System.out.println("RS_E2E_INIT samples="+SAMPLES+" warmups="+WARMUPS+" environment="+System.getProperty("rs.e2e.label","stock-jei"));
    }
    public static void handlerStart() {
        if(measuring) { handlerStarted=System.nanoTime(); handlerSequence=requestedSequence; }
    }
    public static void handlerEnd() {
        if(measuring && handlerSequence==requestedSequence) handlerElapsed=System.nanoTime()-handlerStarted;
    }
    @SubscribeEvent public void serverTick(TickEvent.ServerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END) return;
        serverTicks++;
        // At tick END ordinary container updates have been sent. This marker also
        // makes a no-op/all-missing response observable without pretending a changed slot exists.
        if(measuring && handlerElapsed>0 && handlerSequence>ackSent && serverPlayer!=null) {
            ackSent=handlerSequence;
            CHANNEL.sendTo(new Ack(handlerSequence),serverPlayer);
        }
    }
    @SubscribeEvent public void render(TickEvent.RenderTickEvent event) {
        if(event.phase!=TickEvent.Phase.END || finished) return;
        try {
            if(FAILURE.get()!=null) throw new AssertionError("Server test task failed",FAILURE.get());
            if(System.nanoTime()-startAt>900_000_000_000L) throw new AssertionError("Whole benchmark timeout");
            if(System.nanoTime()-stateAt>90_000_000_000L) throw new AssertionError("State timeout state="+state+" scenario="+SCENARIOS[scenario]+" size="+SIZES[size]);
            step();
        } catch(Throwable error) { fail(error); }
    }
    private void step() throws Exception {
        if(state==0) {
            if(!(mc.currentScreen instanceof GuiMainMenu) || launched) return;
            launched=true;
            File saves=new File(mc.gameDir,"saves");
            String worldName="rs-e2e-"+Long.toHexString(System.currentTimeMillis());
            System.out.println("RS_E2E_WORLD "+new File(saves,worldName).getAbsolutePath());
            WorldSettings settings=new WorldSettings(7231147L,GameType.CREATIVE,false,false,WorldType.FLAT);
            settings.setGeneratorOptions("3;minecraft:bedrock;1;");
            transition(1);
            mc.launchIntegratedServer(worldName,"RS isolated benchmark",settings);
            return;
        }
        if(state==1) {
            if(mc.world==null || mc.player==null || mc.getIntegratedServer()==null) return;
            mc.gameSettings.pauseOnLostFocus=false;
            serverTask(()-> {
                WorldServer world=mc.getIntegratedServer().getWorld(0);
                serverPlayer=mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
                world.getGameRules().setOrCreateGameRule("doMobSpawning","false");
                world.getGameRules().setOrCreateGameRule("randomTickSpeed","0");
                serverPlayer.capabilities.isFlying=true;
                serverPlayer.connection.setPlayerLocation(2.5,6,3.5,180,30);
                world.setBlockState(CONTROL,RSBlocks.CONTROLLER.getDefaultState().withProperty(BlockController.TYPE,ControllerType.CREATIVE),3);
                world.setBlockState(GRID,RSBlocks.GRID.getDefaultState().withProperty(BlockGrid.TYPE,GridType.CRAFTING),3);
                world.setBlockState(DRIVE,RSBlocks.DISK_DRIVE.getDefaultState(),3);
                controller=(TileController)world.getTileEntity(CONTROL);
                drive=(TileDiskDrive)world.getTileEntity(DRIVE);
                grid=((TileGrid)world.getTileEntity(GRID)).getNode();
                controller.getNodeGraph().rebuild();
                serverReady=true;
                System.out.println("RS_E2E_WORLD_READY");
            });
            transition(2);return;
        }
        if(state==2) {
            if(!serverReady || ++frameCounter<120) return;
            serverReady=false;
            serverTask(()-> {
                if(grid.getNetwork()!=controller) throw new AssertionError("Grid not on actual controller network");
                if(!controller.canRun()) throw new AssertionError("Creative controller is not running");
                prepareWarehouse();
                API.instance().getGridManager().openGrid(NetworkNodeGrid.FACTORY_ID,serverPlayer,GRID);
                serverReady=true;
            });
            transition(3);return;
        }
        if(state==3) {
            if(!serverReady || !(mc.player.openContainer instanceof ContainerGrid)) return;
            ContainerGrid container=(ContainerGrid)mc.player.openContainer;
            if(!container.getGrid().isActive() || ++frameCounter<120) return;
            if(!mc.currentScreen.getClass().getName().equals("com.raoulvdberge.refinedstorage.gui.grid.GuiGrid")) return;
            baselineCount=controller.getItemStorageCache().getList().getStacks().size();
            baselineStored=disk.getStored();
            if(baselineCount!=SIZES[size]+(scenario>=2?0:1)) throw new AssertionError("Warehouse count wrong: "+baselineCount);
            System.out.println("RS_E2E_SCENARIO_READY scenario="+SCENARIOS[scenario]+" entries="+SIZES[size]+" actualEntries="+baselineCount+" stored="+baselineStored);
            transition(4);return;
        }
        if(state==4) {
            sampleCleared=false;
            serverTask(()-> {
                InventoryCrafting matrix=grid.getCraftingMatrix();
                for(int slot=0;slot<9;slot++) {
                    ItemStack stack=matrix.getStackInSlot(slot);
                    if(!stack.isEmpty()) {
                        if(controller.insertItem(stack,stack.getCount(),Action.PERFORM)!=null) throw new AssertionError("Could not return prior matrix");
                        matrix.setInventorySlotContents(slot,ItemStack.EMPTY);
                    }
                }
                if(disk.getStored()!=baselineStored) throw new AssertionError("Stored count changed across iteration: "+disk.getStored()+" expected="+baselineStored);
                if(controller.getItemStorageCache().getList().getStacks().size()!=baselineCount) throw new AssertionError("Distinct entries changed");
                sampleCleared=true;
            });
            transition(5);return;
        }
        if(state==5) {
            if(!sampleCleared || !matrixEmpty() || ++frameCounter<4) return;
            Object runtime=Class.forName("mezz.jei.Internal").getMethod("getRuntime").invoke(null);
            Object registry=runtime.getClass().getMethod("getRecipeRegistry").invoke(runtime);
            Class<?> focusMode=Class.forName("mezz.jei.api.recipe.IFocus$Mode");
            @SuppressWarnings({"unchecked","rawtypes"}) Object output=Enum.valueOf((Class)focusMode,"OUTPUT");
            Object focus=registry.getClass().getMethod("createFocus",focusMode,Object.class).invoke(registry,output,new ItemStack(Blocks.CHEST));
            recipesGui=runtime.getClass().getMethod("getRecipesGui").invoke(runtime);
            recipesGui.getClass().getMethod("show",Class.forName("mezz.jei.api.recipe.IFocus")).invoke(recipesGui,focus);
            transition(6);return;
        }
        if(state==6) {
            if(mc.currentScreen!=recipesGui || ++frameCounter<3) return;
            Field layoutsField=recipesGui.getClass().getDeclaredField("recipeLayouts"); layoutsField.setAccessible(true);
            List<?> layouts=(List<?>)layoutsField.get(recipesGui);
            Object selected=null;
            for(Object layout:layouts) {
                Object category=layout.getClass().getMethod("getRecipeCategory").invoke(layout);
                if(!"minecraft.crafting".equals(category.getClass().getMethod("getUid").invoke(category))) continue;
                Object group=layout.getClass().getMethod("getItemStacks").invoke(layout);
                Map<?,?> ingredients=(Map<?,?>)group.getClass().getMethod("getGuiIngredients").invoke(group);
                int planks=0;
                for(Object ingredient:ingredients.values()) {
                    Class<?> it=Class.forName("mezz.jei.api.gui.IGuiIngredient");
                    if(!(Boolean)it.getMethod("isInput").invoke(ingredient)) continue;
                    List<?> alternatives=(List<?>)it.getMethod("getAllIngredients").invoke(ingredient);
                    if(!alternatives.isEmpty() && ((ItemStack)alternatives.get(0)).getItem()==net.minecraft.item.Item.getItemFromBlock(Blocks.PLANKS)) planks++;
                }
                if(planks==8) {selected=layout;break;}
            }
            if(selected==null) throw new AssertionError("8-plank chest recipe not on actual JEI page");
            transferButton=(GuiButton)selected.getClass().getMethod("getRecipeTransferButton").invoke(selected);
            if(!transferButton.enabled || !transferButton.visible) throw new AssertionError("Actual + button disabled");
            mouseClick=findMethod(recipesGui.getClass(),new String[]{"mouseClicked","func_73864_a"},int.class,int.class,int.class);
            requestedSequence++; handlerElapsed=0; handlerStarted=0; clientReadyAt=0; measuring=true;
            clickAt=System.nanoTime();
            mouseClick.invoke(recipesGui,transferButton.x+transferButton.width/2,transferButton.y+transferButton.height/2,0);
            transition(7);return;
        }
        if(state==7) {
            if(ackReceived<requestedSequence) return;
            if(mc.currentScreen==null || !mc.currentScreen.getClass().getName().equals("com.raoulvdberge.refinedstorage.gui.grid.GuiGrid")) throw new AssertionError("Click did not return to real grid GUI");
            if(clientReadyAt==0) clientReadyAt=System.nanoTime();
            checkResult();
            long elapsed=clientReadyAt-clickAt;
            if(handlerSequence!=requestedSequence || handlerElapsed<=0) throw new AssertionError("Timing hook did not execute");
            if(iteration>=0) { total[iteration]=elapsed;handlers[iteration]=handlerElapsed; }
            System.out.printf(Locale.ROOT,"RS_E2E_SAMPLE scenario=%s entries=%d sample=%d total_ms=%.3f handler_ms=%.3f seq=%d%n",SCENARIOS[scenario],SIZES[size],iteration,elapsed/1e6,handlerElapsed/1e6,requestedSequence);
            measuring=false;
            if(++iteration<SAMPLES) {transition(4);return;}
            report();
            iteration=-WARMUPS;
            if(++scenario==SCENARIOS.length) {scenario=0;size++;}
            if(size==SIZES.length) {
                finished=true;
                System.out.println("RS_E2E_COMPLETE actual_world=true actual_controller=true actual_disk=true actual_jei_mouse_click=true actual_packets=true scenarios=12 correctness=true endpoint=render_after_server_tick_ack");
                mc.shutdown();return;
            }
            serverReady=false;
            serverTask(()-> {prepareWarehouse();serverReady=true;});
            transition(3);
        }
    }
    private static void prepareWarehouse() {
        // Caller runs only on the integrated server thread while no timed request is in flight.
        RsE2eSmoke test=INSTANCE;
        if(test==null) throw new AssertionError("Benchmark instance missing");
        for(int slot=0;slot<9;slot++) grid.getCraftingMatrix().setInventorySlotContents(slot,ItemStack.EMPTY);
        drive.getNode().getDisks().extractItem(0,1,false);
        IStorageDiskManager manager=API.instance().getStorageDiskManager(serverPlayer.world);
        if(diskId!=null) manager.remove(diskId);
        diskId=UUID.randomUUID();
        disk=API.instance().createDefaultItemDisk(serverPlayer.world,-1);
        manager.set(diskId,disk);
        for(int i=0;i<SIZES[test.size];i++) {
            ItemStack stack;
            if(test.scenario==1 || test.scenario==2) {
                stack=qualityPlank();
                stack.getTagCompound().setInteger("WrongRecipeVariant",i);
            } else {
                stack=new ItemStack(Items.PAPER);
                NBTTagCompound tag=new NBTTagCompound();tag.setInteger("WarehouseEntry",i);stack.setTagCompound(tag);
            }
            if(disk.insert(stack,1,Action.PERFORM)!=null) throw new AssertionError("Test disk rejected contents");
        }
        if(test.scenario<2 && disk.insert(test.scenario==1?qualityPlank():new ItemStack(Blocks.PLANKS),4096,Action.PERFORM)!=null) throw new AssertionError("Could not store valid recipe ingredients");
        ItemStack diskStack=new ItemStack(RSItems.STORAGE_DISK,1,4);
        RSItems.STORAGE_DISK.setId(diskStack,diskId);
        if(!drive.getNode().getDisks().insertItem(0,diskStack,false).isEmpty()) throw new AssertionError("Disk drive rejected initialized real disk");
        controller.getItemStorageCache().invalidate();
        manager.markForSaving();
    }
    private static RsE2eSmoke INSTANCE;
    public RsE2eSmoke() { INSTANCE=this; }
    private static ItemStack qualityPlank() {
        ItemStack stack=new ItemStack(Blocks.PLANKS);
        NBTTagCompound root=new NBTTagCompound(), quality=new NBTTagCompound();
        quality.setString("Name","quality.legendary.name");root.setTag("Quality",quality);stack.setTagCompound(root);
        return stack;
    }
    private InventoryCrafting clientMatrix() {
        if(!(mc.player.openContainer instanceof ContainerGrid)) throw new AssertionError("Real client ContainerGrid no longer open");
        return ((ContainerGrid)mc.player.openContainer).getGrid().getCraftingMatrix();
    }
    private boolean matrixEmpty() {
        InventoryCrafting matrix=clientMatrix();
        for(int i=0;i<9;i++) if(!matrix.getStackInSlot(i).isEmpty()) return false;
        return true;
    }
    private void checkResult() {
        InventoryCrafting matrix=clientMatrix();
        int filled=0;
        for(int i=0;i<9;i++) {
            ItemStack stack=matrix.getStackInSlot(i);
            if(i==4 || scenario>=2) {if(!stack.isEmpty())throw new AssertionError("Unexpected filled slot "+i+": "+stack);continue;}
            ItemStack expected=scenario==1?qualityPlank():new ItemStack(Blocks.PLANKS);
            if(!ItemStack.areItemStacksEqual(stack,expected)) throw new AssertionError("Wrong ingredient/quality/count at slot "+i+": "+stack);
            filled++;
        }
        if(filled!=(scenario>=2?0:8))throw new AssertionError("Filled slots count mismatch");
        if(disk.getStored()!=baselineStored-filled)throw new AssertionError("Material conservation failed");
        if(scenario==1 || scenario==2) {
            int wrong=0;
            for(StackListEntry<ItemStack> entry:disk.getEntries()) {
                if(entry.getStack().getTagCompound()!=null && entry.getStack().getTagCompound().hasKey("WrongRecipeVariant")) {
                    wrong++;
                    if(entry.getCount()!=1)throw new AssertionError("Incompatible variant was consumed");
                }
            }
            if(wrong!=SIZES[size])throw new AssertionError("Incompatible variant count changed");
        }
    }
    private void report() {
        long[] a=total.clone(),b=handlers.clone();Arrays.sort(a);Arrays.sort(b);
        System.out.printf(Locale.ROOT,"RS_E2E_RESULT scenario=%s entries=%d samples=%d warmups=%d total_p50_ms=%.3f total_p95_ms=%.3f handler_p50_ms=%.3f handler_p95_ms=%.3f correctness=true%n",SCENARIOS[scenario],SIZES[size],SAMPLES,WARMUPS,a[SAMPLES/2]/1e6,a[(int)Math.ceil(SAMPLES*.95)-1]/1e6,b[SAMPLES/2]/1e6,b[(int)Math.ceil(SAMPLES*.95)-1]/1e6);
    }
    private void transition(int next) {state=next;stateAt=System.nanoTime();frameCounter=0;}
    private void serverTask(Runnable task) {mc.getIntegratedServer().addScheduledTask(()->{try{task.run();}catch(Throwable error){FAILURE.compareAndSet(null,error);}});}
    private static Method findMethod(Class<?> type,String[] names,Class<?>...types) throws Exception {
        for(Class<?> c=type;c!=null;c=c.getSuperclass()) for(String name:names) try {Method m=c.getDeclaredMethod(name,types);m.setAccessible(true);return m;}catch(NoSuchMethodException ignored){}
        throw new NoSuchMethodException(Arrays.toString(names));
    }
    private void fail(Throwable error) {finished=true;measuring=false;error.printStackTrace();System.out.println("RS_E2E_FAILED state="+state);mc.shutdown();}
    public static final class Ack implements IMessage {
        private int sequence;public Ack(){}Ack(int sequence){this.sequence=sequence;}
        public void toBytes(ByteBuf buf){buf.writeInt(sequence);}public void fromBytes(ByteBuf buf){sequence=buf.readInt();}
    }
    public static final class AckHandler implements IMessageHandler<Ack,IMessage> {
        public IMessage onMessage(Ack message,MessageContext context) {
            Minecraft.getMinecraft().addScheduledTask(()->ackReceived=message.sequence);return null;
        }
    }
}
