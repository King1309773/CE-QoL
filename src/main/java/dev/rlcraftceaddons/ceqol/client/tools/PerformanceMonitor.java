package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.io.IOException;
import java.lang.management.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.command.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.*;
import org.lwjgl.opengl.GL11;

public final class PerformanceMonitor {
    private final KeyBinding key=new KeyBinding("key.ceqol.performance",0,"CE QoL");
    private final FrameWindow frames=new FrameWindow();
    private final Deque<String> slow=new ArrayDeque<>();
    private final List<GarbageCollectorMXBean> collectors=ManagementFactory.getGarbageCollectorMXBeans();
    private long last,nextUpdate,lastGc;
    private boolean hidden,checked,logged;
    private World world;
    private String[] lines;
    private int panelWidth;
    private float filtering;

    static void register() {
        PerformanceMonitor monitor=new PerformanceMonitor();
        ClientRegistry.registerKeyBinding(monitor.key);
        MinecraftForge.EVENT_BUS.register(monitor);
        MinecraftForge.EVENT_BUS.register(new PackRender());
        ClientCommandHandler.instance.registerCommand(monitor.new Report());
        ((IReloadableResourceManager)Minecraft.getMinecraft().getResourceManager())
                .registerReloadListener(manager -> monitor.checked=false);
    }

    @SubscribeEvent public void keyboard(InputEvent.KeyInputEvent e) { toggle(); }
    @SubscribeEvent public void mouse(InputEvent.MouseInputEvent e) { toggle(); }
    private void toggle() {
        if (!key.isPressed()) return;
        while (key.isPressed()) { }
        Minecraft mc=Minecraft.getMinecraft();
        if (mc.player==null || mc.currentScreen!=null) return;
        if (Feature.PERF_HUD.enabled()) hidden=!hidden;
        else ClientNotices.show(mc.player,"performance",new TextComponentTranslation("ceqol.perf.disabled"),false);
    }

    private void reset() {
        frames.clear(); last=nextUpdate=lastGc=0; lines=null;
    }
    @SubscribeEvent public void unload(net.minecraftforge.event.world.WorldEvent.Unload event) {
        if (world!=null && world==event.getWorld()) {
            world=null; checked=hidden=false; filtering=0; slow.clear(); reset();
        }
    }

    @SubscribeEvent public void frame(TickEvent.RenderTickEvent event) {
        if (event.phase!=TickEvent.Phase.END) return;
        Minecraft mc=Minecraft.getMinecraft();
        if (world!=mc.world) {
            world=mc.world; checked=hidden=false; filtering=0; slow.clear(); reset();
        }
        boolean hud=Feature.PERF_HUD.enabled(), record=Feature.PERF_LOG.enabled();
        if (!record && logged) slow.clear();
        logged=record;
        if (!hud) { hidden=false; lines=null; nextUpdate=lastGc=0; }
        if (!Feature.FILTER_CHECK.enabled()) { checked=false; filtering=0; }
        if (world==null || mc.player==null || mc.currentScreen!=null || mc.isGamePaused()) {
            last=0;
            return;
        }
        if (!checked && Feature.FILTER_CHECK.enabled()) checkAtlas(mc);
        if (!hud && !record) {
            if (last!=0 || lines!=null || frames.fps()>0) reset();
            return;
        }
        long now=System.nanoTime();
        long dt=last==0?0:now-last;
        last=now;
        if (dt<=0) return;
        frames.add(dt);
        if (record && dt>100_000_000L) {
            if (slow.size()==32) slow.removeFirst();
            slow.addLast(String.format(Locale.ROOT,"%d,%.2f,%d,%d,%s,%d,%d",System.currentTimeMillis(),
                    dt/1e6,world.loadedEntityList.size(),world.loadedTileEntityList.size(),
                    mc.effectRenderer.getStatistics(),used(),gc()));
        }
        if (hud && !hidden && now>=nextUpdate) {
            nextUpdate=now+500_000_000L;
            long current=gc();
            lines=new String[]{
                String.format(Locale.ROOT,"%.0f FPS   1%% Low %.0f   %.1f ms%s",frames.fps(),frames.low(),frames.millis(),tps(mc)),
                I18n.format("ceqol.perf.memory",used(),Runtime.getRuntime().maxMemory()>>20,lastGc==0?0:current-lastGc),
                I18n.format("ceqol.perf.counts",world.loadedEntityList.size(),world.loadedTileEntityList.size(),
                        mc.effectRenderer.getStatistics())};
            lastGc=current;
            panelWidth=0;
            for (String line:lines) panelWidth=Math.max(panelWidth,mc.fontRenderer.getStringWidth(line));
        }
    }

    private long gc() {
        long sum=0;
        for (GarbageCollectorMXBean bean:collectors) sum+=Math.max(0,bean.getCollectionTime());
        return sum;
    }
    private static long used() {
        Runtime r=Runtime.getRuntime();
        return (r.totalMemory()-r.freeMemory())>>20;
    }
    private static String tps(Minecraft mc) {
        MinecraftServer server=mc.getIntegratedServer();
        if (server==null || !mc.isSingleplayer()) return "";
        long sum=0; int count=0;
        for(long elapsed:server.tickTimeArray) if(elapsed>0) {sum+=elapsed;count++;}
        return count==0?"":String.format(Locale.ROOT,"   TPS ~%.1f",Math.min(20,1e9*count/sum));
    }

    @SubscribeEvent public void overlay(RenderGameOverlayEvent.Post event) {
        if (event.getType()!=RenderGameOverlayEvent.ElementType.ALL || lines==null || hidden
                || !Feature.PERF_HUD.enabled()) return;
        Minecraft mc=Minecraft.getMinecraft();
        if (mc.world!=world || mc.currentScreen!=null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) return;
        // Leave the first two lines for the pack's flight indicator and room for Xaero on small screens.
        int available=Math.max(1,event.getResolution().getScaledWidth()*2/5-12);
        float scale=Math.min(1F,available/(float)Math.max(1,panelWidth));
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(4,25,0);
            GlStateManager.scale(scale,scale,1F);
            Gui.drawRect(0,0,panelWidth+6,3+11*lines.length,0xb0000000);
            int y=3;
            for (String line:lines) {
                mc.fontRenderer.drawStringWithShadow(line,3,y,0xffe5f3eb);
                y+=11;
            }
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private void checkAtlas(Minecraft mc) {
        checked=true;
        String ext=GL11.glGetString(GL11.GL_EXTENSIONS);
        if (ext==null || !ext.contains("texture_filter_anisotropic")) return;
        int previous=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            GlStateManager.bindTexture(mc.getTextureMapBlocks().getGlTextureId());
            filtering=GL11.glGetTexParameterf(GL11.GL_TEXTURE_2D,0x84FE);
        } finally { GlStateManager.bindTexture(previous); }
        if (filtering>1.01f) mc.player.sendMessage(new TextComponentTranslation("ceqol.perf.warning",filtering));
    }

    private final class Report extends CommandBase {
        @Override public String getName() { return "ceperf"; }
        @Override public String getUsage(ICommandSender sender) { return "/ceperf"; }
        @Override public int getRequiredPermissionLevel() { return 0; }
        @Override public void execute(MinecraftServer server,ICommandSender sender,String[] args) {
            Minecraft mc=Minecraft.getMinecraft();
            if (!Feature.PERF_LOG.enabled() && !Feature.PERF_HUD.enabled()) {
                sender.sendMessage(new TextComponentTranslation("ceqol.perf.enable"));
                return;
            }
            List<String> report=new ArrayList<>();
            report.add(String.format(Locale.ROOT,"FPS %.1f, 1%% low %.1f, mean %.2f ms%s",
                    frames.fps(),frames.low(),frames.millis(),tps(mc)));
            report.add("Atlas AF: "+(filtering>0?Float.toString(filtering):"n/a"));
            report.add("epoch_ms,frame_ms,entities,tiles,particles,heap_MiB,total_gc_ms");
            if (Feature.PERF_LOG.enabled()) report.addAll(slow);
            try {
                Path dir=mc.gameDir.toPath().resolve("logs");
                Files.createDirectories(dir);
                Path file=dir.resolve("ceqol-perf-"+System.currentTimeMillis()+".txt");
                Files.write(file,report,StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
                sender.sendMessage(new TextComponentTranslation("ceqol.perf.save","logs/"+file.getFileName()));
            } catch (IOException ex) {
                sender.sendMessage(new TextComponentTranslation("ceqol.perf.fail"));
            }
        }
    }
}
