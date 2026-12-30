package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Share only coincident scans. No stale positions and no tile references between ticks. */
public final class TileScans {
    private final ContainerHighlights containers;
    private final SpawnerAlerts spawners;
    private final List<TileEntity> candidates = new ArrayList<>();

    TileScans(ContainerHighlights containers, SpawnerAlerts spawners) {
        this.containers=containers;
        this.spawners=spawners;
    }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc=Minecraft.getMinecraft();
        boolean boxes=containers.due(mc);
        boolean alerts=spawners.due(mc);
        if (boxes && alerts && Feature.TILE_SCAN.enabled()) {
            try {
                containers.scan(mc,candidates);
                spawners.scan(mc,candidates);
            } finally {
                candidates.clear();
            }
        } else {
            if (boxes) containers.scan(mc,null);
            if (alerts) spawners.scan(mc,mc.world.loadedTileEntityList);
        }
    }
}
