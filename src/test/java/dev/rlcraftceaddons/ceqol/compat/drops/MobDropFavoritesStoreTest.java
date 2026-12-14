package dev.rlcraftceaddons.ceqol.compat.drops;

import dev.rlcraftceaddons.ceqol.compat.drops.RecentDropHistory.Entry;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.fail;

public final class MobDropFavoritesStoreTest {
    private static final ResourceLocation DAWON = new ResourceLocation("lycanitesmobs", "dawon");
    private static final Entry SCARLET = new Entry(DAWON, 0, 1);
    private static final Entry AZURE = new Entry(DAWON, 0, 2);

    @Rule public final TemporaryFolder folder = new TemporaryFolder();
    private Field minecraftHome;
    private Object originalHome;

    @Before public void setFixtureHome() throws Exception {
        minecraftHome = FMLInjectionData.class.getDeclaredField("minecraftHome");
        minecraftHome.setAccessible(true);
        originalHome = minecraftHome.get(null);
        minecraftHome.set(null, folder.getRoot());
    }

    @After public void restoreFixtureHome() throws Exception {
        minecraftHome.set(null, originalHome);
    }

    @Test
    public void keepsExactVariantsAndSpeciesAcrossStoreRecreation() throws Exception {
        File file = new File(folder.getRoot(), MobDropFavoritesStore.FILE_NAME);
        MobDropFavoritesStore store = new MobDropFavoritesStore(file);
        Entry ordinary = new Entry(DAWON, 0, 0);
        Entry species = new Entry(DAWON);
        assertEquals(Collections.emptyList(), store.load());
        assertFalse(file.exists());
        store.update(SCARLET, true);
        store.update(species, true);
        store.update(AZURE, true);
        store.update(ordinary, true);

        MobDropFavoritesStore reopened = new MobDropFavoritesStore(file);
        assertEquals(Arrays.asList(SCARLET, species, AZURE, ordinary), reopened.load());
        byte[] beforeRepeat = Files.readAllBytes(file.toPath());
        reopened.update(SCARLET, true);
        assertArrayEquals(beforeRepeat, Files.readAllBytes(file.toPath()));
        reopened.update(AZURE, false);
        assertEquals(Arrays.asList(SCARLET, species, ordinary), new MobDropFavoritesStore(file).load());
        assertEquals(Collections.emptyList(),
                new MobDropFavoritesStore(new File(folder.newFolder(), MobDropFavoritesStore.FILE_NAME)).load());
    }

    @Test
    public void fullListDoesNotEvictAnExistingFavorite() throws Exception {
        File file = new File(folder.getRoot(), MobDropFavoritesStore.FILE_NAME);
        MobDropFavoritesStore store = new MobDropFavoritesStore(file);
        for (int i = 0; i < MobDropFavoritesStore.LIMIT; i++) {
            store.update(new Entry(DAWON, 0, i), true);
        }
        byte[] original = Files.readAllBytes(file.toPath());
        expectFailure(MobDropFavoritesStore.FullException.class,
                () -> store.update(new Entry(DAWON, 0, 100), true));
        assertArrayEquals(original, Files.readAllBytes(file.toPath()));
        assertEquals(MobDropFavoritesStore.LIMIT, store.load().size());
    }

    @Test
    public void malformedFavoritesRemainOnDiskAndCannotBeOverwritten() throws Exception {
        File file = new File(folder.getRoot(), MobDropFavoritesStore.FILE_NAME);
        MobDropFavoritesStore store = new MobDropFavoritesStore(file);
        store.update(SCARLET, true);
        byte[] valid = Files.readAllBytes(file.toPath());
        byte[] malformed = new String(valid, StandardCharsets.UTF_8).replace("dawon 0 1", "dawon 0 nope")
                .getBytes(StandardCharsets.UTF_8);
        Files.write(file.toPath(), malformed);
        expectFailure(IOException.class, store::load);
        expectFailure(IOException.class, () -> store.update(AZURE, true));
        assertArrayEquals(malformed, Files.readAllBytes(file.toPath()));
    }

    private static void expectFailure(Class<? extends IOException> type, Operation operation) throws IOException {
        try {
            operation.run();
            fail("Expected " + type.getSimpleName());
        } catch (IOException failure) {
            if (!type.isInstance(failure)) throw failure;
        }
    }

    private interface Operation {
        void run() throws IOException;
    }
}
