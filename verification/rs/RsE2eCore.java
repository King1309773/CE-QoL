package smoke;

import java.util.Map;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.TransformerExclusions({"smoke.RsE2eCore", "smoke.RsTimingTransformer"})
public final class RsE2eCore implements IFMLLoadingPlugin {
    public String[] getASMTransformerClass() { return new String[]{"smoke.RsTimingTransformer"}; }
    public String getModContainerClass() { return null; }
    public String getSetupClass() { return null; }
    public void injectData(Map<String,Object> data) { }
    public String getAccessTransformerClass() { return null; }
}
