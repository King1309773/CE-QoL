package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import static dev.rlcraftceaddons.ceqol.client.tools.DropOptions.Rule;

/** At most one completed item catalog. Never retain a picker, a world, or a partially read HEI list. */
final class DropCatalogCache {
    static final DropCatalogCache INSTANCE=new DropCatalogCache();
    private static final int LIFETIME=1200;
    private DropCatalog cached;
    private int generation, idle;

    void register() {
        IResourceManager resources=Minecraft.getMinecraft().getResourceManager();
        if(resources instanceof IReloadableResourceManager)
            ((IReloadableResourceManager)resources).registerReloadListener(manager->invalidate());
    }
    int version() { return generation; }
    void invalidate() { cached=null; idle=0; generation++; }
    DropCatalog open(Rule rule,Set<String> selected) {
        if(rule==Rule.ITEMS && cached!=null) {
            idle=LIFETIME;
            return cached;
        }
        return new DropCatalog(rule,selected);
    }
    void remember(DropCatalog catalog,int version) {
        if(version==generation && catalog.cacheable()) {
            cached=catalog;
            idle=LIFETIME;
        }
    }
    @SubscribeEvent public void unload(WorldEvent.Unload event) {
        if(event.getWorld().isRemote) invalidate();
    }
    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
        if(event.phase==TickEvent.Phase.END && idle>0 && --idle==0) cached=null;
    }
}
