package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;
import java.nio.FloatBuffer;
import net.minecraft.client.renderer.GLAllocation;
import org.lwjgl.opengl.GL11;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.*;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import static dev.rlcraftceaddons.ceqol.client.tools.MobOptions.Rare;

/** Client-side only. Never writes glowing flags, scoreboard teams or entity data. */
public final class MobHighlights {
    private static final String KEY = "ceqol.tools.mobs.";
    private final MobSightings sightings = new MobSightings();
    private final List<Mark> marks = new ArrayList<>();
    private final Set<EntityLiving> blights = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<ResourceLocation> rareIds=new HashSet<>();
    private World world;
    private MobOptions options;
    private int tick;
    private static final int LABEL_LIMIT = 12;
    private final NearestTargets<Mark> closest = new NearestTargets<>(m -> m.distance);
    private final LabelLayout layout = new LabelLayout(LABEL_LIMIT);
    private final FloatBuffer model = GLAllocation.createDirectFloatBuffer(16);
    private final FloatBuffer projection = GLAllocation.createDirectFloatBuffer(16);

    private static final class Mark {
        final EntityLiving mob;
        final int color;
        final double distance;
        final boolean rare,blight;
        final int stars;
        String text;
        int textWidth=-1;
        AxisAlignedBB box;

        Mark(EntityLiving mob, boolean rare, int stars, boolean blight, double distance) {
            this.mob = mob;
            this.distance = distance;
            color = blight ? 0xd36aff : stars > 0 ? 0xffc23a : 0x55ffff;
            this.rare=rare;this.stars=stars;this.blight=blight;
        }

        String label() {
            if(text!=null)return text;
            String tags = (rare ? "§b" + I18n.format(KEY+"rare") + " " : "")
                    + (stars > 0 ? "§6" + I18n.format(KEY+"rank",stars) + " " : "")
                    + (blight ? "§d" + I18n.format(KEY+"blight") + " " : "");
            return text = tags + "§f" + mob.getName() + " §7" + Math.round(distance) + "m";
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        MobOptions current = ToolSettings.live.mobs;
        World next = current.active() && mc.player != null ? mc.world : null;
        if (world != next || options != current) {
            if (world != next) sightings.clear();
            world = next;
            options = current;
            MobGlow.reset(options);
            marks.clear();
            closest.clear();
            rareIds.clear();
            if(world!=null && options.rare) for(String id:options.ids())
                rareIds.add(new ResourceLocation(id));
            if (world == null) tick = 0;
        }
        if (world == null || mc.isGamePaused()) return;
        if (tick++ % 5 != 0) return;
        MobGlow.reset(options);
        marks.clear();
        closest.clear();
        sightings.expire(tick);
        // The marker can appear after its owner, or anywhere in the loaded list.
        boolean checkBlight=options.blight && MobTraits.blights();
        if (checkBlight) {
            for (Entity e : world.loadedEntityList) {
                if (e.isDead) continue;
                EntityLiving parent = MobTraits.blightParent(e);
                if (parent != null) blights.add(parent);
            }
        }

        int keep = Math.max(options.labels ? LABEL_LIMIT : 0, options.glow ? options.glowLimit : 0);
        boolean distanceOnly = options.glow && options.glowLimit == 0 && options.glowRange < options.range;
        for (Entity e : world.loadedEntityList) {
            if (!(e instanceof EntityLiving) || !e.isEntityAlive()) continue;
            double sq = mc.player.getDistanceSq(e);
            if (sq > options.range * options.range) continue;
            EntityLiving mob = (EntityLiving)e;
            boolean rare = options.rare && rare(mob);
            boolean blight = checkBlight && blights.contains(mob);
            int tier = options.champion ? MobTraits.tier(mob) : 0;
            if (!options.matchesTier(tier)) tier = 0;
            if (!rare && !blight && tier == 0) continue;
            Mark mark = new Mark(mob, rare, tier, blight, Math.sqrt(sq));
            marks.add(mark);
            MobGlow.mark(mob);
            closest.offer(mark, keep);
            if (distanceOnly && mark.distance <= options.glowRange) MobGlow.allow(mob);
        }
        blights.clear();
        if (options.glow) {
            for (int i = 0; i < Math.min(options.glowLimit, closest.size()); i++) {
                Mark mark = closest.get(i);
                if (mark.distance > options.glowRange) break;
                MobGlow.allow(mark.mob);
            }
        }
        if (options.notify) {
            Mark nearest=null;
            int arrivals=0;
            for (Mark mark : marks) if (sightings.first(mark.mob.getUniqueID(), tick)) {
                if(nearest==null || mark.distance<nearest.distance) nearest=mark;
                arrivals++;
            }
            if (nearest!=null) {
                String summary = nearest.label();
                if (arrivals > 1) summary += " §7" + I18n.format(KEY+"more",arrivals-1);
                mc.player.sendMessage(new TextComponentString(I18n.format(KEY+"nearby",summary)));
            }
        }
    }

    private boolean rare(EntityLiving mob) {
        if (options.selected.contains(Rare.GOLD) && MobTraits.golden(mob)) return true;
        if (options.selected.contains(Rare.LIBRARIAN) && mob instanceof EntityVillager
                && ((EntityVillager)mob).getProfessionForge() != null
                && "minecraft:librarian".equals(String.valueOf(((EntityVillager)mob).getProfessionForge().getRegistryName()))) return true;
        ResourceLocation id = EntityList.getKey(mob);
        return id != null && rareIds.contains(id);
    }

    @SubscribeEvent
    public void render(RenderWorldLastEvent event) {
        if (marks.isEmpty() || options != ToolSettings.live.mobs || (!options.boxes && !options.labels)) return;
        Minecraft mc = Minecraft.getMinecraft();
        Entity eye = mc.getRenderViewEntity();
        if (world != mc.world || eye == null || mc.gameSettings.hideGUI) return;
        float partial = event.getPartialTicks();
        int count=options.boxes?marks.size():Math.min(LABEL_LIMIT,closest.size());
        for (int i=0;i<count;i++) {
            Mark mark=options.boxes ? marks.get(i) : closest.get(i);
            Entity e = mark.mob;
            if (!e.isEntityAlive() || world.getEntityByID(e.getEntityId()) != e) {
                mark.box = null;
                continue;
            }
            mark.box = e.getEntityBoundingBox().grow(.04).offset(
                    (e.lastTickPosX-e.posX)*(1-partial), (e.lastTickPosY-e.posY)*(1-partial),
                    (e.lastTickPosZ-e.posZ)*(1-partial));
        }
        if (options.boxes) OutlineBatch.draw(eye,partial,batch -> {
            for (Mark mark : marks) if (mark.box != null) batch.box(mark.box,mark.color,.85f);
        });
        if (options.labels) drawLabels(mc, eye, partial);
    }

    private void drawLabels(Minecraft mc, Entity eye, float partial) {
        RenderManager rm = mc.getRenderManager();
        double x = eye.lastTickPosX + (eye.posX-eye.lastTickPosX)*partial;
        double y = eye.lastTickPosY + (eye.posY-eye.lastTickPosY)*partial;
        double z = eye.lastTickPosZ + (eye.posZ-eye.lastTickPosZ)*partial;
        float pitch = mc.gameSettings.thirdPersonView == 2 ? -rm.playerViewX : rm.playerViewX;
        if (options.avoidOverlap) {
            GlStateManager.getFloat(GL11.GL_MODELVIEW_MATRIX, model);
            GlStateManager.getFloat(GL11.GL_PROJECTION_MATRIX, projection);
            layout.begin(model, projection, -rm.playerViewY, pitch);
        }
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        try {
            // Bound text rendering in crowded areas. All matching mobs retain their boxes.
            for (int i = 0; i < Math.min(closest.size(),LABEL_LIMIT); i++) {
                Mark mark = closest.get(i);
                AxisAlignedBB box = mark.box;
                if (box == null) continue;
                float scale = (float)Math.max(.025, eye.getDistance(mark.mob)*.003);
                double dx = (box.minX+box.maxX)*.5-x, dy = box.maxY-y+.2, dz = (box.minZ+box.maxZ)*.5-z;
                String text = mark.label();
                if (mark.textWidth < 0) mark.textWidth = mc.fontRenderer.getStringWidth(text);
                if (options.avoidOverlap && !layout.accept(dx, dy, dz, scale, mark.textWidth, mc.fontRenderer.FONT_HEIGHT))
                    continue;
                GlStateManager.pushMatrix();
                try {
                    GlStateManager.translate(dx,dy,dz);
                    GlStateManager.rotate(-rm.playerViewY,0,1,0);
                    GlStateManager.rotate(pitch,1,0,0);
                    GlStateManager.scale(-scale,-scale,scale);
                    mc.fontRenderer.drawStringWithShadow(text,-mark.textWidth/2f,-10,0xffffff);
                } finally {
                    GlStateManager.popMatrix();
                }
            }
        } finally {
            GlStateManager.color(1,1,1,1);
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
        }
    }
}
