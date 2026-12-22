package dev.rlcraftceaddons.ceqol.client.tools;

import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;

/** Explicit, quiet, non-looping audition. Never alter the user's master volume. */
public final class SoundSample extends PositionedSoundRecord {
    SoundSample(String id) {
        super(new ResourceLocation(id), SoundCategory.MASTER, 0.25f, 1f, false, 0,
                AttenuationType.NONE, 0, 0, 0);
    }
}
