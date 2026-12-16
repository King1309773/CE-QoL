package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.client.SettingsSearch.Entry;
import dev.rlcraftceaddons.ceqol.client.tools.ToolSwitch;
import dev.rlcraftceaddons.ceqol.config.Feature;
import java.io.File;
import java.util.*;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class CategoryTest {
    @Rule public final TemporaryFolder temp=new TemporaryFolder();

    private java.lang.reflect.Field minecraftHome;
    private Object originalHome;
    @org.junit.Before public void home() throws Exception {
        minecraftHome=net.minecraftforge.fml.relauncher.FMLInjectionData.class.getDeclaredField("minecraftHome");
        minecraftHome.setAccessible(true);
        originalHome=minecraftHome.get(null);
        minecraftHome.set(null,temp.getRoot());
    }
    @org.junit.After public void restore() throws Exception { minecraftHome.set(null,originalHome); }

    @Test public void eachSwitchHasOneCategory() {
        Set<Feature> flags=EnumSet.noneOf(Feature.class);
        Set<ToolSwitch> tools=EnumSet.noneOf(ToolSwitch.class);
        for (Category c:Category.values()) for (Entry e:c.entries) {
            assertSame(c,Category.of(e));
            if (e.feature!=null) assertTrue(flags.add(e.feature));
            if (CategoryDraft.tool(e)!=null) assertTrue(tools.add(CategoryDraft.tool(e)));
        }
        assertEquals(EnumSet.allOf(Feature.class),flags);
        assertEquals(EnumSet.allOf(ToolSwitch.class),tools);
    }

    @Test public void resettingCategoryDoesNotTouchOtherEdits() {
        CategoryDraft d=new CategoryDraft(EnumSet.of(Feature.QUALITY_TARGET_PROTECTION,Feature.WARN_WITHER));
        d.set(Entry.BLIGHT,true);
        d.defaults(Category.FORGE);
        assertTrue(d.on(Entry.QUALITY_PANEL));
        assertFalse(d.on(Entry.QUALITY_TARGET_PROTECTION));
        assertTrue(d.on(Entry.WARN_WITHER));
        assertTrue(d.on(Entry.BLIGHT));
        assertFalse(d.edits.containsKey(Entry.WARN_WITHER));
        d.set(Entry.QUALITY_TARGET_PROTECTION,true);
        assertFalse(d.edits.containsKey(Entry.QUALITY_TARGET_PROTECTION));
    }

    @Test public void pinsAndNewBadgesSurviveReloadWithoutWritingGameplaySettings() throws Exception {
        File file=new File(temp.getRoot(),"ceqol-navigation.cfg");
        NavigationState state=new NavigationState(file);
        state.visited(Category.HUD.entries);
        assertFalse(file.exists());
        state.pin(Entry.WARN_WITHER);
        state.pin(Entry.TEMPERATURE_PAGE);
        state.pin(Entry.HELPER_SETTINGS);
        state.pin(Entry.TEMPERATURE_PAGE);
        state.visited(Arrays.asList(Entry.WARN_WITHER));
        NavigationState after=new NavigationState(file);
        assertEquals(Arrays.asList(Entry.WARN_WITHER,Entry.HELPER_SETTINGS),after.favorites());
        assertFalse(after.isNew(Entry.WARN_WITHER));
        assertTrue(after.isNew(Entry.WARN_ELDER));
        assertFalse(new File(temp.getRoot(),"ceqol-features.cfg").exists());
        after.pin(Entry.WARN_WITHER);
        after.pin(Entry.HELPER_SETTINGS);
        assertTrue(new NavigationState(file).favorites().isEmpty());
    }

    @Test public void searchListsSpecificCategoryForSubpages() {
        assertSame(Category.MEDIA,Category.of(Entry.SOUND_PLAYER));
        assertSame(Category.HUD,Category.of(Entry.HELD_HYDRATION));
        assertSame(Category.FISH,Category.of(Entry.ROD_PROTECTION));
        assertSame(Category.EXPLORE,Category.of(Entry.QUICK_POINT));
        assertSame(Category.BACKUPS,Category.of(Entry.HELPER_SETTINGS));
        assertEquals(Category.FORGE.key(),new SettingsSearch.Result(Entry.BAUBLE_REROLL,k->k).location);
    }
}
