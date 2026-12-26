package dev.rlcraftceaddons.ceqol.client.tools;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.fml.common.eventhandler.*;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import static dev.rlcraftceaddons.ceqol.client.tools.DropOptions.*;
import static dev.rlcraftceaddons.ceqol.client.tools.DropScreen.tr;

/** GUI-only list edits. No clicks, network packets or changes to the held stack. */
public final class DropShortcut {
    static KeyBinding key;
    private static Function<GuiScreen,ItemStack> viewer=screen->null;
    private static Supplier<Collection<ItemStack>> stacks=Collections::emptyList;
    private WeakReference<GuiScreen> owner=new WeakReference<>(null);
    private String message;
    private long until;
    private final DropEdits edits=new DropEdits();
    private String lastAdded;

    static void register() {
        key=new KeyBinding(PREFIX+"key",0,"ceqol.tools.category");
        ClientRegistry.registerKeyBinding(key);
        MinecraftForge.EVENT_BUS.register(new DropShortcut());
    }
    static boolean bound() { return key!=null && key.getKeyCode()!=0; }
    public static void viewer(Function<GuiScreen,ItemStack> source) {
        viewer=source;
        DropHealth.viewerReady=true;
        DropHealth.hoverFailed=false;
        DropCatalogCache.INSTANCE.invalidate();
    }
    public static void ingredients(Supplier<Collection<ItemStack>> source) {
        stacks=source;
        DropHealth.variantsFailed=false;
        DropCatalogCache.INSTANCE.invalidate();
    }
    public static void unavailableIngredients() {
        stacks=null;
        DropHealth.variantsFailed=true;
        DropCatalogCache.INSTANCE.invalidate();
    }

    static Collection<ItemStack> variants() {
        if(stacks==null) return Collections.emptyList();
        try {
            // Copy inside the guard as some viewers expose a live or lazily evaluated collection.
            List<ItemStack> copy=new ArrayList<>(stacks.get());
            DropHealth.variantsFailed=false;
            return copy;
        } catch(RuntimeException | LinkageError unavailable) {
            DropHealth.variantsFailed=true;
            return Collections.emptyList();
        }
    }

    static boolean add(DropOptions options, ItemStack stack) {
        return edit(options,stack,false);
    }

    static boolean edit(DropOptions options,ItemStack stack,boolean remove) {
        String id=ItemIdentity.id(stack);
        if(id==null) throw new IllegalArgumentException("No registered item");
        if(stack.getItem()==Items.ENCHANTED_BOOK) {
            Set<String> ids=new LinkedHashSet<>();
            for(Map.Entry<Enchantment,Integer> entry:EnchantmentHelper.getEnchantments(stack).entrySet()) {
                Enchantment enchant=entry.getKey();
                if(enchant==null || enchant.getRegistryName()==null) continue;
                String name=enchant.getRegistryName().toString();
                if(!remove || entry.getValue()>=options.detail(Rule.BOOKS,name).level) ids.add(name);
            }
            if(ids.isEmpty() && !remove) throw new IllegalArgumentException("No stored enchantments");
            return change(options,Rule.BOOKS,ids,remove);
        }
        if(remove && !options.detail(Rule.ITEMS,id).accepts(stack)) return false;
        return change(options,Rule.ITEMS,Collections.singleton(id),remove);
    }

    private static boolean change(DropOptions options,Rule rule,Collection<String> ids,boolean remove) {
        if(!remove) return options.add(rule,ids);
        Set<String> next=new LinkedHashSet<>(options.rules.get(rule));
        if(!next.removeAll(ids)) return false;
        options.set(rule,String.join(",",next));
        return true;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void star(net.minecraftforge.event.entity.player.ItemTooltipEvent e) {
        if(Minecraft.getMinecraft().player!=null) mark(edits.preview(),e.getItemStack(),e.getToolTip());
    }

    static void mark(DropOptions options,ItemStack stack,List<String> lines) {
        if(!options.on(Flag.ENABLED) || !options.extras.contains(Extra.STAR) || lines.isEmpty()) return;
        if(!lines.get(0).endsWith(" §6★§r") && options.matches(stack))
            lines.set(0,lines.get(0)+" §6★§r");
    }

    @SubscribeEvent(priority=EventPriority.HIGH)
    public void keyboard(GuiScreenEvent.KeyboardInputEvent.Pre e) {
        if(bound() && Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent())
            handle(e,Keyboard.getEventKey());
    }

    @SubscribeEvent(priority=EventPriority.HIGH)
    public void mouse(GuiScreenEvent.MouseInputEvent.Pre e) {
        if(bound() && Mouse.getEventButton()>=0 && Mouse.getEventButtonState())
            handle(e,Mouse.getEventButton()-100);
    }

    private void handle(GuiScreenEvent e,int code) {
        GuiScreen screen=e.getGui();
        if(key.getKeyCode()!=code || !key.getKeyConflictContext().isActive()) return;
        KeyModifier mod=key.getKeyModifier();
        boolean usesShift=mod==KeyModifier.SHIFT || code==Keyboard.KEY_LSHIFT || code==Keyboard.KEY_RSHIFT;
        boolean remove=usesShift?GuiScreen.isCtrlKeyDown():GuiScreen.isShiftKeyDown();
        if(!(remove && mod==KeyModifier.NONE) && !key.isActiveAndMatches(code)) return;
        if(Minecraft.getMinecraft().player==null
                || ItemLocks.typing(screen) || screen instanceof DropScreen || screen instanceof DropPicker
                || screen instanceof DropGroups || screen instanceof DropRuleScreen) return;
        ItemStack stack;
        try {
            stack=viewer.apply(screen);
            DropHealth.hoverFailed=false;
            if(stack==null && screen instanceof GuiContainer) stack=ItemLocks.hovered((GuiContainer)screen);
        } catch(RuntimeException | LinkageError incompatible) { DropHealth.hoverFailed=true;return; }
        if(stack==null || stack.isEmpty()) return;
        e.setCanceled(true);
        try {
            if(edits.change(stack,remove)) {
                lastAdded=remove?tr("removed"):stack.getItem()==Items.ENCHANTED_BOOK?tr("addedBook"):tr("added",stack.getDisplayName());
                message=tr("pending");
            } else message=tr(remove?"notListed":"duplicate");
        } catch(RuntimeException | LinkageError invalid) {
            message=tr("cannotAdd");
        }
        owner=new WeakReference<>(screen);
        until=Minecraft.getSystemTime()+2200;
    }

    private void flush(boolean leaving) {
        if(!edits.pending()) return;
        try {
            int count=edits.flush();
            message=count==1?lastAdded:tr("batch",count);
            if(!ToolSettings.live.drops.on(Flag.ENABLED)) message+="  "+tr("off");
        } catch(IOException | RuntimeException failure) {
            message=tr("saveError");
            if(leaving && Minecraft.getMinecraft().player!=null)
                ClientNotices.show(Minecraft.getMinecraft().player,"drops",message,true);
        }
        until=Minecraft.getSystemTime()+2200;
    }

    @SubscribeEvent public void open(GuiOpenEvent event) { flush(true); }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
        if(event.phase!=TickEvent.Phase.END || !edits.pending()) return;
        boolean leaving=owner.get()!=Minecraft.getMinecraft().currentScreen;
        if(leaving || edits.due()) flush(leaving);
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void render(GuiScreenEvent.DrawScreenEvent.Post e) {
        if(owner.get()!=e.getGui() || Minecraft.getSystemTime()>=until) return;
        GuiScreen screen=e.getGui();
        net.minecraft.client.gui.FontRenderer font=Minecraft.getMinecraft().fontRenderer;
        String text=dev.rlcraftceaddons.ceqol.client.ConfigButton.fit(font,message,screen.width-20);
        int center=screen.width/2, half=font.getStringWidth(text)/2+5;
        net.minecraft.client.gui.Gui.drawRect(center-half,4,center+half,19,0xDF181818);
        screen.drawCenteredString(font,text,center,7,0xFFFFFF);
    }
}
