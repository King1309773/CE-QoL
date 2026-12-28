package dev.rlcraftceaddons.ceqol.client.tools;

import java.io.IOException;
import dev.rlcraftceaddons.ceqol.compat.rs.TransferGuard;
import java.lang.ref.WeakReference;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.*;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.client.event.GuiContainerEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import static dev.rlcraftceaddons.ceqol.client.tools.ToolSettings.Lock.*;

public final class ItemLocks {
    private static final String STATION="com.tmtravlr.qualitytools.reforging.ContainerReforgingStation";
    private static final String GRID="com.raoulvdberge.refinedstorage.gui.grid.GuiGrid";
    static final KeyBinding KEY=new KeyBinding("ceqol.tools.lock.key",0,"ceqol.tools.category");
    private static LockBook book;
    private static String scope;
    private static boolean failed, local;
    private static java.util.UUID owner;

    static void register() {
        ClientRegistry.registerKeyBinding(KEY);
        MinecraftForge.EVENT_BUS.register(new ItemLocks());
    }

    static boolean on(ToolSettings.Lock flag) {
        return ToolSettings.live.locks.contains(ENABLED) && ToolSettings.live.locks.contains(flag);
    }

    static String text(String key,Object... args) {
        return I18n.format("ceqol.tools.lock."+key,args);
    }

    static LockBook current() { return book; }

    static void notice(String key,Object... args) {
        Minecraft mc=Minecraft.getMinecraft();
        if(mc.player!=null) ClientNotices.show(mc.player,"locks",text(key,args),true);
    }

    private static void reset() { TransferGuard.clear(); LockActions.reset(); book=null; scope=null; owner=null; failed=false; }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
        if(event.phase!=TickEvent.Phase.START) return;
        Minecraft mc=Minecraft.getMinecraft();
        if(mc.world==null || mc.player==null || !on(ENABLED)) { reset(); return; }
        boolean single=mc.isSingleplayer();
        String name=single ? mc.getIntegratedServer().getFolderName() :
                mc.getCurrentServerData()==null ? null : mc.getCurrentServerData().serverIP;
        if(name==null || name.isEmpty()) { reset(); return; }
        if(single==local && name.equals(scope) && mc.player.getUniqueID().equals(owner)) {
            LockActions.tick(mc);
            return;
        }
        reset();
        local=single;
        scope=name;
        owner=mc.player.getUniqueID();
        String id=(single?"world:":"server:")+name;
        Path dir=Loader.instance().getConfigDir().toPath().resolve("ceqol/item-locks");
        try { book=new LockBook(LockBook.path(dir,mc.player.getUniqueID().toString(),id)); }
        catch(IOException | RuntimeException ex) { failed=true; notice("loadError"); }
        if(single && book!=null) TransferGuard.publish(owner,name,book::contains);
        if(book!=null && book.readOnly()) notice("recovered");
    }

    static boolean locked(ItemStack stack) {
        return book!=null && on(ENABLED) && book.contains(stack);
    }

    static boolean deny(boolean blocked) {
        if(blocked && on(NOTIFY)) notice("blocked");
        return blocked;
    }

    private static boolean grid(GuiContainer gui) {
        return gui.getClass().getName().equals(GRID);
    }

    static ItemStack hovered(GuiContainer gui) {
        Slot slot=gui.getSlotUnderMouse();
        return slot!=null ? slot.getStack() : grid(gui) ? LockGrid.hovered(gui) : ItemStack.EMPTY;
    }

    private static void toggle(GuiContainer gui) {
        if(!on(ENABLED)) return;
        if(book==null) { notice(failed?"loadError":"unavailable"); return; }
        if(book.readOnly()) { notice("recovered"); return; }
        ItemStack stack=hovered(gui);
        if(stack.isEmpty() || stack.getItem().getRegistryName()==null) { notice("point"); return; }
        try {
            boolean added=book.toggle(stack.getItem().getRegistryName().toString(),LockBook.damage(stack),stack.getTagCompound());
            notice(added?"added":"removed");
        } catch(IOException | RuntimeException ex) { notice("error"); }
    }

    private static WeakReference<GuiScreen> inputScreen;
    private static WeakReference<GuiTextField> inputField;

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void beginFrame(GuiScreenEvent.DrawScreenEvent.Pre event) {
        inputField=null;
        inputScreen=null;
    }

    // Both focus changes and rendered fields, including overlay search boxes outside the GUI class.
    public static void observe(GuiTextField field) {
        if(!field.isFocused() || !field.getVisible() || (!on(ENABLED) && !DropShortcut.bound())) return;
        GuiScreen gui=Minecraft.getMinecraft().currentScreen;
        if(gui!=null) {
            inputScreen=new WeakReference<>(gui);
            inputField=new WeakReference<>(field);
        }
    }

    static boolean typing(GuiScreen gui) {
        GuiTextField field=inputField==null?null:inputField.get();
        return field!=null && inputScreen.get()==gui && field.isFocused() && field.getVisible();
    }

    public static void closeFromKey(EntityPlayerSP player) {
        if(on(OUTSIDE) && player.isEntityAlive() && locked(player.inventory.getItemStack())) {
            if(on(NOTIFY)) notice("putBack");
            return;
        }
        player.closeScreen();
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void key(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        if(!on(ENABLED) || KEY.getKeyCode()==0 || !(event.getGui() instanceof GuiContainer) || !Keyboard.getEventKeyState() || Keyboard.isRepeatEvent()) return;
        if(KEY.isActiveAndMatches(Keyboard.getEventKey()) && !typing(event.getGui())) {
            event.setCanceled(true);
            toggle((GuiContainer)event.getGui());
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void mouse(GuiScreenEvent.MouseInputEvent.Pre event) {
        if(on(ENABLED) && event.getGui() instanceof GuiContainer && Mouse.getEventButton()>=0 && Mouse.getEventButtonState()
                && KEY.isActiveAndMatches(Mouse.getEventButton()-100) && !typing(event.getGui())) {
            event.setCanceled(true);
            toggle((GuiContainer)event.getGui());
        }
    }

    // Entry guards run before client prediction and before any server request.
    public static ItemStack empty() { return ItemStack.EMPTY; }
    public static net.minecraft.util.EnumHand mainHand() { return net.minecraft.util.EnumHand.MAIN_HAND; }

    public static boolean prevent(net.minecraft.util.EnumHand hand) {
        return on(PREVENT) && LockActions.prevent(Minecraft.getMinecraft().player,hand);
    }

    public static net.minecraft.util.EnumActionResult refused() {
        return net.minecraft.util.EnumActionResult.FAIL;
    }

    public static boolean drop(boolean all) {
        if(!on(all?STACK:DROP) && !DropTosses.enabled()) return false;
        EntityPlayer player=Minecraft.getMinecraft().player;
        if(player==null) return false;
        ItemStack held=player.getHeldItemMainhand();
        if(on(all?STACK:DROP) && deny(locked(held))) return true;
        DropTosses.record(player,held);
        return false;
    }

    static ItemStack at(Container container,int index) {
        return index>=0 && index<container.inventorySlots.size()?container.getSlot(index).getStack():ItemStack.EMPTY;
    }

    public static boolean click(int index,int button,ClickType type,EntityPlayer player) {
        boolean guarding=book!=null && !book.empty() && on(ENABLED);
        if(player==null || !guarding && !DropTosses.enabled()) return false;
        Container box=player.openContainer;
        if(box==null) return false;
        ItemStack cursor=player.inventory.getItemStack();
        if(type==ClickType.THROW && index>=0 || index==-999 && type==ClickType.PICKUP) {
            ItemStack thrown=index==-999?cursor:at(box,index);
            if(guarding && on(index==-999?OUTSIDE:button==0?DROP:STACK) && deny(locked(thrown))) return true;
            DropTosses.record(player,thrown);
            return false;
        }
        if(!guarding) return false;
        if(on(FOLLOW) && index==2 && box instanceof ContainerRepair && (type==ClickType.PICKUP
                || type==ClickType.QUICK_MOVE || type==ClickType.SWAP)) LockActions.anvil(box,player);
        // Vanilla may drop the displaced stack if a limited slot splits the hotbar stack.
        if(type==ClickType.SWAP && index>=0 && index<box.inventorySlots.size() && button>=0 && button<9
                && (on(DROP) || on(STACK)) && locked(at(box,index))) {
            ItemStack incoming=player.inventory.getStackInSlot(button);
            Slot slot=box.getSlot(index);
            if(!incoming.isEmpty() && incoming.getCount()>slot.getItemStackLimit(incoming)
                    && slot.isItemValid(incoming)) return deny(true);
        }
        boolean station=on(MATERIAL) && box.getClass().getName().equals(STATION);
        if(type==ClickType.QUICK_MOVE && (on(QUICK) || station && index>1 || on(NETWORK) && box.getClass().getName().startsWith("com.raoulvdberge.refinedstorage.container.ContainerGrid")))
            return deny(locked(at(box,index)));
        if(station && index==1) {
            if(type==ClickType.SWAP && button>=0 && button<9)
                return deny(locked(player.inventory.getStackInSlot(button)));
            if(type==ClickType.PICKUP || type==ClickType.QUICK_CRAFT) return deny(locked(cursor));
        }
        return false;
    }

    public static boolean material(ItemStack stack) { return on(MATERIAL) && deny(locked(stack)); }
    public static boolean station() {
        EntityPlayer player=Minecraft.getMinecraft().player;
        return player!=null && player.openContainer!=null && material(at(player.openContainer,1));
    }
    public static boolean trash(ItemStack stack) { return on(TRASH) && deny(locked(stack)); }
    public static boolean trashSlot(Container container,int index,boolean all) {
        if(!on(TRASH) || container==null || index<0) return false;
        ItemStack target=at(container,index);
        if(target.isEmpty()) return false;
        if(trash(target)) return true;
        if(all) for(Slot slot:container.inventorySlots) {
            ItemStack other=slot.getStack();
            if(!other.isEmpty() && ItemStack.areItemsEqualIgnoreDurability(other,target) && trash(other)) return true;
        }
        return false;
    }

    public static void sendGrid(SimpleNetworkWrapper channel,IMessage message) {
        if(on(NETWORK) && book!=null && !book.empty()) {
            if(on(SMART) && LockGrid.smart(message)) return;
            if(deny(LockGrid.block(message))) return;
        }
        channel.sendToServer(message);
    }

    @SubscribeEvent public void draw(GuiContainerEvent.DrawForeground event) {
        if(!on(ICON) || book==null || book.empty()) return;
        GuiContainer gui=event.getGuiContainer();
        drawing=false;
        try {
            for(Slot slot:gui.inventorySlots.inventorySlots)
                if(slot.isEnabled() && locked(slot.getStack())) icon(slot.xPos,slot.yPos);
            if(grid(gui)) LockGrid.draw(gui);
        } finally {
            if(drawing) {
                drawing=false;
                try { Tessellator.getInstance().draw(); }
                finally { GlStateManager.enableTexture2D(); GlStateManager.color(1,1,1,1); }
            }
        }
    }

    // Start lazily: no GL changes when the visible slots contain no locked items.
    private static boolean drawing;
    static void icon(int x,int y) {
        if(!drawing) {
            Tessellator.getInstance().getBuffer().begin(7,DefaultVertexFormats.POSITION_COLOR);
            GlStateManager.disableTexture2D();
            drawing=true;
        }
        rect(x+1,y,x+6,y+5,0x382607);
        rect(x+2,y+1,x+5,y+4,0xffeb9a);
        rect(x+3,y+2,x+4,y+4,0x382607);
        rect(x,y+3,x+7,y+9,0x382607);
        rect(x+1,y+4,x+6,y+8,0xffc438);
        rect(x+3,y+5,x+4,y+7,0x543407);
    }

    private static void rect(int x,int y,int right,int bottom,int rgb) {
        BufferBuilder buf=Tessellator.getInstance().getBuffer();
        int r=rgb>>16,g=rgb>>8&255,b=rgb&255;
        buf.pos(x,bottom,310).color(r,g,b,255).endVertex();
        buf.pos(right,bottom,310).color(r,g,b,255).endVertex();
        buf.pos(right,y,310).color(r,g,b,255).endVertex();
        buf.pos(x,y,310).color(r,g,b,255).endVertex();
    }
}
