package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.*;
import net.minecraft.util.WeightedSpawnerEntity;
import net.minecraft.util.math.*;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.event.HoverEvent;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.Loader;
import org.lwjgl.input.Mouse;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

public final class SpawnerAlerts {
    private enum Kind {
        WITHER("minecraft:wither",Feature.WARN_WITHER,"WitherSpawnerEsp",0xe882ff),
        GORGON("iceandfire:gorgon",Feature.WARN_GORGON,"GorgonSpawnerEsp",0x74ff86),
        ELDER("minecraft:elder_guardian",Feature.WARN_ELDER,"ElderGuardianSpawnerEsp",0x60ceff);
        final String id;
        final Feature toggle;
        final ClientTools.Owner blue;
        final int color;
        Kind(String id,Feature toggle,String option,int color) {
            this.id=id; this.toggle=toggle; this.color=color;
            blue=new ClientTools.Owner("bluesclient","com.blue.bluesclient.config.BCConfig",option);
        }
    }

    private static final Kind[] KINDS=Kind.values();
    private World world;
    private int ticks;
    // Local hover instances identify our own links. No chat text is parsed or sent as a command.
    private final Deque<Pin> pins = new ArrayDeque<>();
    private static final class Pin {
        final Kind kind;
        final BlockPos pos;
        final int dimension;
        final HoverEvent hover;
        Pin(Kind kind, BlockPos pos, int dimension) {
            this.kind=kind;
            this.pos=pos;
            this.dimension=dimension;
            hover=new HoverEvent(HoverEvent.Action.SHOW_TEXT,new TextComponentTranslation(
                    "ceqol.spawner.pinTip",pos.getX(),pos.getY(),pos.getZ()));
        }
    }
    private Map<BlockPos,Kind> visible=new HashMap<>();
    private Map<BlockPos,Kind> previous=new HashMap<>();
    private final Map<BlockPos,Integer> announced=new HashMap<>();
    private final Map<AxisAlignedBB,Integer> boxes=new LinkedHashMap<>();
    private static final Field DATA=field();
    private static Field field() {
        try { return ReflectionHelper.findField(MobSpawnerBaseLogic.class,"spawnData","field_98282_f"); }
        catch (RuntimeException e) { return null; }
    }

    // Inspect only the synchronized active entry. Do not instantiate a mob or load chunks.
    static String id(TileEntityMobSpawner spawner) {
        MobSpawnerBaseLogic logic=spawner.getSpawnerBaseLogic();
        if (DATA!=null) try {
            WeightedSpawnerEntity data=(WeightedSpawnerEntity)DATA.get(logic);
            if (data!=null) return data.getNbt().getString("id");
        } catch (IllegalAccessException ignored) { }
        return logic.writeToNBT(new NBTTagCompound()).getCompoundTag("SpawnData").getString("id");
    }

    static String blueSetting(String name) { return Kind.valueOf(name).blue.setting(); }
    static boolean blueActive(String name) { return Kind.valueOf(name).blue.active(); }
    private static boolean active() {
        return Feature.WARN_WITHER.enabled() || Feature.WARN_GORGON.enabled() || Feature.WARN_ELDER.enabled();
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase!=TickEvent.Phase.END) return;
        Minecraft mc=Minecraft.getMinecraft();
        if (world!=mc.world || mc.player==null || !active()) {
            if (world!=null) {
                pins.clear(); previous.clear(); visible.clear(); boxes.clear(); announced.clear(); ticks=0;
            }
            world=null;
        }
        if (!active() || mc.world==null || mc.player==null) return;
        world=mc.world;
        if (ticks++%20!=0) return;
        scan(mc);
    }

    private void scan(Minecraft mc) {
        int range=ToolSettings.highlightRange();
        // Keep the last scan for arrival checks, reusing the older buffer for new positions.
        Map<BlockPos,Kind> reuse=previous;
        previous=visible;
        visible=reuse;
        boxes.clear(); visible.clear();
        announced.values().removeIf(at->ticks-at>=1200);
        EnumSet<Kind> draw=EnumSet.noneOf(Kind.class);
        for (Kind k:KINDS) if (k.toggle.enabled() && !k.blue.active()) draw.add(k);
        int[] counts=new int[KINDS.length];
        Map<Kind,BlockPos> nearest=new EnumMap<>(Kind.class);
        for (TileEntity te:world.loadedTileEntityList) {
            if (!(te instanceof TileEntityMobSpawner) || te.isInvalid()) continue;
            BlockPos pos=te.getPos();
            double distance=mc.player.getDistanceSqToCenter(pos);
            if (distance>range*range || !world.isBlockLoaded(pos)) continue;
            String id=id((TileEntityMobSpawner)te);
            for (Kind kind:KINDS) if (kind.toggle.enabled() && kind.id.equals(id)) {
                counts[kind.ordinal()]++;
                visible.put(pos,kind);
                if (draw.contains(kind)) boxes.put(new AxisAlignedBB(pos).grow(0.006),kind.color);
                if (previous.get(pos)==kind || announced.containsKey(pos)) break;
                announced.put(pos,ticks);
                BlockPos best=nearest.get(kind);
                if (best==null || distance<mc.player.getDistanceSqToCenter(best)) nearest.put(kind,pos);
                break;
            }
        }
        nearest.forEach((k,p)->announce(mc,k,p,counts[k.ordinal()]));
    }

    private static boolean canPin() {
        return ToolSwitch.QUICK_POINT.enabled() && Loader.isModLoaded("xaerominimap");
    }

    private void announce(Minecraft mc,Kind kind,BlockPos pos,int count) {
        ITextComponent line=new TextComponentTranslation("ceqol.spawner.found",
                new TextComponentTranslation("ceqol.spawner."+kind.name()), count,
                Math.round(Math.sqrt(mc.player.getDistanceSqToCenter(pos))),pos.getX(),pos.getY(),pos.getZ());
        if (canPin()) {
            Pin pin=new Pin(kind,pos,mc.player.dimension);
            if (pins.size()>=64) pins.removeFirst();
            pins.addLast(pin);
            ITextComponent button=new TextComponentTranslation("ceqol.spawner.pin");
            button.getStyle().setHoverEvent(pin.hover);
            line.appendSibling(button);
        }
        mc.player.sendMessage(line);
    }

    @SubscribeEvent public void chatClick(GuiScreenEvent.MouseInputEvent.Pre event) {
        if (!(event.getGui() instanceof GuiChat) || Mouse.getEventButton()!=0 || !Mouse.getEventButtonState()) return;
        Minecraft mc=Minecraft.getMinecraft();
        ITextComponent part=mc.ingameGUI.getChatGUI().getChatComponent(Mouse.getEventX(),Mouse.getEventY());
        if (part!=null && pin(mc,part.getStyle().getHoverEvent())) event.setCanceled(true);
    }

    private boolean pin(Minecraft mc,HoverEvent hover) {
        if (hover==null || world==null || world!=mc.world || mc.player==null) return false;
        for (Pin pin:pins) if (pin.hover==hover) {
            if (!canPin() || !pin.kind.toggle.enabled() || mc.player.dimension!=pin.dimension) {
                QuickActions.tell("pinUnavailable");
                return true;
            }
            String name=I18n.format("ceqol.spawner.name",I18n.format("ceqol.spawner."+pin.kind.name()));
            QuickWaypoint.add(mc,pin.dimension,pin.pos,name);
            return true;
        }
        return false;
    }

    @SubscribeEvent public void render(RenderWorldLastEvent event) {
        Minecraft mc=Minecraft.getMinecraft();
        Entity eye=mc.getRenderViewEntity();
        if (boxes.isEmpty() || !active() || world!=mc.world || mc.gameSettings.hideGUI || eye==null) return;
        OutlineBatch.draw(eye,event.getPartialTicks(),batch->boxes.forEach((box,color)->batch.box(box,color,0.85f)));
    }
}
