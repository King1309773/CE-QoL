package dev.rlcraftceaddons.ceqol.client.tools;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.Arrays;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class ToolSettingsTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private Field home;
    private Object oldHome;
    @Before public void init() throws Exception {
        home = FMLInjectionData.class.getDeclaredField("minecraftHome");
        home.setAccessible(true);
        oldHome = home.get(null);
        home.set(null,temp.getRoot());
        ToolSettings.load(temp.getRoot());
    }
    @After public void after() throws Exception {
        home.set(null,oldHome);
        ToolSettings.live = new ToolSettings();
    }
    @Test public void shortcutWritesOnceAfterQuietPeriodAndHandlesMissingFile() throws Exception {
        net.minecraft.init.Bootstrap.register();
        DropEdits edits=new DropEdits();
        net.minecraft.item.ItemStack apple=new net.minecraft.item.ItemStack(net.minecraft.init.Items.APPLE);
        assertTrue(edits.add(apple));
        assertFalse(edits.add(apple));
        assertFalse(ToolSettings.live.drops.matches(apple));
        for(int i=1;i<6;i++) assertFalse(edits.due());
        assertTrue(edits.due());
        assertEquals(1,edits.flush());
        assertEquals(0,edits.flush());
        assertTrue(ToolSettings.live.drops.matches(apple));
        assertFalse(edits.add(apple));
        assertFalse(edits.pending());
        assertEquals(0,edits.flush());
        ToolSettings.load(temp.getRoot());
        assertTrue(ToolSettings.live.drops.matches(apple));
    }

    @Test public void shortcutDoesNotOverwriteExternalChanges() throws Exception {
        net.minecraft.init.Bootstrap.register();
        ToolSettings.live.copy().save();
        DropEdits edits=new DropEdits();
        net.minecraft.item.ItemStack apple=new net.minecraft.item.ItemStack(net.minecraft.init.Items.APPLE);
        assertTrue(edits.add(apple));
        File file=new File(temp.getRoot(),"ceqol-tools.cfg");
        ToolSettings other=ToolSettings.live.copy();
        other.drops.range=100;
        dev.rlcraftceaddons.ceqol.config.ConfigFileStore.write(file,other::write,c->ToolSettings.read(c).drops.range==100);
        byte[] expected=Files.readAllBytes(file.toPath());
        try { edits.flush();fail(); } catch(java.io.IOException expectedFailure) { }
        assertFalse(edits.pending());
        assertFalse(ToolSettings.live.drops.matches(apple));
        assertArrayEquals(expected,Files.readAllBytes(file.toPath()));
    }

    @Test public void shortcutAbortsIfAnotherScreenPublishedChanges() throws Exception {
        net.minecraft.init.Bootstrap.register();
        DropEdits edits=new DropEdits();
        assertTrue(edits.add(new net.minecraft.item.ItemStack(net.minecraft.init.Items.APPLE)));
        ToolSettings changed=ToolSettings.live.copy();
        changed.drops.range=76;
        changed.save();
        try { edits.flush();fail(); } catch(java.io.IOException expectedFailure) { }
        assertEquals(76,ToolSettings.live.drops.range);
        assertFalse(edits.pending());
    }

    @Test public void dropDraftIsIndependentAndPersists() throws Exception {
        ToolSettings draft=ToolSettings.live.copy();
        DropOptions o=draft.drops;
        assertFalse(o.active());
        o.set(DropOptions.Flag.ENABLED,true);
        o.set(DropOptions.Flag.GLOW,true);
        assertTrue(o.active());
        o.range=88;
        o.set(DropOptions.Rule.ITEMS,"APPLE，minecraft:apple  mod:gem");
        o.set(DropOptions.Rule.QUALITY,"quality.legendary.name");
        o.set(DropOptions.Rule.BOOKS,"");
        assertEquals("minecraft:apple,mod:gem",String.join(",",o.rules.get(DropOptions.Rule.ITEMS)));
        assertFalse(ToolSettings.live.drops.active());
        assertFalse(ToolSettings.live.drops.rules.get(DropOptions.Rule.BOOKS).isEmpty());
        draft.save();
        ToolSettings.load(temp.getRoot());
        assertTrue(ToolSettings.live.drops.same(o));
        o.flags.clear();
        o.set(DropOptions.Flag.ENABLED,true);
        assertFalse(o.active());
        assertTrue(ToolSettings.live.drops.active());
    }

    @Test public void badRuleLeavesPreviousFilterIntact() {
        DropOptions o=new DropOptions(), defaults=new DropOptions();
        for(String id:new String[]{"abc::d","!","a:b:c",String.join("",java.util.Collections.nCopies(260,"x"))}) {
            try { o.set(DropOptions.Rule.ITEMS,id); fail(id); }
            catch(IllegalArgumentException expected) { assertTrue(o.same(defaults)); }
        }
    }

    @Test public void actionDraftAndLimitAreIndependent() throws Exception {
        ToolSettings draft=ToolSettings.live.copy();
        assertTrue(draft.actions.isEmpty());
        draft.actions.addAll(java.util.EnumSet.allOf(ToolSettings.Action.class));
        draft.attempts=5;
        assertEquals(0,ToolSettings.autoLimit());
        draft.save();
        ToolSettings.load(temp.getRoot());
        assertEquals(5,ToolSettings.autoLimit());
        draft.actions.clear();
        assertEquals(5,ToolSettings.live.actions.size());
    }
    @Test public void mobSettingsDoNotLeakBetweenDraftAndLive() throws Exception {
        ToolSettings draft = ToolSettings.live.copy();
        MobOptions m = draft.mobs;
        assertFalse(m.active());
        assertFalse(m.matchesTier(11));
        assertTrue(m.notify && m.labels);
        assertTrue(m.boxes);
        assertFalse(m.glow);
        m.boxes = false;
        m.glow = true;
        m.rare = m.blight = m.champion = true;
        m.stars = 11;
        m.range = 250;
        m.notify = m.labels = false;
        m.selected.clear();
        m.selected.add(MobOptions.Rare.SERPENT);
        ToolSettings.parseIds(m.extra,true,"witch，minecraft:witch,mod:extra");
        assertFalse(ToolSettings.live.mobs.active());
        draft.save();
        ToolSettings.load(temp.getRoot());
        assertTrue(m.same(ToolSettings.live.mobs));
        m.selected.clear();
        m.extra.clear();
        MobOptions loaded = ToolSettings.live.mobs;
        assertFalse(loaded.boxes);
        assertTrue(loaded.glow);
        assertTrue(loaded.ids().containsAll(Arrays.asList("minecraft:witch","mod:extra","iceandfire:seaserpent")));
        assertFalse(loaded.ids().contains("artifacts:mimic"));
        assertFalse(loaded.matchesTier(10));
        assertTrue(loaded.matchesTier(11));
        assertTrue(loaded.matchesTier(12));
    }
    @Test public void sightingsUseLastSeenTimeAndWorld() {
        MobSightings log = new MobSightings();
        java.util.UUID a = java.util.UUID.randomUUID(), b = java.util.UUID.randomUUID();
        assertTrue(log.first(a,0));
        assertFalse(log.first(a,5));
        assertTrue(log.first(b,5));
        log.expire(1200);
        assertFalse(log.first(a,1200));
        log.expire(1205);
        assertTrue(log.first(b,1205));
        assertFalse(log.first(a,1205));
        log.clear();
        assertTrue(log.first(a,1210));
    }
    @Test public void savesAndReloadsBothListsWithoutAlteringDraft() throws Exception {
        ToolSettings t = ToolSettings.live.copy();
        assertFalse(t.anvil || t.mute || t.containers);
        assertFalse(new File(temp.getRoot(),"ceqol-tools.cfg").exists());
        t.anvil = t.mute = t.containers = true;
        t.range = 87;
        t.setList(true, "chest, minecraft:chest，mod:storage");
        t.setList(false,"aegis, minecraft:block.anvil.use");
        t.save();
        t.blocks.clear();
        assertEquals(2, ToolSettings.live.blocks.size());
        ToolSettings.load(temp.getRoot());
        t = ToolSettings.live;
        assertTrue(t.anvil && t.mute && t.containers);
        assertEquals(87,t.range);
        assertEquals(Arrays.asList("minecraft:chest","mod:storage"),Arrays.asList(t.blocks.toArray()));
        assertEquals(2,t.sounds.size());
    }
    @Test public void matchesExactIdsAndPathFragmentsOnly() {
        ToolSettings t = ToolSettings.live.copy();
        t.setList(false," , minecraft:entity.bobber.splash, aegis ,");
        assertFalse(t.muted("mod:aegis.hit","aegis.hit"));
        t.mute = true;
        assertTrue(t.muted("minecraft:entity.bobber.splash","entity.bobber.splash"));
        assertFalse(t.muted("mod:entity.bobber.splash","entity.bobber.splash"));
        assertFalse(t.muted("minecraft:entity.bobber.splash.ex","entity.bobber.splash.ex"));
        assertTrue(t.muted("mod:aegis.hit","aegis.hit"));
        assertFalse(t.muted("aegis:other","other"));
        assertFalse(t.muted("minecraft:block.anvil.use","block.anvil.use"));
        t.muteAnvil = true;
        assertTrue(t.muted("minecraft:block.anvil.use","block.anvil.use"));
        assertFalse(t.muted("minecraft:block.anvil.break","block.anvil.break"));
    }
    @Test public void presetsAreOptInAndDoNotSilenceRelatedCues() {
        ToolSettings t = ToolSettings.live.copy();
        assertTrue(t.presets.isEmpty());
        t.presets.addAll(Arrays.asList(SoundPreset.THUNDER,SoundPreset.ROAR,SoundPreset.CHEST,
                SoundPreset.VILLAGER,SoundPreset.WATER,SoundPreset.PORTAL));
        assertFalse(t.muted("dsurround:thunder","thunder"));
        t.mute=true;
        for (String id : new String[]{"minecraft:entity.lightning.thunder","dsurround:thunder",
                "iceandfire:icedragon_adult_roar","minecraft:entity.villager.yes","minecraft:block.chest.open"})
            assertTrue(id,t.muted(id,id.split(":")[1]));
        for (String id : new String[]{"minecraft:weather.rain","minecraft:entity.villager.hurt",
                "minecraft:block.chest.locked","minecraft:entity.bobber.splash","minecraft:block.portal.travel",
                "other:thunder","iceandfire:icedragon_breath","minecraft:entity.villager.death"})
            assertFalse(id,t.muted(id,id.split(":")[1]));
    }
    @Test public void eachEventHasOneOwnerAndEveryCategoryFits() {
        int[] counts=new int[4];
        for (SoundPreset p : SoundPreset.values()) {
            counts[p.group]++;
            for (String id : p.ids) assertSame(id,p,SoundPreset.forId(id));
        }
        assertArrayEquals(new int[]{10,10,10,10},counts);
    }
    @Test public void upgradesWithoutChangingExistingRulesAndPersistsPresets() throws Exception {
        File cfg=new File(temp.getRoot(),"ceqol-tools.cfg");
        Files.write(cfg.toPath(), Arrays.asList("sounds {","    B:enabled=true","    B:anvil=true",
                "    B:aegis=true","    S:rules <","        custom:sample","     >","}"));
        ToolSettings.load(temp.getRoot());
        ToolSettings t=ToolSettings.live.copy();
        assertTrue(t.presets.isEmpty());
        t.presets.add(SoundPreset.TRUMPET);
        t.presets.add(SoundPreset.RINGING);
        assertTrue(ToolSettings.live.presets.isEmpty());
        t.save();
        ToolSettings.load(temp.getRoot());
        assertTrue(ToolSettings.live.muteAnvil && ToolSettings.live.muteAegis && ToolSettings.live.mute);
        assertTrue(ToolSettings.live.sounds.contains("custom:sample"));
        assertEquals(t.presets,ToolSettings.live.presets);
        t.presets.clear();
        t.save();
        ToolSettings.load(temp.getRoot());
        assertTrue(ToolSettings.live.presets.isEmpty());
        assertTrue(ToolSettings.live.sounds.contains("custom:sample"));
    }
    @Test public void malformedRuleDoesNotReplaceExistingList() {
        ToolSettings t = new ToolSettings();
        try { t.setList(true, "mod:thing, ::"); fail(); }
        catch (IllegalArgumentException expected) { assertTrue(t.blocks.contains("minecraft:chest")); }
    }
    @Test public void importedSettingsRemainInDraftAndApplyOnlyToOneTab() {
        JsonObject j = new JsonParser().parse("{'值':{'铁砧等级显示':true},'禁用':{'铁砧静音':false,'宙斯盾静音':true},"
                +"'列表':{'静音音效列表':['cow'],'高亮容器列表':['minecraft:trapped_chest']},"
                +"'功能开关':{'容器高亮':true,'容器高亮距离':64,'容器高亮透明度':30,'容器高亮取消已打开':true}}").getAsJsonObject();
        ToolSettings t = ToolSettings.live.imported(0,j);
        assertTrue(t.containers && t.skipOpened && t.blocks.contains("minecraft:trapped_chest"));
        assertFalse(t.anvil || t.mute);
        t = t.imported(1,j).imported(2,j);
        assertTrue(t.anvil && t.containers && t.mute && t.muteAegis);
        assertTrue(t.muted("mod:cow.hurt","cow.hurt"));
        assertFalse(ToolSettings.live.containers || ToolSettings.live.anvil || ToolSettings.live.mute);
    }
    @Test public void failedSaveKeepsLiveSwitches() throws Exception {
        Files.createDirectory(new File(temp.getRoot(),"ceqol-tools.cfg").toPath());
        ToolSettings t = ToolSettings.live.copy();
        t.containers = true;
        try {t.save();fail();}
        catch(java.io.IOException expected) {assertFalse(ToolSettings.live.containers);}
    }
}
