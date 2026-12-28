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

    @Test public void onboardingIsOptionalAndDoesNotCreateGameplayFiles() throws Exception {
        File file=new File(temp.getRoot(),"ceqol-navigation.cfg");
        NavigationState first=new NavigationState(file);
        assertTrue(first.firstVisit());
        assertFalse(file.exists());
        assertEquals(Arrays.asList(Entry.FISH_PAGE,Entry.ITEM_LOCK,Entry.HUD_LAYOUT),first.quick());
        assertTrue(first.favorites().isEmpty());
        first.dismiss();
        NavigationState again=new NavigationState(file);
        assertFalse(again.firstVisit());
        assertTrue(again.favorites().isEmpty());
        assertEquals(1,temp.getRoot().list().length);
    }

    @Test public void upgradesKeepPinsAndSkipAutoWelcome() throws Exception {
        File file=new File(temp.getRoot(),"ceqol-navigation.cfg");
        dev.rlcraftceaddons.ceqol.config.ConfigFileStore.write(file,cfg->{
            cfg.get("menu","favorites",new String[0]).set(new String[]{"BLIGHT","DROP_HIGHLIGHT","FISH_PAGE","HUD_LAYOUT"});
            cfg.get("menu","seen",new String[0]).set(new String[]{"BAUBLE_REFILL"});
        },cfg->true);
        NavigationState state=new NavigationState(file);
        assertFalse(state.firstVisit());
        assertEquals(Arrays.asList(Entry.BLIGHT,Entry.DROP_HIGHLIGHT,Entry.FISH_PAGE),state.quick());
        state.remember(Arrays.asList(Entry.CAMERA,Entry.RARE));
        NavigationState restored=new NavigationState(file);
        assertEquals(4,restored.favorites().size());
        assertFalse(restored.isNew(Entry.BAUBLE_REFILL));
        assertEquals(Arrays.asList(Entry.RARE,Entry.CAMERA),restored.recent());
    }

    @Test public void historyIsBoundedAndPersistsIndependentlyOfPins() throws Exception {
        File file=new File(temp.getRoot(),"ceqol-navigation.cfg");
        NavigationState state=new NavigationState(file);
        state.dismiss();
        List<Entry> changes=new ArrayList<>(Category.EXPLORE.entries);
        changes.addAll(Category.FORGE.entries);
        state.remember(changes);
        state.remember(Arrays.asList(Entry.PLAN_BOOKS,Entry.PLAN_BOOKS,Entry.COMPAT_PAGE));
        state.pin(Entry.FISH_PAGE);
        NavigationState restored=new NavigationState(file);
        assertEquals(12,restored.recent().size());
        assertEquals(12,new HashSet<>(restored.recent()).size());
        assertEquals(Entry.PLAN_BOOKS,restored.recent().get(0));
        assertEquals(Collections.singletonList(Entry.FISH_PAGE),restored.quick());
        assertFalse(restored.recent().contains(Entry.COMPAT_PAGE));
    }

    @Test public void previewNeverWritesOrEnablesUnavailableFeatures() {
        EnumSet<Feature> before=EnumSet.of(Feature.QUALITY_TARGET_PROTECTION);
        CategoryDraft draft=new CategoryDraft(before);
        WelcomeScreen.Plan.BASIC.prepare(draft,e->e!=Entry.TEMPERATURE_TOOLTIP);
        assertFalse(draft.edits.containsKey(Entry.TEMPERATURE_TOOLTIP));
        assertTrue(draft.on(Entry.FISHING_WATER_HINT));
        assertTrue(draft.on(Entry.QUALITY_TARGET_PROTECTION));
        assertEquals(EnumSet.of(Feature.QUALITY_TARGET_PROTECTION),before);
        assertFalse(new CategoryDraft(before).on(Entry.FISHING_WATER_HINT));
        assertEquals(0,temp.getRoot().list().length);
    }

    @Test public void recommendationsOnlyTouchDescribedSwitches() {
        for(WelcomeScreen.Plan plan:WelcomeScreen.Plan.values()) {
            for(Entry e:plan.entries) {
                assertTrue(CategoryDraft.toggle(e));
                assertNotNull(Category.of(e));
                assertFalse(CategoryScreen.requiresKey(e));
                assertFalse(e.feature!=null && e.feature.restart);
            }
        }
        assertFalse(WelcomeScreen.Plan.LIGHT.value);
        assertFalse(CategoryScreen.requiresKey(Entry.DROP_HIGHLIGHT));
        assertFalse(CategoryScreen.requiresKey(Entry.CONTAINER_GLOW));
        assertTrue(CategoryScreen.requiresKey(Entry.QUICK_POINT));
        assertTrue(CategoryScreen.requiresKey(Entry.ITEM_LOCK));
        assertTrue(CategoryScreen.requiresKey(Entry.CAMERA));
    }

    @Test public void homeKeepsAllRowsAndFooterInsideScaledViewport() {
        for(int width:new int[]{176,220,319,320,360,420,640,1280}) {
            for(int height=200;height<=480;height++) {
                HomeLayout layout=new HomeLayout(width,height);
                assertTrue(layout.width<=width-16);
                assertTrue(layout.height<=height);
                assertTrue(layout.cardHeight>=16);
                assertTrue(layout.rowsTop>= (layout.quickRow?75:layout.twoColumns?69:73));
                assertTrue(layout.rowsTop+4*layout.cardHeight+12<layout.footerTop);
                assertTrue(layout.footerTop+20<=layout.height);
                if(layout.quickRow) {
                    assertTrue(layout.twoColumns);
                    assertTrue(layout.cardHeight>=20);
                    int available=layout.width-20;
                    assertTrue((available-Math.min(72,available/5)-12)/3>=70);
                }
            }
        }
        assertTrue(new HomeLayout(320,240).quickRow);
        assertFalse(new HomeLayout(319,240).quickRow);
    }
}
