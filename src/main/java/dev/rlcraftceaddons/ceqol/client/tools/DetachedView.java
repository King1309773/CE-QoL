package dev.rlcraftceaddons.ceqol.client.tools;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.util.MouseHelper;
import net.minecraft.util.MovementInput;
import net.minecraft.util.math.Vec3d;

/** A render view only. Never added to the world, sent to the server or used to teleport the player. */
final class DetachedView {
    private EntityOtherPlayerMP view;
    private Entity body;
    private MouseHelper previous, mouse;
    private int perspective;
    private final CameraGuard guard = new CameraGuard();

    boolean active() { return view != null; }

    void toggle(Minecraft mc) {
        if (active()) { stop(mc); return; }
        if (mc.getRenderViewEntity()!=mc.player || mc.player.isRiding() || mc.player.isPlayerSleeping()
                || !mc.player.isEntityAlive()) {
            QuickActions.tell("cameraBusy");
            return;
        }
        ToolSettings options = ToolSettings.live;
        if (CameraGuard.low(mc.player.getHealth(), mc.player.getMaxHealth(), options)) {
            if (options.guardMessages) QuickActions.tell("cameraLow", options.healthThreshold);
            return;
        }
        VitalParts.Part critical=VitalParts.check(mc.player,options);
        if(critical!=null) {
            if(options.guardMessages) QuickActions.tell(critical==VitalParts.Part.HEAD?"cameraHead":"cameraBody",options.healthThreshold);
            return;
        }
        guard.record(mc.player.getHealth(), mc.player.getAbsorptionAmount(), mc.player.hurtTime);
        body = mc.player;
        view = new EntityOtherPlayerMP(mc.world,new GameProfile(UUID.randomUUID(),"CECamera"));
        view.noClip = true;
        view.copyLocationAndAnglesFrom(body);
        remember();
        perspective=mc.gameSettings.thirdPersonView;
        mc.gameSettings.thirdPersonView=0;
        previous=mc.mouseHelper;
        mouse=new MouseHelper() {
            @Override public void grabMouseCursor() { previous.grabMouseCursor(); }
            @Override public void ungrabMouseCursor() { previous.ungrabMouseCursor(); }
            @Override public void mouseXYChange() {
                previous.mouseXYChange();
                float s=mc.gameSettings.mouseSensitivity*.6f+.2f;
                float factor=s*s*s*8f;
                if(view!=null) view.turn(previous.deltaX*factor,previous.deltaY*factor*(mc.gameSettings.invertMouse?-1:1));
                deltaX=deltaY=0;
            }
        };
        mc.mouseHelper=mouse;
        mc.setRenderViewEntity(view);
        blockActions(mc.gameSettings);
        QuickActions.tell("cameraOn",QuickActions.key(ToolSettings.Action.CAMERA).getDisplayName());
    }

    void stop(Minecraft mc) {
        if (!active()) return;
        if (mc.mouseHelper==mouse) mc.mouseHelper=previous;
        if (mc.getRenderViewEntity()==view) mc.setRenderViewEntity(mc.player);
        mc.gameSettings.thirdPersonView=perspective;
        view=null;
        body=null;
        mouse=null;
        previous=null;
    }

    void tick(Minecraft mc) {
        if (!active()) return;
        if (mc.player==null || mc.player!=body || mc.world!=view.world || !body.isEntityAlive()
                || mc.currentScreen!=null || mc.getRenderViewEntity()!=view || mc.mouseHelper!=mouse
                || !ToolSettings.live.actions.contains(ToolSettings.Action.CAMERA)) {
            stop(mc);
            return;
        }
        ToolSettings options = ToolSettings.live;
        CameraGuard.Reason reason = guard.check(mc.player.getHealth(), mc.player.getAbsorptionAmount(),
                mc.player.hurtTime, options);
        if (reason != null) {
            stop(mc);
            if (options.guardMessages) QuickActions.tell(reason == CameraGuard.Reason.DAMAGE ? "cameraHit" : "cameraShield");
            return;
        }
        mc.gameSettings.thirdPersonView=0;
        blockActions(mc.gameSettings);
        remember();
        GameSettings g=mc.gameSettings;
        int forward=axis(g.keyBindForward,g.keyBindBack),side=axis(g.keyBindLeft,g.keyBindRight);
        double yaw=Math.toRadians(view.rotationYaw);
        Vec3d delta=new Vec3d(side*Math.cos(yaw)-forward*Math.sin(yaw),axis(g.keyBindJump,g.keyBindSneak),
                forward*Math.cos(yaw)+side*Math.sin(yaw)).normalize().scale(g.keyBindSprint.isKeyDown()?1.4:.45);
        view.setPosition(view.posX+delta.x,view.posY+delta.y,view.posZ+delta.z);
    }

    private void remember() {
        view.prevPosX=view.lastTickPosX=view.posX;
        view.prevPosY=view.lastTickPosY=view.posY;
        view.prevPosZ=view.lastTickPosZ=view.posZ;
        view.prevRotationYaw=view.rotationYaw;
        view.prevRotationPitch=view.rotationPitch;
    }

    private static int axis(KeyBinding plus,KeyBinding minus) {
        return (plus.isKeyDown()?1:0)-(minus.isKeyDown()?1:0);
    }

    static void blockActions(GameSettings g) {
        for(KeyBinding binding:new KeyBinding[]{g.keyBindAttack,g.keyBindUseItem,g.keyBindPickBlock}) {
            KeyBinding.setKeyBindState(binding.getKeyCode(),false);
            while(binding.isPressed()) { /* discard queued clicks */ }
        }
    }

    void isolate(MovementInput input) {
        if (!active()) return;
        input.moveForward=input.moveStrafe=0;
        input.jump=input.sneak=input.forwardKeyDown=input.backKeyDown=input.leftKeyDown=input.rightKeyDown=false;
    }
}
