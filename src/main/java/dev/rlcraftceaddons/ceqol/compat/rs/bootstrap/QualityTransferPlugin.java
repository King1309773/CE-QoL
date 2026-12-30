package dev.rlcraftceaddons.ceqol.compat.rs.bootstrap;

import dev.rlcraftceaddons.ceqol.presets.SharedSettingsService;
import dev.rlcraftceaddons.ceqol.compat.freecam.bootstrap.FreeCamCullingTransformer;
import dev.rlcraftceaddons.ceqol.compat.glow.bootstrap.MobGlowTransformer;
import dev.rlcraftceaddons.ceqol.compat.ime.bootstrap.ImeTextFieldTransformer;
import java.io.File;
import java.io.IOException;
import java.util.Map;
import net.minecraftforge.fml.relauncher.FMLLaunchHandler;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;

@IFMLLoadingPlugin.Name("RS Quality Transfer")
@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.SortingIndex(1100)
@IFMLLoadingPlugin.TransformerExclusions({"dev.rlcraftceaddons.ceqol.compat.rs.bootstrap.",
        "dev.rlcraftceaddons.ceqol.compat.freecam.bootstrap.",
        "dev.rlcraftceaddons.ceqol.compat.glow.bootstrap.",
        "dev.rlcraftceaddons.ceqol.compat.ime.bootstrap.",
        "dev.rlcraftceaddons.ceqol.compat.memory.bootstrap.",
        "dev.rlcraftceaddons.ceqol.compat.champions.bootstrap.",
        "dev.rlcraftceaddons.ceqol.compat.client.bootstrap."})
public final class QualityTransferPlugin implements IFMLLoadingPlugin {
    @Override
    public String[] getASMTransformerClass() {
        return new String[]{TransferTransformer.class.getName(), FreeCamCullingTransformer.class.getName(),
                ImeTextFieldTransformer.class.getName(), MobGlowTransformer.class.getName(),
                "dev.rlcraftceaddons.ceqol.compat.memory.bootstrap.NetherStructureTransformer",
                "dev.rlcraftceaddons.ceqol.compat.champions.bootstrap.ChampionTransformer",
                "dev.rlcraftceaddons.ceqol.compat.champions.bootstrap.InControlTransformer",
                "dev.rlcraftceaddons.ceqol.compat.champions.bootstrap.InfernalTransformer",
                "dev.rlcraftceaddons.ceqol.compat.champions.bootstrap.PierceTransformer",
                "dev.rlcraftceaddons.ceqol.compat.champions.bootstrap.ParasiteEffectTransformer",
                "dev.rlcraftceaddons.ceqol.compat.client.bootstrap.ClientExtrasTransformer",
                "dev.rlcraftceaddons.ceqol.compat.client.bootstrap.PackRenderTransformer",
                "dev.rlcraftceaddons.ceqol.compat.client.bootstrap.SessionTransformer",
                "dev.rlcraftceaddons.ceqol.compat.client.bootstrap.ItemLockTransformer"};
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
        Object directory = data.get("mcLocation");
        if (FMLLaunchHandler.side() != Side.CLIENT || !(directory instanceof File)) return;
        try {
            SharedSettingsService.applyOnStartup(((File) directory).toPath().resolve("config"));
        } catch (IOException | RuntimeException failure) {
            LogManager.getLogger("CEQoL").error("Could not apply queued helper mod settings", failure);
        }
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
