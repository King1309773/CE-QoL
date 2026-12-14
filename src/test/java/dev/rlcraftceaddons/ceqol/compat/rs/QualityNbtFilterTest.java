package dev.rlcraftceaddons.ceqol.compat.rs;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import org.junit.Test;
import static org.junit.Assert.*;

public class QualityNbtFilterTest {
    private static NBTTagCompound quality() {
        NBTTagCompound root = new NBTTagCompound();
        NBTTagCompound quality = new NBTTagCompound();
        quality.setString("Name", "quality.legendary.name");
        root.setTag("Quality", quality);
        return root;
    }

    @Test public void rejectsAdditionalNonQualityData() {
        NBTTagCompound candidate = quality();
        candidate.setInteger("variant", 17);
        assertFalse(QualityNbtFilter.mayMatch(null, candidate));
        assertFalse(QualityNbtFilter.mayMatch(new NBTTagCompound(), candidate));
    }

    @Test public void rejectsDifferentNamesValuesAndTypes() {
        NBTTagCompound sample = new NBTTagCompound();
        sample.setInteger("variant", 17);
        NBTTagCompound candidate = quality();
        candidate.setInteger("other", 17);
        assertFalse(QualityNbtFilter.mayMatch(sample, candidate));
        candidate.removeTag("other");
        candidate.setInteger("variant", 18);
        assertFalse(QualityNbtFilter.mayMatch(sample, candidate));
        candidate.setString("variant", "17");
        assertFalse(QualityNbtFilter.mayMatch(sample, candidate));
    }

    @Test public void permitsEqualDataAndIgnoresOnlyTopLevelQuality() {
        NBTTagCompound sample = new NBTTagCompound();
        NBTTagCompound display = new NBTTagCompound();
        display.setString("Name", "named ingredient");
        NBTTagList lore = new NBTTagList();
        lore.appendTag(new NBTTagString("keep me"));
        display.setTag("Lore", lore);
        sample.setTag("display", display);
        sample.setIntArray("ids", new int[]{2, 7});
        NBTTagCompound candidate = sample.copy();
        candidate.setTag("Quality", quality().getCompoundTag("Quality"));
        NBTTagCompound originalSample = sample.copy(), originalCandidate = candidate.copy();
        assertTrue(QualityNbtFilter.mayMatch(sample, candidate));
        assertEquals(originalSample, sample);
        assertEquals(originalCandidate, candidate);
        candidate.getCompoundTag("display").setString("Name", "changed");
        assertFalse(QualityNbtFilter.mayMatch(sample, candidate));
        candidate = originalCandidate.copy();
        candidate.getCompoundTag("display").setTag("Quality", new NBTTagCompound());
        assertFalse(QualityNbtFilter.mayMatch(sample, candidate));
    }

    @Test public void leavesNullEmptyDistinctionAndQualityPolicyToFinalComparer() {
        assertTrue(QualityNbtFilter.mayMatch(null, quality()));
        assertTrue(QualityNbtFilter.mayMatch(new NBTTagCompound(), quality()));
        NBTTagCompound sample = new NBTTagCompound();
        sample.setTag("Quality", new NBTTagCompound());
        assertTrue(QualityNbtFilter.mayMatch(sample, quality()));
        assertTrue(QualityNbtFilter.mayMatch(null, null));
        sample.setString("required", "tag");
        assertFalse(QualityNbtFilter.mayMatch(sample, quality()));
        assertFalse(QualityNbtFilter.mayMatch(sample, null));
    }
}
