package com.northwestwind.forgeautofish.handler;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;

/** Uses Eternal Abyss's live pool configuration and its own bite-time check. */
final class EternalAbyssFishingPool {
    private static final String MOD_ID = "celestial_artifacts";
    private static final EternalAbyssFishingPool RULE = connect();

    private final Field enabled;
    private final Field width;
    private final Field length;
    private final Field depth;
    private final Method qualifies;

    private EternalAbyssFishingPool(Class<?> config, Class<?> helper) throws ReflectiveOperationException {
        enabled = config.getField("fishingPoolRequirementEnabled");
        width = config.getField("fishingPoolMinWidth");
        length = config.getField("fishingPoolMinLength");
        depth = config.getField("fishingPoolMinDepth");
        qualifies = helper.getMethod("isPoolLargeEnough", World.class, BlockPos.class);
    }

    static ITextComponent warning(World world, BlockPos pos) {
        if (RULE == null) {
            return Loader.isModLoaded(MOD_ID) ? FishingWaterHints.hint("unknown_rules") : null;
        }
        try {
            return RULE.check(world, pos);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failingApi) {
            return FishingWaterHints.hint("unknown_rules");
        }
    }

    private ITextComponent check(World world, BlockPos pos) throws ReflectiveOperationException {
        if (!enabled.getBoolean(null)) return null;
        int x = Math.max(1, width.getInt(null));
        int z = Math.max(1, length.getInt(null));
        int y = Math.max(1, depth.getInt(null));

        // The helper can visit as many as minimum span minus one blocks in either direction.
        // Check those two lines before asking it to read the world.
        if (!world.isAreaLoaded(pos.west(x - 1), pos.east(x - 1), false)
                || !world.isAreaLoaded(pos.north(z - 1), pos.south(z - 1), false)) {
            return FishingWaterHints.hint("unloaded");
        }
        return Boolean.TRUE.equals(qualifies.invoke(null, world, pos))
                ? null : FishingWaterHints.hint("pool", x, z, y);
    }

    private static EternalAbyssFishingPool connect() {
        if (!Loader.isModLoaded(MOD_ID)) return null;
        try {
            return new EternalAbyssFishingPool(
                    Class.forName("com.zzt.eternal_abyss.config.ModConfig"),
                    Class.forName("com.zzt.eternal_abyss.util.FishingHelper"));
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            LogManager.getLogger("CEQoL").debug("Eternal Abyss fishing pool check unavailable", unavailable);
            return null;
        }
    }
}
