package dev.rlcraftceaddons.ceqol.client.tools;

import java.lang.reflect.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.entity.*;
import net.minecraft.util.math.*;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;

final class QuickWaypoint {
    static final String EDIT = "net.blay09.mods.waystones.client.gui.GuiEditWaystone";
    static final int BUTTON=0x434551;
    private static final String XAERO="xaero.hud.minimap.";

    static void create(Minecraft mc,GuiScreen screen,BlockPos tradePos) {
        if (!Loader.isModLoaded("xaerominimap")) { QuickActions.tell("noMap"); return; }
        Entity eye=mc.getRenderViewEntity();
        if (mc.player==null || mc.world==null || eye==null) return;
        int dim=mc.player.dimension;
        BlockPos pos;
        String name;
        try {
            if (screen instanceof GuiMerchant) {
                IMerchant merchant=((GuiMerchant)screen).getMerchant();
                pos=merchant instanceof Entity ? merchant.getPos() : tradePos;
                name=merchant.getDisplayName().getUnformattedText();
                if (pos==null) {
                    QuickActions.tell("pointAim"); return;
                }
            } else if (screen!=null && EDIT.equals(screen.getClass().getName())) {
                Field f=screen.getClass().getDeclaredField("tileWaystone");
                f.setAccessible(true);
                Object entry=f.get(screen);
                dim=(int)call(entry,"getDimensionId");
                pos=(BlockPos)call(entry,"getPos");
                name=(String)call(entry,"getName");
            } else {
                RayTraceResult hit=mc.objectMouseOver;
                if (!GuiScreen.isShiftKeyDown() && hit!=null && hit.entityHit!=null) {
                    pos=new BlockPos(hit.entityHit);
                    name=hit.entityHit.getName();
                } else if (!GuiScreen.isShiftKeyDown() && hit!=null && hit.typeOfHit==RayTraceResult.Type.BLOCK) {
                    pos=hit.getBlockPos();
                    name=mc.world.getBlockState(pos).getBlock().getLocalizedName();
                } else {
                    // EntityPlayerSP.getPosition rounds to the nearest corner, not the occupied block.
                    pos=new BlockPos(eye);
                    name=QuickActions.tr("here");
                }
            }
            if (dim!=mc.player.dimension) { QuickActions.tell("mapNotReady"); return; }
            if (name==null || name.trim().isEmpty()) name=QuickActions.tr("here");
            name=TextFormatting.getTextWithoutFormattingCodes(name).replaceAll("[:\\r\\n]"," ").trim();
            if(name.isEmpty()) name=QuickActions.tr("here");
            add(mc,dim,pos,name);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            LogManager.getLogger("CE QoL").warn("Unable to locate waypoint",ex);
            QuickActions.tell("mapError");
        }
    }

    static void add(Minecraft mc,int dim,BlockPos pos,String name) {
        if (mc.player==null || mc.world==null || dim!=mc.player.dimension) return;
        try {
            String result=save(dim,pos,name);
            QuickActions.tell(result,name,pos.getX(),pos.getY(),pos.getZ());
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            LogManager.getLogger("CE QoL").warn("Unable to save Xaero waypoint",ex);
            QuickActions.tell("mapError");
        }
    }

    private static Object call(Object obj,String method) throws ReflectiveOperationException {
        return obj.getClass().getMethod(method).invoke(obj);
    }

    static String save(int dimension,BlockPos pos,String name) throws ReflectiveOperationException {
        Object module=Class.forName(XAERO+"BuiltInHudModules").getField("MINIMAP").get(null);
        Object session=call(module,"getCurrentSession");
        if (session==null) return "mapNotReady";
        Object world=call(call(session,"getWorldManager"),"getCurrentWorld");
        if (world==null || (int)call(world,"getDimId")!=dimension) return "mapNotReady";
        Object set=call(world,"getCurrentWaypointSet");
        if (set==null) return "mapNotReady";
        for(Object old:(Iterable<?>)call(set,"getWaypoints")) {
            if ((int)call(old,"getX")==pos.getX() && (int)call(old,"getZ")==pos.getZ()
                    && (int)call(old,"getY")==pos.getY()) return "pointExists";
        }
        Class<?> color=Class.forName(XAERO+"waypoint.WaypointColor");
        Class<?> type=Class.forName("xaero.common.minimap.waypoints.Waypoint");
        Object point=type.getConstructor(int.class,int.class,int.class,String.class,String.class,color)
                .newInstance(pos.getX(),pos.getY(),pos.getZ(),name,name.substring(0,name.offsetByCodePoints(0,1)),
                        color.getMethod("getRandom").invoke(null));
        Object io=call(session,"getWorldManagerIO");
        Method write=io.getClass().getMethod("saveWorld",Class.forName(XAERO+"world.MinimapWorld"));
        Method remove=set.getClass().getMethod("remove",type);
        set.getClass().getMethod("add",type,boolean.class).invoke(set,point,true);
        try {
            write.invoke(io,world);
        } catch (ReflectiveOperationException | RuntimeException failure) {
            remove.invoke(set,point);
            throw failure;
        }
        return "pointAdded";
    }
}
