package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Mouse;

public final class LongTooltips {
    private static final ClientTools.Owner BLUE = new ClientTools.Owner("bluesclient",
            "com.blue.bluesclient.config.BCConfig","ToolTipScroller");
    private static GuiScreen screen;
    private static ItemStack last=ItemStack.EMPTY;
    private static int mouseX,mouseY,offset,limit;
    private static boolean drawn;

    private static final class Other {
        static final boolean present=Loader.isModLoaded("great-scrollable-tooltips");
        static Object config;
        static Field enabled;
        static boolean active() {
            if (!present) return false;
            try {
                if (enabled==null) {
                    Class<?> mod=Class.forName("cn.flowerinsnow.greatscrollabletooltips.GreatScrollableTooltips");
                    config=mod.getMethod("getConfig").invoke(mod.getMethod("getInstance").invoke(null));
                    enabled=config.getClass().getField("enable");
                }
                return enabled.getBoolean(config);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException unknown) { return true; }
        }
    }

    static String settingNames() {
        String blue=BLUE.setting();
        if (!Other.active()) return blue;
        return blue.isEmpty() ? "" : "BluesClient / "+blue;
    }

    static String otherOwner() {
        return Other.active() ? "Great Scrollable Tooltips" : BLUE.active() ? "BluesClient" : "";
    }
    static boolean ownsWheel() {
        return Feature.SCROLL_TOOLTIPS.enabled() && !Other.active() && !BLUE.active();
    }

    // Forge has finished wrapping here. Moving this coordinate also keeps all post-render decorations aligned.
    public static int place(ItemStack item,List<String> lines,int x,int y,int height,int original) {
        if (!Feature.SCROLL_TOOLTIPS.enabled() || item.isEmpty()) return original;
        int overflow=lines.size()*10+10-height;
        if (overflow<=0 || !ownsWheel()) return original;
        GuiScreen gui=Minecraft.getMinecraft().currentScreen;
        if (gui==null) return original;
        if (gui!=screen || !ItemStack.areItemStacksEqual(item,last)) {
            last=item.copy();
            screen=gui;
            offset=0;
        }
        drawn=true;
        mouseX=x;
        mouseY=y;
        limit=overflow;
        offset=Math.min(offset,limit);
        return 5-offset;
    }

    static int move(int offset,int limit,int wheel) {
        return Math.max(0,Math.min(limit,offset-Integer.signum(wheel)*20));
    }

    static boolean scroll(GuiScreen gui,int x,int y,int wheel,boolean sneak) {
        if (screen==null || gui!=screen || wheel==0 || !sneak || !ownsWheel()
                || Math.abs(x-mouseX)>4 || Math.abs(y-mouseY)>4) return false;
        offset=move(offset,limit,wheel);
        return true;
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void wheel(GuiScreenEvent.MouseInputEvent.Pre e) {
        if (screen==null || Mouse.getEventDWheel()==0) return;
        Minecraft mc=Minecraft.getMinecraft();
        GuiScreen gui=e.getGui();
        int x=Mouse.getEventX()*gui.width/mc.displayWidth;
        int y=gui.height-Mouse.getEventY()*gui.height/mc.displayHeight-1;
        if (scroll(gui,x,y,Mouse.getEventDWheel(),GameSettings.isKeyDown(mc.gameSettings.keyBindSneak))) e.setCanceled(true);
    }

    @SubscribeEvent public void frame(TickEvent.RenderTickEvent event) {
        if (event.phase==TickEvent.Phase.START) drawn=false;
        else if (screen!=null && (!drawn || Minecraft.getMinecraft().currentScreen!=screen)) {
            screen=null;
            last=ItemStack.EMPTY;
            offset=limit=0;
        }
    }
}
