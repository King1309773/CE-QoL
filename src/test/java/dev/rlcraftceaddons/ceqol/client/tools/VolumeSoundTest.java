package dev.rlcraftceaddons.ceqol.client.tools;

import java.lang.reflect.Proxy;
import net.minecraft.client.audio.*;
import org.junit.Test;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import static org.junit.Assert.*;

public class VolumeSoundTest {
    private ISound sound(String id) {
        return new PositionedSoundRecord(new ResourceLocation(id), SoundCategory.MASTER, 1f, 1f,
                false, 0, ISound.AttenuationType.NONE, 0, 0, 0) {
            @Override public float getVolume() { return 1f; }
        };
    }

    @Test public void filterHonorsRulesDisabledStateAndAuditionBypass() {
        ToolSettings prior=ToolSettings.live;
        try {
            ToolSettings settings=new ToolSettings();
            ToolSettings.live=settings;
            settings.muteAnvil=true;
            ClientTools handler=new ClientTools();
            ISound anvil=sound("minecraft:block.anvil.use");
            PlaySoundEvent hit=new PlaySoundEvent(null,anvil);
            handler.onSound(hit);
            assertSame(anvil,hit.getResultSound());
            settings.mute=true;
            handler.onSound(hit);
            assertNull(hit.getResultSound());
            settings.soundVolume=30;
            handler.onSound(hit);
            assertNull(hit.getResultSound());
            hit.setResultSound(anvil);
            handler.onSound(hit);
            assertEquals(.3f,hit.getResultSound().getVolume(),.001);
            ISound other=sound("minecraft:block.anvil.break");
            PlaySoundEvent miss=new PlaySoundEvent(null,other);
            handler.onSound(miss);
            assertSame(other,miss.getResultSound());
            SoundSample sample=new SoundSample("minecraft:block.anvil.use");
            PlaySoundEvent preview=new PlaySoundEvent(null,sample);
            handler.onSound(preview);
            assertSame(sample,preview.getResultSound());
            assertEquals("minecraft:block.anvil.break",ClientTools.recentSounds()[0]);
        } finally {
            ToolSettings.live=prior;
        }
    }

    @Test public void gainDoesNotStackOrBreakTicking() {
        int[] updates = {0};
        ITickableSound original=(ITickableSound) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{ITickableSound.class}, (proxy,method,args)-> {
                    if (method.getName().equals("update")) {updates[0]++;return null;}
                    if (method.getName().equals("isDonePlaying")) return updates[0]>0;
                    return 0.8f;
                });
        assertNull(VolumeSound.scale(original,0));
        assertSame(original,VolumeSound.scale(original,100));
        ITickableSound quiet=(ITickableSound)VolumeSound.scale(original,30);
        assertSame(quiet,VolumeSound.scale(quiet,30));
        assertEquals(0.24f,quiet.getVolume(),0.001);
        assertEquals(0.8f,quiet.getPitch(),0.001);
        assertFalse(quiet.isDonePlaying());
        quiet.update();
        assertTrue(quiet.isDonePlaying());
    }

    @Test public void recentSearchKeepsOrderAndCanBeCleared() {
        String[] ids={"minecraft:block.anvil.use","minecraft:entity.pig.hurt","example:anvil"};
        assertArrayEquals(new String[]{ids[0],ids[2]},ClientToolsScreen.matches(ids," ANVIL "));
        assertEquals(0,ClientToolsScreen.matches(ids,"none").length);
        assertArrayEquals(ids,ClientToolsScreen.matches(ids,""));
    }
}
