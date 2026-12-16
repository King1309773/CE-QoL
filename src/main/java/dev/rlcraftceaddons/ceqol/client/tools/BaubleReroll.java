package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import dev.rlcraftceaddons.ceqol.config.Feature;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** Overlay stays in the native container. Only the original single-roll action sends a request. */
public final class BaubleReroll extends Gui {
    private static final String GUI="cursedflames.bountifulbaubles.block.GuiReforger";
    private static final String ROOT="cursedflames.bountifulbaubles.";
    private static final int LESS=100, MORE=101, BACK=102, SAVE=103, START=104;
    private GuiContainer gui;
    private GuiButton nativeButton,open;
    private Method send,xp;
    private final List<String> choices=new ArrayList<>();
    private final List<GuiButton> controls=new ArrayList<>();
    private final Set<String> goals=new LinkedHashSet<>();
    private int limit, left, top, span, bottom;
    private ItemStack before=ItemStack.EMPTY;
    private boolean selecting;
    private BaubleRoll roll;

    private static String tr(String key,Object... args) { return I18n.format("ceqol.bb."+key,args); }
    private static String name(String id) { return I18n.format("bountifulbaubles.modifier."+id+".name"); }
    private ItemStack stack() { return gui.inventorySlots.getSlot(0).getStack(); }
    private static String modifier(ItemStack item) { return item.getTagCompound().getString("baubleModifier"); }
    private static int price(ItemStack item) { return item.getTagCompound().getInteger("reforgeCost"); }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void init(GuiScreenEvent.InitGuiEvent.Post e) {
        if (gui!=null) reset();
        if (!Feature.BAUBLE_REROLL.enabled() || !GUI.equals(e.getGui().getClass().getName())) return;
        GuiContainer station=(GuiContainer)e.getGui();
        GuiButton button=null;
        for (GuiButton b:e.getButtonList()) if (b.id==0) button=b;
        if (button==null) return;
        try {
            try { send=station.getClass().getDeclaredMethod("func_146284_a",GuiButton.class); }
            catch (NoSuchMethodException missing) { send=station.getClass().getDeclaredMethod("actionPerformed",GuiButton.class); }
            send.setAccessible(true);
            xp=Class.forName(ROOT+"util.XpUtil").getMethod("getPlayerXP",net.minecraft.entity.player.EntityPlayer.class);
            Class<?> type=Class.forName(ROOT+"baubleeffect.EnumBaubleModifier");
            choices.clear();
            for (Object value:type.getEnumConstants()) choices.add((String)type.getField("name").get(value));
            if (choices.isEmpty() || choices.size()>20) return;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError incompatible) { return; }
        gui=station;
        nativeButton=button;
        // GuiReforger sends a roll for *any* button. Keep the overlay out of its button list.
        e.getButtonList().removeIf(b->b.id=="auto_reforging".hashCode());
        open=new ConfigButton(0,gui.getGuiLeft()+6,gui.getGuiTop()+62,82,15,tr("open"));
    }

    private void reset() {
        gui=null; open=null; nativeButton=null; selecting=false; roll=null;
        controls.clear(); before=ItemStack.EMPTY;
    }

    private boolean valid(ItemStack item) {
        NBTTagCompound tag=item.getTagCompound();
        return !item.isEmpty() && item.getCount()==1 && item.getMaxStackSize()==1 && tag!=null
                && tag.hasKey("reforgeCost",3) && price(item)>=0 && choices.contains(modifier(item));
    }

    private boolean sameItem() {
        ItemStack now=stack();
        if (!valid(now) || !now.isItemEqual(before)) return false;
        NBTTagCompound a=now.getTagCompound().copy(), b=before.getTagCompound().copy();
        for (String key:new String[]{"baubleModifier","reforgeCost"}) { a.removeTag(key); b.removeTag(key); }
        return a.equals(b);
    }

    private boolean ready(Minecraft mc) {
        return gui!=null && gui==mc.currentScreen && mc.player!=null && mc.player.isEntityAlive()
                && mc.player.openContainer==gui.inventorySlots && Feature.BAUBLE_REROLL.enabled();
    }

    private void select() {
        if (!valid(stack()) || gui.width<222 || gui.height<168) return;
        before=stack().copy();
        selecting=true;
        goals.clear();
        goals.addAll(ToolSettings.live.rollTargets);
        goals.retainAll(choices);
        limit=ToolSettings.live.rollLimit;
        layout();
    }

    private void layout() {
        controls.clear();
        span=Math.min(372,gui.width-12);
        left=(gui.width-span)/2;
        int row=Math.min(22,(gui.height-82)/5);
        int total=5*row+78;
        top=(gui.height-total)/2;
        int cell=(span-8)/4;
        for (int i=0;i<choices.size();i++) {
            String id=choices.get(i);
            controls.add(new ConfigButton(i,left+5+(i%4)*cell,top+23+(i/4)*row,cell-2,row-1,name(id)).toggle(goals.contains(id)));
        }
        bottom=top+5*row+24;
        controls.add(new ConfigButton(LESS,left+5,bottom,22,17,"-"));
        controls.add(new ConfigButton(MORE,left+span-27,bottom,22,17,"+"));
        int third=(span-8)/3;
        controls.add(new ConfigButton(BACK,left+5,bottom+22,third-2,18,I18n.format("gui.cancel")));
        controls.add(new ConfigButton(SAVE,left+5+third,bottom+22,third-2,18,tr("save")));
        controls.add(new ConfigButton(START,left+5+third*2,bottom+22,third-2,18,tr("start")).primary());
        for (GuiButton b:controls) {
            if (b.id==START || b.id==SAVE) b.enabled=!goals.isEmpty();
            if (b.id==LESS) b.enabled=limit>1;
            if (b.id==MORE) b.enabled=limit<64;
        }
    }

    private void action(int id) {
        if (id==BACK) { selecting=false; return; }
        if (id==LESS || id==MORE) {
            limit=Math.max(1,Math.min(64,limit+(id==LESS?-1:1)*(GuiScreen.isShiftKeyDown()?8:1)));
        } else if (id<choices.size()) {
            String key=choices.get(id);
            if (!goals.remove(key)) goals.add(key);
        } else if ((id==START || id==SAVE) && !goals.isEmpty()) {
            if (!ItemStack.areItemStacksEqual(before,stack())) { stop("changed"); return; }
            ToolSettings t=ToolSettings.live.copy();
            if (!t.rollTargets.equals(goals) || t.rollLimit!=limit) {
                t.rollTargets.clear(); t.rollTargets.addAll(goals); t.rollLimit=limit;
                try { t.save(); }
                catch (IOException | RuntimeException ex) { stop("error"); return; }
            }
            selecting=false;
            if (id==START) roll=new BaubleRoll(goals,limit);
            return;
        }
        layout();
    }

    private void stop(String reason) {
        String message="hit".equals(reason) ? tr("hit",name(modifier(stack()))) : tr(reason);
        Minecraft mc=Minecraft.getMinecraft();
        if (mc.player!=null) mc.player.sendStatusMessage(new TextComponentString(message),true);
        selecting=false; roll=null; before=ItemStack.EMPTY;
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
        if (gui==null || e.phase!=TickEvent.Phase.END) return;
        Minecraft mc=Minecraft.getMinecraft();
        if (!ready(mc)) { reset(); return; }
        if (roll==null) return;
        if (!sameItem() || !mc.player.inventory.getItemStack().isEmpty()) { stop("changed"); return; }
        ItemStack item=stack();
        try {
            boolean enough=mc.player.capabilities.isCreativeMode || (Integer)xp.invoke(null,mc.player)>=price(item);
            String step=roll.step(modifier(item),price(item),enough);
            if ("send".equals(step)) send.invoke(gui,nativeButton);
            else if (!"wait".equals(step)) stop(step);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) { stop("error"); }
    }

    private void click(int x,int y) {
        if (roll!=null) { stop("stopped"); return; }
        Minecraft mc=Minecraft.getMinecraft();
        if (!selecting) { if (open.mousePressed(mc,x,y)) select(); return; }
        for (GuiButton button:controls) if (button.mousePressed(mc,x,y)) { action(button.id); return; }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void mouse(GuiScreenEvent.MouseInputEvent.Pre e) {
        Minecraft mc=Minecraft.getMinecraft();
        if (gui!=e.getGui() || !ready(mc)) return;
        int x=Mouse.getEventX()*gui.width/mc.displayWidth;
        int y=gui.height-Mouse.getEventY()*gui.height/mc.displayHeight-1;
        if (selecting || roll!=null) e.setCanceled(true);
        else if (!open.mousePressed(mc,x,y) || Mouse.getEventButton()!=0) return;
        else e.setCanceled(true);
        if (Mouse.getEventButtonState() && Mouse.getEventButton()==0) click(x,y);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void key(GuiScreenEvent.KeyboardInputEvent.Pre e) {
        if (e.getGui()!=gui || (!selecting && roll==null)) return;
        e.setCanceled(true);
        if (Keyboard.getEventKeyState() && Keyboard.getEventKey()==Keyboard.KEY_ESCAPE) {
            if (roll!=null) stop("stopped");
            else selecting=false;
        }
    }

    @SubscribeEvent public void draw(GuiScreenEvent.DrawScreenEvent.Post e) {
        if (e.getGui()!=gui || !ready(Minecraft.getMinecraft())) return;
        render(e.getMouseX(),e.getMouseY());
    }

    private void render(int x,int y) {
        Minecraft mc=Minecraft.getMinecraft();
        FontRenderer font=mc.fontRenderer;
        if (!selecting) {
            open.enabled=roll!=null || (valid(stack()) && gui.width>=222 && gui.height>=168);
            open.displayString=roll==null ? tr("open") : tr("stop",roll.sent,limit);
            open.drawButton(mc,x,y,0);
            return;
        }
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(0,0,400);
            drawRect(0,0,gui.width,gui.height,0xb0000000);
            drawRect(left,top,left+span,bottom+45,0xffc6c6c6);
            String label=tr("title",name(modifier(before)),price(before));
            String title=ConfigButton.fit(font,label,span-8);
            String summary=ConfigButton.fit(font,tr("limitText",limit,goals.size()),span-60);
            font.drawString(title,(gui.width-font.getStringWidth(title))/2,top+7,0x343434);
            font.drawString(summary,(gui.width-font.getStringWidth(summary))/2,bottom+5,0x343434);
            int hover=-1;
            for (GuiButton b:controls) {
                b.drawButton(mc,x,y,0);
                if (b.isMouseOver()) hover=b.id;
            }
            if (hover>=0 && hover<choices.size()) {
                String id=choices.get(hover);
                GuiUtils.drawHoveringText(Arrays.asList(name(id),I18n.format("bountifulbaubles.modifier."+id+".info")),
                        x,y,gui.width,gui.height,Math.min(216,gui.width-8),font);
            }
        } finally { GlStateManager.popMatrix(); }
    }
}
