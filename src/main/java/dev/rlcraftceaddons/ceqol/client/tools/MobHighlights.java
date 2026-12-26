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
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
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
    private final DropHighlights drops=new DropHighlights();
    private boolean boxesEnabled,labelsEnabled;
    private final MobSightings sightings = new MobSightings();
    private final List<Mark> marks = new ArrayList<>();
    private double[] distances=new double[32];
    private final List<EntityLiving> nearby = new ArrayList<>();
    private final Set<EntityLiving> blights = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<ResourceLocation> rareIds=new HashSet<>();
    // EntityList.getKey(Entity) delegates to getKey(entity.getClass()) in 1.12.2.
    // Cache only registry membership, never dynamic traits such as profession or rank.
    private final Map<Class<?>,Boolean> rareClasses=new IdentityHashMap<>();
    private World world;
    private MobOptions options;
    private int tick;
    private static final int LABEL_LIMIT = 12;
    private final NearestTargets<Mark> closest = new NearestTargets<>(m -> m.distance);
    private final PriorityQueue<Mark> candidates = new PriorityQueue<>();
    private int drawnLabels;
    private final DropArrows arrows=new DropArrows();
    private final LabelLayout layout = new LabelLayout(LABEL_LIMIT);
    private final FloatBuffer model = GLAllocation.createDirectFloatBuffer(16);
    private final FloatBuffer projection = GLAllocation.createDirectFloatBuffer(16);

    static final class Mark implements Comparable<Mark> {
        final int priority, order;
        final boolean showLabel, showGlow, tagRare, tagBlight;
        final int tagStars;
        double dx, dy, dz;

        @Override public int compareTo(Mark other) {
            int byPriority=Integer.compare(priority,other.priority);
            if (byPriority!=0) return byPriority;
            int byDistance=Double.compare(distance,other.distance);
            return byDistance!=0 ? byDistance : Integer.compare(order,other.order);
        }

        final Entity mob;
        final int color;
        int ink=0xffffff;
        final double distance;
        final boolean rare,blight;
        final int stars;
        String text;
        int textWidth=-1;
        AxisAlignedBB box;

        // Use the same interpolation as grow(...).offset(...), with no intermediate boxes.
        AxisAlignedBB bounds(AxisAlignedBB raw,double pad,double x,double y,double z) {
            double left=raw.minX-pad+x, bottom=raw.minY-pad+y, front=raw.minZ-pad+z;
            double right=raw.maxX+pad+x, top=raw.maxY+pad+y, back=raw.maxZ+pad+z;
            if(box==null || box.minX!=left || box.minY!=bottom || box.minZ!=front
                    || box.maxX!=right || box.maxY!=top || box.maxZ!=back)
                box=new AxisAlignedBB(left,bottom,front,right,top,back);
            return box;
        }

        Mark(EntityLiving mob, boolean rare, int stars, boolean blight, double distance, MobOptions options, int order) {
            this.mob = mob;
            this.distance = distance;
            this.order=order;
            MobOptions.Display r=options.display.get(MobOptions.Layer.RARE);
            MobOptions.Display c=options.display.get(MobOptions.Layer.CHAMPION);
            MobOptions.Display b=options.display.get(MobOptions.Layer.BLIGHT);
            color=blight && b.box ? b.color : stars>0 && c.box ? c.color : rare && r.box ? r.color : -1;
            tagRare=rare && r.label;
            tagStars=c.label ? stars : 0;
            tagBlight=blight && b.label;
            showLabel=tagRare || tagStars>0 || tagBlight;
            priority=options.priority==MobOptions.Priority.STARS ? -tagStars
                    : options.priority==MobOptions.Priority.RARE && tagRare ? -1 : 0;
            showGlow=(rare && r.glow) || (stars>0 && c.glow) || (blight && b.glow);
            this.rare=rare;this.stars=stars;this.blight=blight;
        }

        Mark(EntityItem item,boolean locked,double distance,DropOptions o,int order,int tint) {
            mob=item; this.distance=distance; this.order=order;
            rare=blight=tagRare=tagBlight=false;
            stars=tagStars=0;
            priority=locked?-100:0;
            ink=tint;
            color=o.on(DropOptions.Flag.BOX)?ink:-1;
            showLabel=o.on(DropOptions.Flag.LABEL);
            showGlow=o.on(DropOptions.Flag.GLOW);
        }

        String label() {
            if(text==null && mob instanceof EntityItem) {
                ItemStack s=((EntityItem)mob).getItem();
                text=s.getDisplayName()+" §f×"+s.getCount()+" §7"+Math.round(distance)+"m";
            }
            if (text==null) text=format(tagRare,tagStars,tagBlight);
            return text;
        }

        String arrival() {
            return rare==tagRare && stars==tagStars && blight==tagBlight ? label() : format(rare,stars,blight);
        }

        private String format(boolean rare,int stars,boolean blight) {
            String tags = (rare ? "§b" + I18n.format(KEY+"rare") + " " : "")
                    + (stars > 0 ? "§6" + I18n.format(KEY+"rank",stars) + " " : "")
                    + (blight ? "§d" + I18n.format(KEY+"blight") + " " : "");
            return tags + "§f" + mob.getName() + " §7" + Math.round(distance) + "m";
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        MobOptions current = ToolSettings.live.mobs;
        DropOptions loot=ToolSettings.live.drops;
        boolean items=loot.active(), creatures=current.active();
        World next = (items || creatures) && mc.player != null ? mc.world : null;
        if (world != next || options != current) {
            if (world != next || !creatures) sightings.clear();
            drops.reset(world!=next || !items);
            boxesEnabled=creatures && current.boxes || items && loot.on(DropOptions.Flag.BOX);
            labelsEnabled=creatures && current.labels || items && loot.on(DropOptions.Flag.LABEL);
            world = next;
            options = current;
            MobGlow.reset(options);
            marks.clear();
            closest.clear();
            rareIds.clear();
            rareClasses.clear();
            if(world!=null && options.rare) for(String id:options.ids())
                rareIds.add(new ResourceLocation(id));
            if (world == null) tick = 0;
        }
        if (world == null || mc.isGamePaused()) return;
        if (tick++ % 5 != 0) return;
        MobGlow.reset(options);
        marks.clear();
        closest.clear();
        if(creatures && tick%100==1) sightings.expire(tick);
        if(items) drops.begin(tick,loot);
        // The marker can appear after its owner, or anywhere in the loaded list.
        boolean checkBlight=options.blight && MobTraits.blights();
        double rangeSq = options.range * options.range;
        try {
            for (Entity e : world.loadedEntityList) {
                if (e.isDead) continue;
                if (e instanceof EntityItem) {
                    if(items) drops.visit((EntityItem)e,mc.player.getDistanceSq(e));
                    continue;
                }
                if(!creatures) continue;
                if (checkBlight) {
                    EntityLiving parent = MobTraits.blightParent(e);
                    if (parent != null) blights.add(parent);
                }
                if (!(e instanceof EntityLiving) || !e.isEntityAlive()) continue;
                double sq = mc.player.getDistanceSq(e);
                if (sq > rangeSq) continue;
                if (checkBlight) {
                    int index=nearby.size();
                    if(index==distances.length) distances=Arrays.copyOf(distances,index*2);
                    distances[index]=sq;
                    nearby.add((EntityLiving)e);
                }
                else classify((EntityLiving)e, sq, false);
            }
            // Markers can follow their owners. Revisit only in-range living candidates, in list order.
            boolean marked=!blights.isEmpty();
            for(int i=0;i<nearby.size();i++) {
                EntityLiving mob=nearby.get(i);
                classify(mob,distances[i],marked && blights.contains(mob));
            }
        } finally {
            nearby.clear();
            blights.clear();
        }
        if (options.glow) {
            for (int i = 0; i < Math.min(options.glowLimit, closest.size()); i++) {
                Mark mark = closest.get(i);
                MobGlow.allow(mark.mob);
            }
        }
        if (options.notify && creatures) {
            Mark nearest=null;
            int arrivals=0;
            for (Mark mark : marks) if (sightings.first(mark.mob.getUniqueID(), tick)) {
                if(nearest==null || mark.distance<nearest.distance) nearest=mark;
                arrivals++;
            }
            if (nearest!=null) {
                String summary = nearest.arrival();
                if (arrivals > 1) summary += " §7" + I18n.format(KEY+"more",arrivals-1);
                ClientNotices.chat(mc.player,new TextComponentString(I18n.format(KEY+"nearby",summary)));
            }
        }
        if(items) drops.finish(mc,marks);
    }

    private void classify(EntityLiving mob, double sq, boolean blight) {
        boolean rare = options.rare && rare(mob);
        int tier = options.champion ? MobTraits.tier(mob) : 0;
        if (!options.matchesTier(tier)) tier = 0;
        if (!rare && !blight && tier == 0) return;
        Mark mark = new Mark(mob, rare, tier, blight, Math.sqrt(sq), options, marks.size());
        marks.add(mark);
        MobGlow.mark(mob);
        if (options.glow && mark.showGlow && mark.distance <= options.glowRange) {
            if (options.glowLimit == 0) MobGlow.allow(mob);
            else closest.offer(mark, options.glowLimit);
        }
    }

    private boolean rare(EntityLiving mob) {
        if (options.selected.contains(Rare.GOLD) && MobTraits.golden(mob)) return true;
        if (options.selected.contains(Rare.LIBRARIAN) && mob instanceof EntityVillager
                && ((EntityVillager)mob).getProfessionForge() != null
                && "minecraft:librarian".equals(String.valueOf(((EntityVillager)mob).getProfessionForge().getRegistryName()))) return true;
        if(rareIds.isEmpty()) return false;
        Boolean known=rareClasses.get(mob.getClass());
        if(known!=null) return known;
        ResourceLocation id=EntityList.getKey(mob);
        boolean included=id!=null && rareIds.contains(id);
        rareClasses.put(mob.getClass(),included);
        return included;
    }

    @SubscribeEvent
    public void overlay(net.minecraftforge.client.event.RenderGameOverlayEvent.Post event) {
        if(event.getType()!=net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc=Minecraft.getMinecraft();
        if(world==mc.world && mc.currentScreen==null && !mc.gameSettings.hideGUI && options==ToolSettings.live.mobs)
            arrows.draw(event.getResolution());
        arrows.clear();
    }

    @SubscribeEvent
    public void render(RenderWorldLastEvent event) {
        arrows.clear();
        DropOptions loot=ToolSettings.live.drops;
        boolean point=loot.on(DropOptions.Flag.ENABLED) && loot.extras.contains(DropOptions.Extra.ARROWS);
        if (marks.isEmpty() || options != ToolSettings.live.mobs || (!boxesEnabled && !labelsEnabled && !point)) return;
        Minecraft mc = Minecraft.getMinecraft();
        Entity eye = mc.getRenderViewEntity();
        if (world != mc.world || eye == null || mc.gameSettings.hideGUI) return;
        float partial = event.getPartialTicks();
        if (boxesEnabled) OutlineBatch.draw(eye,partial,batch -> {
            for (Mark mark : marks) {
                Entity e=mark.mob;
                if(mark.color<0) continue;
                if(!alive(e)) { mark.box=null;continue; }
                mark.bounds(e.getEntityBoundingBox(),e instanceof EntityItem?.10:.04,
                        (e.lastTickPosX-e.posX)*(1-partial), (e.lastTickPosY-e.posY)*(1-partial),
                        (e.lastTickPosZ-e.posZ)*(1-partial));
                batch.box(mark.box,mark.color,.85f);
            }
        });
        drawnLabels=0;
        if (labelsEnabled || point) drawLabels(mc, eye, partial,point);
    }

    private boolean alive(Entity e) {
        return e.isEntityAlive() && world.getEntityByID(e.getEntityId())==e;
    }

    private void drawLabels(Minecraft mc, Entity eye, float partial,boolean point) {
        RenderManager rm = mc.getRenderManager();
        double x = eye.lastTickPosX + (eye.posX-eye.lastTickPosX)*partial;
        double y = eye.lastTickPosY + (eye.posY-eye.lastTickPosY)*partial;
        double z = eye.lastTickPosZ + (eye.posZ-eye.lastTickPosZ)*partial;
        float pitch = mc.gameSettings.thirdPersonView == 2 ? -rm.playerViewX : rm.playerViewX;
        GlStateManager.getFloat(GL11.GL_MODELVIEW_MATRIX, model);
        GlStateManager.getFloat(GL11.GL_PROJECTION_MATRIX, projection);
        layout.begin(model, projection, -rm.playerViewY, pitch);
        // Select labels using this frame's camera. Glow has its own, player-relative budget.
        for (Mark mark : marks) {
            Entity e=mark.mob;
            boolean arrow=point && e instanceof EntityItem;
            if(!mark.showLabel && !arrow) continue;
            // A drawn outline has already validated this entity in this render pass.
            if(boxesEnabled && mark.color>=0 ? mark.box==null : !alive(e)) continue;
            AxisAlignedBB box=e.getEntityBoundingBox();
            mark.dx=(box.minX+box.maxX)*.5-x+(e.lastTickPosX-e.posX)*(1-partial);
            mark.dy=box.maxY-y+.24+(e.lastTickPosY-e.posY)*(1-partial);
            mark.dz=(box.minZ+box.maxZ)*.5-z+(e.lastTickPosZ-e.posZ)*(1-partial);
            if(arrow) arrows.offer(layout,mark.dx,mark.dy-.24-(box.maxY-box.minY)*.5,mark.dz,mark.ink);
            if (mark.showLabel && layout.onScreen(mark.dx,mark.dy,mark.dz)) candidates.offer(mark);
        }
        if (candidates.isEmpty()) return;
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        boolean avoid=options.avoidOverlap || ToolSettings.live.drops.on(DropOptions.Flag.ENABLED);
        try {
            while (drawnLabels<LABEL_LIMIT && !candidates.isEmpty()) {
                Mark mark=candidates.poll();
                float scale = (float)Math.max(.025, eye.getDistance(mark.mob)*.003);
                double dx=mark.dx, dy=mark.dy, dz=mark.dz;
                String text = mark.label();
                if (mark.textWidth < 0) mark.textWidth = mc.fontRenderer.getStringWidth(text);
                if (avoid && !layout.accept(dx, dy, dz, scale, mark.textWidth, mc.fontRenderer.FONT_HEIGHT))
                    continue;
                drawnLabels++;
                GlStateManager.pushMatrix();
                try {
                    GlStateManager.translate(dx,dy,dz);
                    GlStateManager.rotate(-rm.playerViewY,0,1,0);
                    GlStateManager.rotate(pitch,1,0,0);
                    GlStateManager.scale(-scale,-scale,scale);
                    mc.fontRenderer.drawStringWithShadow(text,-mark.textWidth/2f,-10,mark.ink);
                } finally {
                    GlStateManager.popMatrix();
                }
            }
        } finally {
            candidates.clear();
            GlStateManager.color(1,1,1,1);
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
        }
    }
}
