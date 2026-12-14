package dev.rlcraftceaddons.ceqol.compat.rs;

import net.minecraft.nbt.NBTTagCompound;

/** A read-only rejection filter; RS still decides equality including capabilities. */
final class QualityNbtFilter {
    private static final String QUALITY = "Quality";

    private QualityNbtFilter() {
    }

    static boolean mayMatch(NBTTagCompound sample, NBTTagCompound candidate) {
        if (nonQualitySize(sample) != nonQualitySize(candidate)) return false;
        if (sample == null) return true;
        for (String key : sample.getKeySet()) {
            if (!QUALITY.equals(key)
                    && (candidate == null || !sample.getTag(key).equals(candidate.getTag(key)))) {
                return false;
            }
        }
        return true;
    }

    private static int nonQualitySize(NBTTagCompound tag) {
        return tag == null ? 0 : tag.getSize() - (tag.hasKey(QUALITY) ? 1 : 0);
    }
}
