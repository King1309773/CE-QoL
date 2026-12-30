package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.*;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Only the client thread touches the world. Draw from a snapshot, never scan in a render event. */
public final class ContainerHighlights {
    private final KeyBinding toggle = new KeyBinding("ceqol.tools.key", 0, "CE QoL");
    private final List<AxisAlignedBB> boxes = new ArrayList<>();
    private final Map<BlockPos, Block> opened = new LinkedHashMap<BlockPos, Block>() {
        @Override protected boolean removeEldestEntry(Map.Entry<BlockPos, Block> eldest) {
            return size() > 1024;
        }
    };
    private final Map<Block,Boolean> filters=new IdentityHashMap<>();
    private World world;
    private ToolSettings previous;
    private BlockPos pending;
    private Block pendingBlock;
    private int waitTicks, scanTicks;
    private boolean hidden, active;

    ContainerHighlights() { ClientRegistry.registerKeyBinding(toggle); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void clicked(PlayerInteractEvent.RightClickBlock event) {
        if (!active || event.getWorld() != world || event.getEntityPlayer() != Minecraft.getMinecraft().player) return;
        pending = null;
        BlockPos pos = event.getPos();
        ToolSettings t = ToolSettings.live;
        if (!t.skipOpened || !world.isBlockLoaded(pos)) return;
        Block block = world.getBlockState(pos).getBlock();
        if (listed(t, block)) {
            pending = pos.toImmutable();
            pendingBlock = block;
            waitTicks = 40;
        }
    }

    private boolean listed(ToolSettings t, Block block) {
        Boolean known=filters.get(block);
        if(known!=null && previous==t) return known;
        ResourceLocation name=block.getRegistryName();
        boolean match=name!=null && t.blocks.contains(name.toString());
        if(previous==t) filters.put(block,match);
        return match;
    }

    private void checkOpen(Minecraft mc) {
        if (pending == null) return;
        if (--waitTicks <= 0 || !world.isBlockLoaded(pending)
                || world.getBlockState(pending).getBlock() != pendingBlock) {
            pending = null;
            return;
        }
        if (mc.currentScreen == null) return;
        if (mc.currentScreen instanceof GuiContainer && !(mc.currentScreen instanceof GuiInventory)
                && !(mc.currentScreen instanceof GuiContainerCreative)
                && (!(pendingBlock instanceof BlockChest) || mc.currentScreen instanceof GuiChest)
                && mc.player.openContainer != mc.player.inventoryContainer
                && ((GuiContainer)mc.currentScreen).inventorySlots == mc.player.openContainer) {
            opened.put(pending, pendingBlock);
            if (pendingBlock instanceof BlockChest) {
                for (EnumFacing dir : EnumFacing.Plane.HORIZONTAL) {
                    BlockPos neighbor = pending.offset(dir);
                    if (world.isBlockLoaded(neighbor) && world.getBlockState(neighbor).getBlock() == pendingBlock)
                        opened.put(neighbor, pendingBlock);
                }
            }
            scanTicks = 0;
        }
        pending = null;
    }

    boolean due(Minecraft mc) {
        ToolSettings t = ToolSettings.live;
        if (world != mc.world || previous != t) {
            if (world != mc.world) opened.clear();
            world = mc.world;
            previous = t;
            filters.clear();
            hidden = false;
            scanTicks = 0;
            pending = null;
            boxes.clear();
        }
        boolean ready = t.containers && world != null && mc.player != null && !ClientTools.BLUE.active();
        while (toggle.isPressed()) {
            if (ready && mc.currentScreen == null) {
                hidden = !hidden;
                ClientNotices.show(mc.player,"containers",new TextComponentTranslation(hidden
                        ? "ceqol.tools.hidden" : "ceqol.tools.shown"), false);
            }
        }
        active = ready && !hidden && t.opacity > 0;
        if (!active) {
            if (!boxes.isEmpty()) boxes.clear();
            pending = null;
            scanTicks = 0;
            return false;
        }
        checkOpen(mc);
        if (--scanTicks > 0) return false;
        scanTicks = 10;
        boxes.clear();
        if (t.skipOpened) opened.entrySet().removeIf(e -> world.isBlockLoaded(e.getKey())
                && world.getBlockState(e.getKey()).getBlock() != e.getValue());
        return true;
    }

    void scan(Minecraft mc, List<TileEntity> spawners) {
        ToolSettings t = ToolSettings.live;
        for (TileEntity te : world.loadedTileEntityList) {
            if (te == null || te.isInvalid()) continue;
            BlockPos pos = te.getPos();
            if (mc.player.getDistanceSqToCenter(pos) > t.range * t.range || !world.isBlockLoaded(pos)) continue;
            if (spawners!=null && te instanceof net.minecraft.tileentity.TileEntityMobSpawner) spawners.add(te);
            if (t.skipOpened && opened.containsKey(pos)) continue;
            Block block = te.getBlockType();
            if (!listed(t, block)) continue;
            if (block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST) {
                // Only reuse vanilla's checked adjacency inside one chunk. At chunk
                // edges or after a block update fall back to checking both halves.
                if(te instanceof TileEntityChest && single((TileEntityChest)te,pos)) {
                    boxes.add(new AxisAlignedBB(pos.getX()+.05,pos.getY(),pos.getZ()+.05,
                            pos.getX()+.95,pos.getY()+.89,pos.getZ()+.95));
                } else addChest(mc, t, pos, block);
            } else {
                boxes.add(new AxisAlignedBB(pos).shrink(0.025));
            }
        }
    }

    private static boolean single(TileEntityChest chest,BlockPos pos) {
        int x=pos.getX()&15,z=pos.getZ()&15;
        return x!=0 && x!=15 && z!=0 && z!=15 && chest.adjacentChestChecked
                && chest.adjacentChestXNeg==null && chest.adjacentChestXPos==null
                && chest.adjacentChestZNeg==null && chest.adjacentChestZPos==null;
    }

    private void addChest(Minecraft mc, ToolSettings t, BlockPos pos, Block block) {
        AxisAlignedBB box = new AxisAlignedBB(pos);
        for (EnumFacing dir : EnumFacing.Plane.HORIZONTAL) {
            BlockPos other = pos.offset(dir);
            if (!world.isBlockLoaded(other) || world.getBlockState(other).getBlock() != block) continue;
            if (t.skipOpened && opened.containsKey(other)) return;
            // A double chest is one inventory. Either half may be just outside the range.
            if (pos.compareTo(other) > 0 && mc.player.getDistanceSqToCenter(other) <= t.range * t.range) return;
            box = box.union(new AxisAlignedBB(other));
            break;
        }
        boxes.add(new AxisAlignedBB(box.minX + .05, box.minY, box.minZ + .05,
                box.maxX - .05, box.maxY - .11, box.maxZ - .05));
    }

    @SubscribeEvent
    public void render(RenderWorldLastEvent event) {
        if (boxes.isEmpty() || !active) return;
        Minecraft mc = Minecraft.getMinecraft();
        Entity eye = mc.getRenderViewEntity();
        ToolSettings t = ToolSettings.live;
        if (eye == null || world != mc.world || t != previous || mc.gameSettings.hideGUI) return;
        OutlineBatch.draw(eye, event.getPartialTicks(), batch -> {
            for (AxisAlignedBB box : boxes) batch.box(box, t.color, t.opacity / 100f);
        });
    }
}
