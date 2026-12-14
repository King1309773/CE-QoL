package dev.rlcraftceaddons.reforgingquality;

import com.tmtravlr.qualitytools.config.QualityEntry;
import com.tmtravlr.qualitytools.config.QualityType;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import org.apache.logging.log4j.LogManager;

/** Reads the effective weights without rolling or writing to the real quality pool. */
final class ReforgeLuck {
    private static final ReforgeLuck BASE = new ReforgeLuck(null, 0);
    private final QualityType calculator;
    private final float storedLuck;

    private ReforgeLuck(QualityType calculator, float storedLuck) {
        this.calculator = calculator;
        this.storedLuck = storedLuck;
    }

    static ReforgeLuck forStack(ItemStack stack) {
        if (!Loader.isModLoaded("luckified")) return BASE;
        Access access = Luckified.ACCESS;
        if (access == null) return null;
        try {
            float multiplier = access.multiplier.getFloat(access.config);
            // Luckified 1.1.0 divides every weight by min(1, multiplier).
            if (!Float.isFinite(multiplier) || multiplier <= 0) return null;
            NBTTagCompound tag = stack.getTagCompound();
            float luck = tag == null ? 0 : tag.getFloat("reforgingLuck");
            if (!Float.isFinite(luck)) return null;

            // Luckified snapshots the player's luck into the slot stack on a container click.
            // The redirected method reads its instance's luck field and the live Luckified config.
            QualityType calculator = new QualityType();
            access.playerLuck.setFloat(calculator, luck);
            return new ReforgeLuck(calculator, luck);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            return null;
        }
    }

    int weight(QualityEntry entry) {
        if (calculator == null) return entry.weight;
        try {
            return (Integer) Luckified.ACCESS.changeWeights.invoke(calculator, entry);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            return Integer.MIN_VALUE;
        }
    }

    float value() {
        return storedLuck;
    }

    boolean modified() {
        return calculator != null;
    }

    private static final class Luckified {
        static final Access ACCESS = findAccess();
    }

    private static Access findAccess() {
        ModContainer mod = Loader.instance().getIndexedModList().get("luckified");
        if (mod == null || !"1.1.0".equals(mod.getVersion())) return null;
        try {
            Class<QualityType> type = QualityType.class;
            Method changeWeights = null;
            boolean extractsLuck = false;
            for (Method method : type.getDeclaredMethods()) {
                String name = method.getName();
                if (name.startsWith("redirect$") && name.endsWith("$changeWeights")
                        && method.getReturnType() == int.class && method.getParameterCount() == 1
                        && method.getParameterTypes()[0] == QualityEntry.class && fromLuckified(method)) {
                    if (changeWeights != null) return null;
                    changeWeights = method;
                } else if (name.startsWith("handler$") && name.endsWith("$extractLuck")
                        && method.getReturnType() == void.class && method.getParameterCount() == 3
                        && method.getParameterTypes()[0] == ItemStack.class
                        && method.getParameterTypes()[1] == boolean.class && fromLuckified(method)) {
                    extractsLuck = true;
                }
            }
            if (changeWeights == null || !extractsLuck || Modifier.isStatic(changeWeights.getModifiers())) return null;
            Field playerLuck = type.getField("playerLuck");
            if (playerLuck.getType() != float.class || Modifier.isStatic(playerLuck.getModifiers())) return null;
            Class<?> modConfig = Class.forName("luckified.ModConfig", false, type.getClassLoader());
            Object config = modConfig.getField("qualityTools").get(null);
            Field multiplier = config.getClass().getField("rareQualityWeightPerLuck");
            changeWeights.setAccessible(true);
            return new Access(changeWeights, playerLuck, config, multiplier);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            LogManager.getLogger("CE QoL Reforge").debug("Could not read Luckified's reforge weights", failure);
            return null;
        }
    }

    private static boolean fromLuckified(Method method) throws ReflectiveOperationException {
        for (Annotation annotation : method.getDeclaredAnnotations()) {
            Class<? extends Annotation> type = annotation.annotationType();
            if ("org.spongepowered.asm.mixin.transformer.meta.MixinMerged".equals(type.getName())) {
                return "luckified.mixin.modded.QualityTypeMixin".equals(type.getMethod("mixin").invoke(annotation));
            }
        }
        return false;
    }

    private static final class Access {
        final Method changeWeights;
        final Field playerLuck;
        final Object config;
        final Field multiplier;

        Access(Method changeWeights, Field playerLuck, Object config, Field multiplier) {
            this.changeWeights = changeWeights;
            this.playerLuck = playerLuck;
            this.config = config;
            this.multiplier = multiplier;
        }
    }
}
