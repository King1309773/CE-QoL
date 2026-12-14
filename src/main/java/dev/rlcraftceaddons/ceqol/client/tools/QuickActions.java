package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;
import java.lang.ref.WeakReference;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.client.event.*;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.*;
import net.minecraftforge.fml.common.gameevent.*;
import static dev.rlcraftceaddons.ceqol.client.tools.ToolSettings.Action;

public final class QuickActions {
    private static final Map<Action,KeyBinding> KEYS=new EnumMap<>(Action.class);
    private static final ClientTools.Owner POINT_OWNER=new ClientTools.Owner("debrisclient",
            "com.github.debris.debrisclient.config.DCConfig","FastWaypoint");
    private final DetachedView camera=new DetachedView();
    private GuiButton pointButton;
    private WeakReference<Entity> merchant;
    private long tradeTick;
    private BlockPos tradePos;
    private WeakReference<GuiScreen> tradeScreen;

    @SubscribeEvent public void interact(PlayerInteractEvent.EntityInteract e) {
        if (!e.getWorld().isRemote || !ToolSettings.live.actions.contains(Action.POINT)) return;
        merchant=new WeakReference<>(e.getTarget());
        tradeTick=e.getWorld().getTotalWorldTime();
    }

    QuickActions() {
        for (Action action:new Action[]{Action.PLAN,Action.CAMERA,Action.POINT}) {
            KeyBinding key=new KeyBinding("ceqol.tools."+action.name(),0,"ceqol.tools.category");
            ClientRegistry.registerKeyBinding(key);
            KEYS.put(action,key);
        }
    }

    static KeyBinding key(Action a) { return KEYS.get(a); }
    static String tr(String key,Object... args) { return I18n.format("ceqol.tools."+key,args); }
    static void tell(String key,Object... args) {
        Minecraft mc=Minecraft.getMinecraft();
        if (mc.player!=null) mc.player.sendStatusMessage(new TextComponentString(tr(key,args)),true);
    }

    @SubscribeEvent public void keyboard(InputEvent.KeyInputEvent event) { poll(); }
    @SubscribeEvent public void mouse(InputEvent.MouseInputEvent event) { poll(); }
    @SubscribeEvent public void move(InputUpdateEvent e) {
        if(e.getEntityPlayer()==Minecraft.getMinecraft().player) camera.isolate(e.getMovementInput());
    }
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
        if (e.phase==TickEvent.Phase.START) camera.tick(Minecraft.getMinecraft());
    }

    private void poll() {
        Minecraft mc=Minecraft.getMinecraft();
        for(Action action:KEYS.keySet()) {
            KeyBinding key=key(action);
            if(!key.isPressed()) continue;
            while(key.isPressed()) { /* one action per physical input */ }
            if (mc.player==null || mc.currentScreen!=null || mc.world==null) continue;
            if (!ToolSettings.live.actions.contains(action)) { tell("off",tr(action.name())); continue; }
            if (action==Action.CAMERA) camera.toggle(mc);
            else if (action==Action.POINT) QuickWaypoint.create(mc,null,null);
            else mc.displayGuiScreen(new EnchantPlanScreen());
        }
        if(camera.active()) DetachedView.blockActions(mc.gameSettings);
    }

    @SubscribeEvent public void init(GuiScreenEvent.InitGuiEvent.Post e) {
        GuiScreen gui=e.getGui();
        if (!ToolSettings.live.actions.contains(Action.POINT) || POINT_OWNER.active()) return;
        if (!(gui instanceof GuiMerchant) && !gui.getClass().getName().equals(QuickWaypoint.EDIT)) return;
        if (gui instanceof GuiMerchant && (tradeScreen==null || tradeScreen.get()!=gui)) {
            // Vanilla NpcMerchant.getPos() returns the customer's position on the client.
            Entity entity=merchant==null ? null : merchant.get();
            tradePos=entity!=null && entity.world==Minecraft.getMinecraft().world
                    && entity.world.getTotalWorldTime()-tradeTick<100 ? entity.getPosition() : null;
            tradeScreen=new WeakReference<>(gui);
            merchant=null;
        }
        pointButton=new GuiButton(QuickWaypoint.BUTTON,6,6,84,18,tr("addPoint"));
        e.getButtonList().add(pointButton);
    }

    @SubscribeEvent public void click(GuiScreenEvent.ActionPerformedEvent.Pre e) {
        if (e.getButton()!=pointButton || !ToolSettings.live.actions.contains(Action.POINT)) return;
        e.setCanceled(true);
        QuickWaypoint.create(Minecraft.getMinecraft(),e.getGui(),tradePos);
    }
}
