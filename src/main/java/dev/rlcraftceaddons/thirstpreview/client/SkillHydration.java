package dev.rlcraftceaddons.thirstpreview.client;

import crafttweaker.CraftTweakerAPI;
import crafttweaker.api.event.MTEventManager;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.registries.IForgeRegistry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Optional reader for the skill bonus in the verified v涛.4 consumption script. */
final class SkillHydration {
    private static final Logger LOG = LogManager.getLogger("CE QoL Skill Hydration");
    private static final String API = "codersafterdark.reskillable.api.";
    private static final ResourceLocation GREEN_THUMB = new ResourceLocation("reskillable", "green_thumb");
    // Green Thumb exists in stock Reskillable but has a different effect there.
    private static final String PACK_SCRIPT_SHA256 = "fdcd1e4a49830fb374694becec29c8fc7ef820219e9bc2807647d3540681a23a";

    private final Object trait;
    private final Object farming;
    private final Method getData;
    private final Method getSkillInfo;
    private final Method isUnlocked;
    private boolean unavailable;

    private SkillHydration() throws ReflectiveOperationException {
        Class<?> registries = Class.forName(API + "ReskillableRegistries");
        IForgeRegistry<?> unlockables = (IForgeRegistry<?>) registries.getField("UNLOCKABLES").get(null);
        trait = unlockables.getValue(GREEN_THUMB);
        Class<?> unlockable = Class.forName(API + "unlockable.Unlockable");
        farming = trait == null ? null : unlockable.getMethod("getParentSkill").invoke(trait);
        getData = Class.forName(API + "data.PlayerDataHandler").getMethod("get", EntityPlayer.class);
        getSkillInfo = Class.forName(API + "data.PlayerData").getMethod("getSkillInfo", Class.forName(API + "skill.Skill"));
        isUnlocked = Class.forName(API + "data.PlayerSkillInfo").getMethod("isUnlocked", unlockable);
    }

    static SkillHydration detect(Path gameDir) {
        if (!Loader.isModLoaded("reskillable") || !Loader.isModLoaded("compatskills")
                || !Loader.isModLoaded("crafttweaker")) return null;
        Path script = gameDir.resolve("scripts/custom_skills.zs");
        try {
            if (!matchesPackScript(script)) return null;
            SkillHydration skill = new SkillHydration();
            return skill.farming == null ? null : skill;
        } catch (IOException | ReflectiveOperationException | RuntimeException | LinkageError failure) {
            LOG.warn("Could not enable the pack skill's hydration preview", failure);
            return null;
        }
    }

    private static boolean matchesPackScript(Path script) throws IOException {
        if (!Files.isRegularFile(script) || Files.size(script) > 64 * 1024) return false;
        String text = new String(Files.readAllBytes(script), StandardCharsets.UTF_8).replace("\r\n", "\n");
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte value : digest) {
                hex.append(Character.forDigit((value >>> 4) & 15, 16));
                hex.append(Character.forDigit(value & 15, 16));
            }
            return PACK_SCRIPT_SHA256.contentEquals(hex);
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException("SHA-256 unavailable", failure);
        }
    }

    boolean activeFor(EntityPlayer player) {
        if (unavailable) return false;
        try {
            if (!(CraftTweakerAPI.events instanceof MTEventManager)
                    || !((MTEventManager) CraftTweakerAPI.events).hasEntityLivingUseItemFinish()) return false;
            Object data = getData.invoke(null, player);
            Object info = data == null ? null : getSkillInfo.invoke(data, farming);
            return info != null && Boolean.TRUE.equals(isUnlocked.invoke(info, trait));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            unavailable = true;
            LOG.warn("Could not read the pack skill's unlock state", failure);
            return false;
        }
    }
}
