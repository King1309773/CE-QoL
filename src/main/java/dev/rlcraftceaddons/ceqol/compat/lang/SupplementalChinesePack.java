package dev.rlcraftceaddons.ceqol.compat.lang;

import com.google.common.collect.ImmutableSet;
import java.awt.image.BufferedImage;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.data.IMetadataSection;
import net.minecraft.client.resources.data.MetadataSerializer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.common.Optional;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.embeddedt.vintagefix.dynamicresources.ICachedResourcePack;

/** Installs third-party translations at CE QoL's default pack priority. */
@Optional.Interface(modid = "vintagefix", iface = "org.embeddedt.vintagefix.dynamicresources.ICachedResourcePack")
public final class SupplementalChinesePack implements IResourcePack, ICachedResourcePack {
    private static final String LANGUAGE = "lang/zh_cn.lang";
    private static final Set<String> DOMAINS = ImmutableSet.of(
            "elementalend", "jei", "qualitytools", "refinedstorage", "smoothfont", "waila");

    public static void install() {
        Minecraft mc = Minecraft.getMinecraft();
        List<IResourcePack> defaults = ReflectionHelper.getPrivateValue(
                Minecraft.class, mc, "defaultResourcePacks", "field_110449_ao");
        IResourcePack base = FMLClientHandler.instance().getResourcePackFor("ceqol");
        int position = defaults.indexOf(base);
        defaults.add(position < 0 ? defaults.size() : position + 1, new SupplementalChinesePack());
    }

    private static String assetPath(String domain) {
        return "assets/" + domain + "/" + LANGUAGE;
    }

    // VintageFix filters this stream independently for each scan.
    @Override public Stream<String> getAllPaths() {
        return DOMAINS.stream().map(SupplementalChinesePack::assetPath);
    }

    @Override public boolean resourceExists(ResourceLocation location) {
        return LANGUAGE.equals(location.getPath()) && DOMAINS.contains(location.getNamespace());
    }

    @Override public InputStream getInputStream(ResourceLocation location) throws FileNotFoundException {
        InputStream stream = resourceExists(location)
                ? getClass().getResourceAsStream("/ceqol-translations/" + assetPath(location.getNamespace())) : null;
        if (stream == null) throw new FileNotFoundException(location.toString());
        return stream;
    }

    @Override public Set<String> getResourceDomains() { return DOMAINS; }
    @Override public String getPackName() { return "CE QoL Chinese supplements"; }
    @Override public BufferedImage getPackImage() { return null; }
    @Override public <T extends IMetadataSection> T getPackMetadata(MetadataSerializer serializer, String section) {
        return null;
    }
}
