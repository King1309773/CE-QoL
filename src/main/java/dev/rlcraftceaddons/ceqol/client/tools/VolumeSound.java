package dev.rlcraftceaddons.ceqol.client.tools;

import net.minecraft.client.audio.*;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;

/** Keep the sound's accessor, motion and pitch; apply the gain exactly once. */
class VolumeSound implements ISound {
    final ISound original;
    private final float gain;

    private VolumeSound(ISound original, int percent) {
        this.original = original;
        gain = percent / 100f;
    }

    static ISound scale(ISound sound, int percent) {
        if (percent <= 0) return null;
        if (percent >= 100 || sound instanceof VolumeSound) return sound;
        return sound instanceof ITickableSound ? new Moving((ITickableSound)sound, percent)
                : new VolumeSound(sound, percent);
    }

    private static final class Moving extends VolumeSound implements ITickableSound {
        Moving(ITickableSound sound, int percent) { super(sound, percent); }
        public boolean isDonePlaying() { return ((ITickableSound)original).isDonePlaying(); }
        public void update() { ((ITickableSound)original).update(); }
    }

    public ResourceLocation getSoundLocation() { return original.getSoundLocation(); }
    public SoundEventAccessor createAccessor(SoundHandler handler) { return original.createAccessor(handler); }
    public Sound getSound() { return original.getSound(); }
    public SoundCategory getCategory() { return original.getCategory(); }
    public boolean canRepeat() { return original.canRepeat(); }
    public int getRepeatDelay() { return original.getRepeatDelay(); }
    public float getVolume() { return original.getVolume() * gain; }
    public float getPitch() { return original.getPitch(); }
    public float getXPosF() { return original.getXPosF(); }
    public float getYPosF() { return original.getYPosF(); }
    public float getZPosF() { return original.getZPosF(); }
    public AttenuationType getAttenuationType() { return original.getAttenuationType(); }
}
