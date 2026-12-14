package dev.rlcraftceaddons.ceqol.client;

import com.northwestwind.forgeautofish.AutoFishSettings;
import com.northwestwind.forgeautofish.handler.AutoFishHandler;
import dev.rlcraftceaddons.thirstpreview.client.PreviewRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class FishingStatusHud {
    private static final PresentationCache<Line> textCache=new PresentationCache<>();
    private final AutoFishHandler handler;
    private Progress progress;
    public FishingStatusHud(AutoFishHandler handler) {this.handler=handler;}
    @SubscribeEvent public void render(RenderGameOverlayEvent.Post event) {
        if(event.getType()!=RenderGameOverlayEvent.ElementType.ALL || !AutoFishSettings.showStatus)return;
        Minecraft mc=Minecraft.getMinecraft();
        if(mc.world==null || mc.player==null || mc.gameSettings.hideGUI || mc.currentScreen!=null
                || mc.player.isSpectator() || mc.player.capabilities.isCreativeMode)return;
        String state=handler.hudStatusKey();if("off".equals(state))return;
        int width=event.getResolution().getScaledWidth(),height=event.getResolution().getScaledHeight();
        FishingHudLayout layout=liveLayout();
        draw(state,layout,width,height,measureLive(state,width,layout.scale()));
    }
    public static void draw(String state,int width,int height) {
        draw(state,liveLayout(),width,height);
    }
    private static FishingHudLayout liveLayout() {
        return new FishingHudLayout(AutoFishSettings.hudX,AutoFishSettings.hudBottom,AutoFishSettings.hudScale);
    }
    public static Line measure(String state,int width) {
        return measure(state,width,1.0);
    }
    public static Line measure(String state, int width, double scale) {
        return measure(state,width,scale,null);
    }
    private Line measureLive(String state,int width,double scale) {
        int limit=AutoFishSettings.confirmedReelLimit;
        if(limit<=0 || "low_durability".equals(state) || "reel_limit".equals(state))return measure(state,width,scale);
        long reels=handler.confirmedReels();
        if(progress==null || !state.equals(progress.state) || reels!=progress.reels || limit!=progress.limit) {
            progress=new Progress(state,reels,limit);
        }
        return measure(state,width,scale,progress);
    }
    private static Line measure(String state,int width,double scale,Progress progress) {
        Minecraft mc=Minecraft.getMinecraft();
        int textWidth = Math.max(1, (int)Math.floor((width - 16) / scale));
        return textCache.get(progress==null?state:progress,textWidth,HudRenderContext.current(mc),()->{
            String detail=I18n.format("ceqol.fishing."+state);
            String label=progress==null?I18n.format("ceqol.fishing.status",detail)
                    :I18n.format("ceqol.fishing.status.progress",progress.reels,progress.limit,detail);
            String text=mc.fontRenderer.trimStringToWidth(label,textWidth);
            return new Line(text,mc.fontRenderer.getStringWidth(text));
        });
    }
    public static void draw(String state,FishingHudLayout layout,int width,int height) {
        draw(state,layout,width,height,measure(state,width,layout.scale()));
    }
    private static void draw(String state,FishingHudLayout layout,int width,int height,Line line) {
        Minecraft mc=Minecraft.getMinecraft();
        dev.rlcraftceaddons.sdtemperaturehud.client.layout.HudBounds bounds=layout.bounds(width,height,line.width,mc.fontRenderer.FONT_HEIGHT);
        int x=bounds.getX()+3,y=bounds.getY()+3;
        try(PreviewRenderState ignored=PreviewRenderState.capture()) {
            Gui.drawRect(bounds.getX(),bounds.getY(),bounds.getX()+bounds.getWidth(),bounds.getY()+bounds.getHeight(),0xA0101820);
            GlStateManager.translate(x,y,0);
            GlStateManager.scale(layout.scale(),layout.scale(),1);
            mc.fontRenderer.drawStringWithShadow(line.text,0,0,color(state));
        }
    }
    private static int color(String state) {
        if ("low_durability".equals(state)) return 0xFF7777;
        return "bite".equals(state) || "bite_recast".equals(state) ? 0xFFE0A1 : 0xB7E4EA;
    }
    private static final class Progress {
        final String state;
        final long reels;
        final int limit;
        Progress(String state,long reels,int limit) {
            this.state=state;this.reels=reels;this.limit=limit;
        }
    }
    public static final class Line {
        public final String text;
        public final int width;
        private Line(String text,int width){this.text=text;this.width=width;}
    }
}
