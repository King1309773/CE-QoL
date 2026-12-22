package dev.rlcraftceaddons.ceqol.compat.memory;

import dev.rlcraftceaddons.ceqol.config.Feature;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

/** The holder initializes once. Changing the setting therefore requires a full restart. */
public final class NetherStructures {
    private NetherStructures() {}

    public static final String SUPPORTED_VERSION = "0.0.6";

    public static boolean supports(String version) {
        return SUPPORTED_VERSION.equals(version);
    }

    private static boolean enabled() {
        ModContainer nb = Loader.instance().getIndexedModList().get("nb");
        return nb != null && supports(nb.getVersion()) && Feature.NETHER_CLEANUP.enabled();
    }

    public static WorldServer retain(WorldServer original) {
        return enabled() ? null : original;
    }

    public static WorldServer resolve(WorldServer original, World source) {
        return original != null ? original : source.getMinecraftServer().getWorld(0);
    }

    // Reuse the current server's TemplateManager cache, not another save's generator-local template.
    public static Template cached(Template original) {
        return enabled() ? null : original;
    }
}
