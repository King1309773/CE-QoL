package dev.rlcraftceaddons.ceqol.client.tools;

import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.network.datasync.DataParameter;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

/** Only the client thread reads the current set. Never set entity flags or change scoreboard teams. */
public final class MobGlow {
    private static final Set<Entity> targets = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<Entity> allowed = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<Entity> items = Collections.newSetFromMap(new IdentityHashMap<>());
    static void item(Entity e) { items.add(e); }
    private static MobOptions current;

    static void reset(MobOptions options) {
        items.clear();
        targets.clear();
        allowed.clear();
        current = options;
    }

    static void mark(Entity mob) { targets.add(mob); }

    static void allow(Entity mob) { allowed.add(mob); }

    public static boolean visible(Entity mob) {
        boolean original = mob.isGlowing();
        if (!items.isEmpty() && items.contains(mob)) {
            Minecraft mc=Minecraft.getMinecraft();
            return original || current==ToolSettings.live.mobs && mob.world==mc.world
                    && mob.isEntityAlive() && !mc.gameSettings.hideGUI;
        }
        if (!targets.contains(mob) || current != ToolSettings.live.mobs || !mob.isEntityAlive()) return original;
        Minecraft mc = Minecraft.getMinecraft();
        if (mob.world != mc.world) return original;
        if (current.glow && !mc.gameSettings.hideGUI && allowed.contains(mob)) return true;
        return original && !Debris.onlyClientGlow(mob);
    }

    /** Keep synchronized glow (including potions) and vanilla local glow, even on DebrisClient targets. */
    private static final class Debris {
        private static final Field CLIENT = field("clientGlowing");
        private static final Field LOCAL = CLIENT == null ? null : field("field_184238_ar");
        private static final Field FLAGS = CLIENT == null ? null : field("field_184240_ax");

        private static Field field(String name) {
            try {
                Field f = name.startsWith("field_") ? ObfuscationReflectionHelper.findField(Entity.class,name)
                        : Entity.class.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
                return null;
            }
        }

        @SuppressWarnings("unchecked")
        static boolean onlyClientGlow(Entity mob) {
            if (CLIENT == null || LOCAL == null || FLAGS == null) return false;
            try {
                if (!CLIENT.getBoolean(mob) || LOCAL.getBoolean(mob)) return false;
                DataParameter<Byte> flags = (DataParameter<Byte>)FLAGS.get(null);
                return (mob.getDataManager().get(flags) & 0x40) == 0;
            } catch (ReflectiveOperationException | RuntimeException incompatible) {
                return false;
            }
        }
    }
}
