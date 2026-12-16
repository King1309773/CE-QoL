package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.Loader;

public final class VisualOptions {
    public static boolean nausea(boolean active) { return active && !Feature.HIDE_NAUSEA.enabled(); }
    public static boolean blindness(boolean active) { return active && !Feature.HIDE_BLINDNESS.enabled(); }

    // Only the living model render pass. Players, armor stands and game logic are unaffected.
    public static boolean invisible(EntityLivingBase entity, boolean hidden) {
        return hidden && !(Feature.SHOW_INVISIBLE_MOBS.enabled() && entity instanceof EntityLiving);
    }

    public static String miniName(Biome biome, String original) {
        if (!Feature.XAERO_BIOMES.enabled()) return original;
        if (Loader.isModLoaded("debrisclient")) {
            try {
                if (ExistingLine.visible()) return original;
            } catch (LinkageError | RuntimeException ignored) { return original; }
        }
        return worldName(biome,original);
    }

    // Xaero is optional. DebrisClient can add its own, separately switchable translation line.
    private static final class ExistingLine {
        static boolean visible() {
            xaero.hud.minimap.info.InfoDisplay<?> line = xaero.common.HudMod.INSTANCE.getMinimap()
                    .getInfoDisplays().getManager().get("biome_translated_name");
            return line != null && Boolean.TRUE.equals(line.getEffectiveState());
        }
    }

    public static String worldName(Biome biome, String original) {
        if (!Feature.XAERO_BIOMES.enabled() || biome==null
                || !"zh_cn".equals(Minecraft.getMinecraft().getLanguageManager().getCurrentLanguage().getLanguageCode()))
            return original;
        ResourceLocation id=biome.getRegistryName();
        if (id==null) return original;
        String key="biome."+id+".name";
        if (I18n.hasKey(key)) {
            String translated=I18n.format(key);
            if (!translated.isEmpty() && !translated.equals(key)) return translated;
        }
        return fallback(id.toString(),original);
    }

    static String fallback(String id,String original) {
        return Names.table.getProperty(id.replace(':','.'),original);
    }

    private static final class Names {
        static final Properties table = new Properties();
        static {
            try (InputStream source=VisualOptions.class.getResourceAsStream("/assets/ceqol/biomes/zh_cn.properties")) {
                if (source!=null) table.load(new InputStreamReader(source,StandardCharsets.UTF_8));
            } catch (IOException ignored) { /* Keep Xaero's text if the bundled map is absent. */ }
        }
    }
}
