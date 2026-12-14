package dev.rlcraftceaddons.ceqol.compat;

import dev.rlcraftceaddons.ceqol.compat.lang.SupplementalChinesePack;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import jeresources.util.FakeMerchant;
import luckified.mixin.vanilla.EntityVillagerAccessor;
import net.minecraft.util.ResourceLocation;
import org.embeddedt.vintagefix.dynamicresources.ICachedResourcePack;
import org.junit.Test;
import static org.junit.Assert.*;

public class OptionalModCompatibilityTest {
    @Test public void previewMerchantHasNoBuyingPlayer() {
        FakeMerchant merchant = new FakeMerchant();
        merchant.setCustomer(null);
        assertNull(merchant.getCustomer());
        assertNull(((EntityVillagerAccessor) merchant).getLastBuyingPlayer());
    }

    @Test public void everyScanListsOnlyReadableChineseAssets() throws Exception {
        SupplementalChinesePack pack = new SupplementalChinesePack();
        ICachedResourcePack cached = pack;
        Set<String> expected = new HashSet<>(Arrays.asList("elementalend", "jei", "qualitytools",
                "refinedstorage", "smoothfont", "waila"));
        assertEquals(expected, pack.getResourceDomains());
        assertEquals(expected.size(), cached.getAllPaths().count());
        Set<String> paths = cached.getAllPaths().collect(Collectors.toSet());
        for (String domain : expected) {
            assertTrue(paths.contains("assets/" + domain + "/lang/zh_cn.lang"));
            ResourceLocation file = new ResourceLocation(domain, "lang/zh_cn.lang");
            assertTrue(pack.resourceExists(file));
            try (InputStream input = pack.getInputStream(file)) {
                assertTrue(input.read() >= 0);
            }
            assertFalse(pack.resourceExists(new ResourceLocation(domain, "lang/en_us.lang")));
        }
    }

    @Test(expected = FileNotFoundException.class)
    public void otherDomainsStayOutOfTheSupplement() throws Exception {
        new SupplementalChinesePack().getInputStream(new ResourceLocation("minecraft", "lang/zh_cn.lang"));
    }
}
