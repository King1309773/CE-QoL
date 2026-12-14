package dev.rlcraftceaddons.ceqol.presets;

import com.google.gson.JsonObject;
import com.northwestwind.forgeautofish.AutoFishSettings;
import dev.rlcraftceaddons.ceqol.config.ConfigFileStore;
import dev.rlcraftceaddons.sdtemperaturehud.config.HudConfig;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.*;
import java.nio.file.*;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class PresetServiceTest {
    @Rule public TemporaryFolder temp=new TemporaryFolder();
    private Object service,oldHome;
    private JsonObject original;
    private Field home;
    @Before public void setup() throws Exception {
        home=FMLInjectionData.class.getDeclaredField("minecraftHome");home.setAccessible(true);
        oldHome=home.get(null);home.set(null,temp.getRoot());
        original=new PresetSchema().capture("all",false);
    }
    @After public void cleanup()throws Exception {if(original!=null)new PresetSchema().applyLive(original);home.set(null,oldHome);}
    private Object service()throws Exception {
        if(service==null)try{service=Class.forName("dev.rlcraftceaddons.ceqol.presets.PresetService")
                .getConstructor(Path.class,Runnable.class).newInstance(temp.getRoot().toPath(),(Runnable)()->{});}
        catch(ClassNotFoundException e){throw new AssertionError("Settings presets are missing",e);}
        return service;
    }
    private Object call(String method,Class<?>[] types,Object...args)throws Exception {
        try{return service().getClass().getMethod(method,types).invoke(service(),args);}
        catch(InvocationTargetException e){if(e.getCause() instanceof Exception)throw (Exception)e.getCause();throw e;}
    }
    private JsonObject capture(String scope)throws Exception{return (JsonObject)call("capture",new Class<?>[]{String.class,String.class},"我的布局",scope);}
    @Test public void exportedJsonCanBeImportedWithoutApplyingIt()throws Exception {
        JsonObject doc=capture("hydration");
        call("save",new Class<?>[]{JsonObject.class,boolean.class},doc,false);
        call("export",new Class<?>[]{String.class,boolean.class},"我的布局",false);
        Path root=temp.getRoot().toPath().resolve("ceqol");
        Files.createDirectories(root.resolve("imports"));
        Files.copy(root.resolve("exports/我的布局.json"),root.resolve("imports/分享.json"));
        JsonObject imported=(JsonObject)call("importFile",new Class<?>[]{String.class,boolean.class},"分享",true);
        assertEquals(doc,imported);
        assertFalse(Files.exists(temp.getRoot().toPath().resolve("thirstpreview.cfg")));
    }
    @Test public void unknownSettingIsRejectedBeforeAnyApply()throws Exception {
        JsonObject doc=capture("hydration");doc.getAsJsonObject("settings").getAsJsonObject("hydration").addProperty("arbitrary",true);
        try{call("apply",new Class<?>[]{JsonObject.class},doc);fail("Unknown setting accepted");}catch(java.io.IOException expected){}
        assertFalse(Files.exists(temp.getRoot().toPath().resolve("thirstpreview.cfg")));
    }
    @Test public void outOfRangeFishingReserveIsRejected()throws Exception {
        JsonObject doc=capture("fishing");doc.getAsJsonObject("settings").getAsJsonObject("fishing").addProperty("durabilityReserve",999);
        try{call("save",new Class<?>[]{JsonObject.class,boolean.class},doc,false);fail("Invalid reserve accepted");}catch(java.io.IOException expected){}
    }
    @Test public void fishingLimitRoundTripsAndLegacyPresetsKeepTheCurrentLimit() throws Exception {
        PresetService presets = (PresetService) service();
        AutoFishSettings.confirmedReelLimit = 20;
        JsonObject legacy = capture("fishing");
        JsonObject legacyFishing = legacy.getAsJsonObject("settings").getAsJsonObject("fishing");
        legacyFishing.remove("confirmedReelLimit");
        legacyFishing.addProperty("durabilityReserve", 12);
        presets.apply(legacy);
        assertEquals(20, AutoFishSettings.confirmedReelLimit);

        JsonObject unlimited = capture("fishing");
        JsonObject fishing = unlimited.getAsJsonObject("settings").getAsJsonObject("fishing");
        assertEquals(20, fishing.get("confirmedReelLimit").getAsInt());
        fishing.addProperty("confirmedReelLimit", 0);
        presets.apply(unlimited);
        assertEquals(0, AutoFishSettings.confirmedReelLimit);
        File config = temp.getRoot().toPath().resolve("ceqol.cfg").toFile();
        assertEquals(0, ConfigFileStore.read(config).get("fishing", "confirmedReelLimit", -1).getInt());
        presets.undo();
        assertEquals(20, AutoFishSettings.confirmedReelLimit);
    }
    @Test public void unsafeNamesAndAccidentalOverwritesAreRejected()throws Exception {
        JsonObject doc=capture("all");doc.addProperty("name","../escape");
        try{call("save",new Class<?>[]{JsonObject.class,boolean.class},doc,false);fail("Unsafe name accepted");}catch(java.io.IOException expected){}
        doc.addProperty("name","我的布局");call("save",new Class<?>[]{JsonObject.class,boolean.class},doc,false);
        try{call("save",new Class<?>[]{JsonObject.class,boolean.class},doc,false);fail("Overwrite accepted");}catch(java.io.IOException expected){}
    }

    @Test public void scopedDefaultsAndUndoLeaveOtherFeaturesAlone()throws Exception {
        PresetService service=(PresetService)service();
        dev.rlcraftceaddons.thirstpreview.ThirstPreviewConfig.showTooltip=false;
        com.northwestwind.forgeautofish.AutoFishSettings.durabilityReserve=23;
        service.apply(service.defaults("hydration"));
        assertTrue(dev.rlcraftceaddons.thirstpreview.ThirstPreviewConfig.showTooltip);
        com.northwestwind.forgeautofish.AutoFishSettings.durabilityReserve=31;
        service.undo();
        assertFalse(dev.rlcraftceaddons.thirstpreview.ThirstPreviewConfig.showTooltip);
        assertEquals(31,com.northwestwind.forgeautofish.AutoFishSettings.durabilityReserve);
        assertFalse(Files.exists(temp.getRoot().toPath().resolve("options.txt")));
    }

    @Test public void previewShowsOnlyActualChangesAndAppliesTheReviewedValues() throws Exception {
        Path root = temp.getRoot().toPath();
        PresetService service = (PresetService) service();
        HudConfig.layout.compactScale = 1.0;
        AutoFishSettings.durabilityReserve = 10;
        JsonObject preset = capture("all");
        JsonObject settings = preset.getAsJsonObject("settings");
        settings.getAsJsonObject("temperature").addProperty("layout.compactScale", 1.25);
        settings.getAsJsonObject("fishing").addProperty("durabilityReserve", 20);
        PresetService.ApplyPreview preview = service.previewApply(preset);
        assertEquals(2, preview.changes().size());
        PresetService.FieldChange scale = preview.changes().get(0);
        assertEquals("temperature", scale.group);
        assertEquals("layout.compactScale", scale.field);
        assertEquals(1.0, scale.before.getAsDouble(), 0);
        assertEquals(1.25, scale.after.getAsDouble(), 0);
        PresetService.FieldChange reserve = preview.changes().get(1);
        assertEquals("fishing", reserve.group);
        assertEquals("durabilityReserve", reserve.field);
        assertEquals(10, reserve.before.getAsInt());
        assertEquals(20, reserve.after.getAsInt());
        assertFalse(Files.exists(root.resolve("sdtemperaturehud.cfg")));
        assertFalse(Files.exists(root.resolve("ceqol.cfg")));
        assertEquals(1.0, HudConfig.layout.compactScale, 0);
        assertEquals(10, AutoFishSettings.durabilityReserve);

        settings.getAsJsonObject("fishing").addProperty("durabilityReserve", 30);
        assertTrue(service.applyConfirmed(preview));
        assertEquals(1.25, HudConfig.layout.compactScale, 0);
        assertEquals(20, AutoFishSettings.durabilityReserve);
        service.undo();
        assertEquals(1.0, HudConfig.layout.compactScale, 0);
        assertEquals(10, AutoFishSettings.durabilityReserve);
    }

    @Test public void previouslyMatchingSettingDoesNotGetOverwrittenByAStalePreview() throws Exception {
        Path root = temp.getRoot().toPath();
        PresetService service = (PresetService) service();
        AutoFishSettings.durabilityReserve = 10;
        AutoFishSettings.hudX = 8;
        JsonObject preset = capture("fishing");
        preset.getAsJsonObject("settings").getAsJsonObject("fishing").addProperty("durabilityReserve", 20);
        PresetService.ApplyPreview preview = service.previewApply(preset);
        assertEquals(1, preview.changes().size());
        AutoFishSettings.hudX = 12;
        assertFalse(service.applyConfirmed(preview));
        assertEquals(12, AutoFishSettings.hudX);
        assertEquals(10, AutoFishSettings.durabilityReserve);
        assertFalse(Files.exists(root.resolve("ceqol.cfg")));
        assertEquals(2, service.previewApply(preset).changes().size());
    }

    @Test public void matchingPresetHasNoChangesOrBackupWrites() throws Exception {
        Path root = temp.getRoot().toPath();
        PresetService service = (PresetService) service();
        JsonObject preset = capture("fishing");
        assertTrue(service.previewApply(preset).changes().isEmpty());
        assertTrue(service.applyConfirmed(service.previewApply(preset)));
        assertFalse(Files.exists(root.resolve("ceqol.cfg")));
        assertFalse(Files.exists(root.resolve("ceqol/preset-backups")));
    }

    @Test public void ordinaryUndoAndRedoRestoreOnlyEligiblePresetFields() throws Exception {
        Path root = temp.getRoot().toPath();
        PresetService service = (PresetService) service();
        AutoFishSettings.durabilityReserve = 23;
        AutoFishSettings.hudX = 8;
        AutoFishSettings.protectRod = true;

        JsonObject preset = service.capture("Fishing position", "fishing");
        JsonObject fields = preset.getAsJsonObject("settings").getAsJsonObject("fishing");
        fields.addProperty("durabilityReserve", 10);
        fields.addProperty("hudX", 70);
        service.apply(preset);

        PresetService reopened = new PresetService(root, () -> {});
        PresetService.UndoPreview confirmed = reopened.previewUndo();
        assertNotNull(confirmed);
        assertFalse(confirmed.isHudLayout());
        assertTrue(confirmed.affects("fishing", "durabilityReserve"));
        assertTrue(confirmed.affects("fishing", "hudX"));
        assertFalse(confirmed.affects("fishing", "protectRod"));

        File file = root.resolve("ceqol.cfg").toFile();
        ConfigFileStore.write(file, config -> {
            config.get("fishing", "protectRod", true).set(false);
            config.get("fishing", "durabilityReserve", 10).set(31);
        }, config -> config.get("fishing", "durabilityReserve", 10).getInt() == 31);
        AutoFishSettings.protectRod = false;
        AutoFishSettings.durabilityReserve = 31;

        try {
            reopened.undo(confirmed);
            fail("Undo should refresh confirmation after a newer edit");
        } catch (IOException expected) {
            assertEquals(70, AutoFishSettings.hudX);
        }
        PresetService.UndoPreview current = reopened.previewUndo();
        assertTrue(current.affects("fishing", "hudX"));
        assertFalse(current.affects("fishing", "durabilityReserve"));
        assertFalse(current.affects("fishing", "protectRod"));
        reopened.undo(current);
        assertEquals(8, AutoFishSettings.hudX);
        assertEquals(8, ConfigFileStore.read(file).get("fishing", "hudX", 8).getInt());

        reopened.undo();
        assertEquals(70, AutoFishSettings.hudX);
        assertEquals(70, ConfigFileStore.read(file).get("fishing", "hudX", 8).getInt());
        assertEquals(31, AutoFishSettings.durabilityReserve);
        assertFalse(AutoFishSettings.protectRod);
        assertEquals(31, ConfigFileStore.read(file).get("fishing", "durabilityReserve", 10).getInt());
        assertFalse(ConfigFileStore.read(file).get("fishing", "protectRod", true).getBoolean());
    }

    @Test public void historyIsBoundedAndCanUndoSuccessivelyAcrossRestarts() throws Exception {
        PresetService service = (PresetService) service();
        AutoFishSettings.hudX = 8;
        for (int i = 1; i <= 6; i++) {
            JsonObject doc = service.capture("Position " + i, "fishing");
            doc.getAsJsonObject("settings").getAsJsonObject("fishing").addProperty("hudX", 8 + i);
            service.apply(doc);
        }
        for (int i = 6; i >= 2; i--) {
            PresetService reopened = new PresetService(temp.getRoot().toPath(), () -> {});
            assertEquals(i - 1, reopened.history().size());
            PresetService.HistoryEntry latest = reopened.history().get(0);
            assertEquals("Position " + i, latest.name());
            assertEquals(7 + i, latest.changes().get(0).before.getAsInt());
            PresetService.UndoPreview plan = reopened.previewHistoryUndo(latest);
            assertEquals(8 + i, plan.changes().get(0).before.getAsInt());
            assertEquals(7 + i, plan.changes().get(0).after.getAsInt());
            reopened.undo(plan);
            assertEquals(7 + i, AutoFishSettings.hudX);
        }
        assertTrue(service.history().isEmpty());
        service.undo();
        assertEquals(10, AutoFishSettings.hudX);
        assertEquals("Position 2", service.history().get(0).name());
    }

    @Test public void manualValueMatchingAnOlderActionIsProtectedDuringSuccessiveUndo() throws Exception {
        PresetService service = (PresetService) service();
        AutoFishSettings.hudX = 8;
        AutoFishSettings.hudBottom = 58;
        for (int step = 1; step <= 2; step++) {
            JsonObject doc = service.capture("Position " + step, "fishing");
            JsonObject fishing = doc.getAsJsonObject("settings").getAsJsonObject("fishing");
            fishing.addProperty("hudX", 8 + step);
            fishing.addProperty("hudBottom", 58 + step);
            service.apply(doc);
        }
        AutoFishSettings.hudX = 9;
        service.undo(service.previewHistoryUndo(service.history().get(0)));
        PresetService.UndoPreview prior = service.previewHistoryUndo(service.history().get(0));
        assertEquals(1, prior.fieldCount());
        assertFalse(prior.affects("fishing", "hudX"));
        service.undo(prior);
        assertEquals(9, AutoFishSettings.hudX);
        assertEquals(58, AutoFishSettings.hudBottom);
    }

    @Test public void allManuallyChangedFieldsCanBeSkippedAfterReviewWithoutWritingConfig() throws Exception {
        PresetService service = (PresetService) service();
        AutoFishSettings.hudX = 8;
        AutoFishSettings.hudBottom = 58;
        JsonObject first = service.capture("First", "fishing");
        first.getAsJsonObject("settings").getAsJsonObject("fishing").addProperty("hudBottom", 80);
        service.apply(first);
        JsonObject second = service.capture("Second", "fishing");
        second.getAsJsonObject("settings").getAsJsonObject("fishing").addProperty("hudX", 70);
        service.apply(second);
        AutoFishSettings.hudX = 42;
        Path config = temp.getRoot().toPath().resolve("ceqol.cfg");
        byte[] original = Files.readAllBytes(config);
        assertNull(service.previewUndo());
        PresetService.UndoPreview skip = service.previewHistoryUndo(service.history().get(0));
        assertEquals(0, skip.fieldCount());
        service.undo(skip);
        assertArrayEquals(original, Files.readAllBytes(config));
        assertEquals("First", service.history().get(0).name());
        service.undo(service.previewHistoryUndo(service.history().get(0)));
        assertEquals(42, AutoFishSettings.hudX);
        assertEquals(58, AutoFishSettings.hudBottom);
    }

    @Test public void cannotUndoAnOlderOrSupersededHistorySelection() throws Exception {
        PresetService service = (PresetService) service();
        AutoFishSettings.hudX = 8;
        JsonObject first = service.capture("First", "fishing");
        first.getAsJsonObject("settings").getAsJsonObject("fishing").addProperty("hudX", 21);
        service.apply(first);
        PresetService.HistoryEntry old = service.history().get(0);
        PresetService.UndoPreview confirmation = service.previewHistoryUndo(old);
        JsonObject second = service.capture("Second", "fishing");
        second.getAsJsonObject("settings").getAsJsonObject("fishing").addProperty("hudX", 30);
        service.apply(second);
        try { service.previewHistoryUndo(old); fail("Older entry allowed out of order"); }
        catch (IOException expected) { assertEquals(30, AutoFishSettings.hudX); }
        try { service.undo(confirmation); fail("Stale confirmation accepted"); }
        catch (IOException expected) { assertEquals(2, service.history().size()); }
        service.undo();
        assertEquals(21, AutoFishSettings.hudX);
        service.apply(second);
        assertEquals(2, service.history().size());
        service.undo();
        assertEquals(21, AutoFishSettings.hudX);
    }

    @Test public void failedHistoryUndoLeavesTheWholeStackIntactAndRetryable() throws Exception {
        Path root = temp.getRoot().toPath();
        PresetService service = (PresetService) service();
        HudConfig.backgroundAlpha = 200;
        for (int i = 1; i <= 2; i++) {
            JsonObject doc = service.capture("Alpha " + i, "temperature");
            doc.getAsJsonObject("settings").getAsJsonObject("temperature").addProperty("backgroundAlpha", 200 - i);
            service.apply(doc);
        }
        Path config = root.resolve("sdtemperaturehud.cfg");
        Path historyFile = service.directory("preset-backups").resolve("Last before apply.json");
        byte[] previousConfig = Files.readAllBytes(config);
        byte[] previousHistory = Files.readAllBytes(historyFile);
        PresetService failing = new PresetService(root, () -> {throw new IllegalStateException("Refresh failed");});
        PresetService.UndoPreview preview = failing.previewHistoryUndo(failing.history().get(0));
        try { failing.undo(preview); fail("Undo should report failed refresh"); }
        catch (IOException expected) { assertEquals(198, HudConfig.backgroundAlpha); }
        assertArrayEquals(previousConfig, Files.readAllBytes(config));
        assertArrayEquals(previousHistory, Files.readAllBytes(historyFile));
        service.undo(preview);
        assertEquals(199, HudConfig.backgroundAlpha);
        assertEquals("Alpha 1", service.history().get(0).name());
    }

    @Test public void ordinaryUndoKeepsMigrationWhenAnUnchangedPanelFieldWasEdited() throws Exception {
        PresetService service = (PresetService) service();
        HudConfig.layout.version = 0;
        HudConfig.layout.compactX = .25;
        HudConfig.layout.analysisScale = 1;
        HudConfig.backgroundAlpha = 214;

        JsonObject preset = service.capture("Migrated layout", "temperature");
        JsonObject fields = preset.getAsJsonObject("settings").getAsJsonObject("temperature");
        fields.addProperty("layout.version", 1);
        fields.addProperty("layout.compactX", .75);
        fields.addProperty("backgroundAlpha", 155);
        service.apply(preset);
        HudConfig.layout.analysisScale = 1.5;

        PresetService.UndoPreview preview = service.previewUndo();
        assertNotNull(preview);
        assertTrue(preview.affects("temperature", "backgroundAlpha"));
        assertFalse(preview.affects("temperature", "layout.version"));
        assertFalse(preview.affects("temperature", "layout.compactX"));
        service.undo(preview);
        assertEquals(214, HudConfig.backgroundAlpha);
        assertEquals(1, HudConfig.layout.version);
        assertEquals(.75, HudConfig.layout.compactX, 0);
        assertEquals(1.5, HudConfig.layout.analysisScale, 0);
    }

    @Test public void identicalPresetKeepsThePreviousUndo() throws Exception {
        PresetService service = (PresetService) service();
        AutoFishSettings.hudX = 8;
        JsonObject preset = service.capture("Fishing position", "fishing");
        preset.getAsJsonObject("settings").getAsJsonObject("fishing").addProperty("hudX", 70);
        service.apply(preset);
        Path checkpoint = service.directory("preset-backups").resolve("Last before apply.json");
        byte[] originalCheckpoint = Files.readAllBytes(checkpoint);

        service.apply(preset);

        assertArrayEquals(originalCheckpoint, Files.readAllBytes(checkpoint));
        service.undo();
        assertEquals(8, AutoFishSettings.hudX);
    }

    @Test public void ordinaryUndoKeepsALaterScaleEditEvenWhenItMatchesSliderRounding() throws Exception {
        PresetService service = (PresetService) service();
        HudConfig.layout.version = 1;
        HudConfig.layout.compactScale = 1;
        HudConfig.backgroundAlpha = 214;

        JsonObject preset = service.capture("Temperature scale", "temperature");
        JsonObject fields = preset.getAsJsonObject("settings").getAsJsonObject("temperature");
        fields.addProperty("layout.compactScale", 1.37);
        fields.addProperty("backgroundAlpha", 155);
        service.apply(preset);
        HudConfig.layout.compactScale = 1.35;

        PresetService.UndoPreview preview = service.previewUndo();
        assertNotNull(preview);
        assertFalse(preview.affects("temperature", "layout.compactScale"));
        service.undo(preview);
        assertEquals(1.35, HudConfig.layout.compactScale, 0);
        assertEquals(214, HudConfig.backgroundAlpha);
    }

    @Test public void previousHudCheckpointStillRestoresItsEligibleFields() throws Exception {
        PresetService service = (PresetService) service();
        AutoFishSettings.hudX = 95;
        AutoFishSettings.hudBottom = 90;
        String checkpoint = "{\"format\":\"ceqol-hud-undo\",\"version\":1,"
                + "\"before\":{\"fishing\":{\"hudX\":8,\"hudBottom\":58}},"
                + "\"after\":{\"fishing\":{\"hudX\":70,\"hudBottom\":90}}}";
        Files.write(service.directory("preset-backups").resolve("Last before apply.json"),
                checkpoint.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        PresetService.UndoPreview preview = service.previewUndo();
        assertTrue(preview.isHudLayout());
        assertEquals(1, preview.fieldCount());
        assertTrue(preview.affects("fishing", "hudBottom"));
        service.undo(preview);
        assertEquals(95, AutoFishSettings.hudX);
        assertEquals(58, AutoFishSettings.hudBottom);
    }

    @Test public void legacyOrdinaryCheckpointRemainsAvailableAsBackup() throws Exception {
        PresetService service = (PresetService) service();
        AutoFishSettings.hudX = 8;
        byte[] backup = PresetJson.encode(service.capture("Before apply", "fishing"));
        Path checkpoint = service.directory("preset-backups").resolve("Last before apply.json");
        Files.write(checkpoint, backup);
        AutoFishSettings.hudX = 70;

        assertFalse(service.hasUndo());
        try {
            service.undo();
            fail("A before-only checkpoint cannot identify the fields a preset changed");
        } catch (IOException expected) {
            assertEquals(70, AutoFishSettings.hudX);
        }
        assertArrayEquals(backup, Files.readAllBytes(checkpoint));
        assertTrue(service.history().isEmpty());
        JsonObject fresh = service.capture("New position", "fishing");
        fresh.getAsJsonObject("settings").getAsJsonObject("fishing").addProperty("hudX", 90);
        service.apply(fresh);
        assertEquals(1, service.history().size());
        try (java.util.stream.Stream<Path> paths = Files.walk(checkpoint.getParent())) {
            Path retained = paths.filter(path -> path.endsWith("previous-checkpoint.json")).findFirst().get();
            assertArrayEquals(backup, Files.readAllBytes(retained));
        }
    }

    @Test public void laterFileFailureRollsBackEarlierWritesAndLiveValues()throws Exception {
        PresetService service=(PresetService)service();JsonObject doc=service.defaults("all");
        Path second=temp.getRoot().toPath().resolve("thirstpreview.cfg");
        byte[] malformed="client {\n \"unclosed\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);Files.write(second,malformed);
        try{service.apply(doc);fail("Blocked second file should fail");}catch(java.io.IOException expected){}
        assertFalse(Files.exists(temp.getRoot().toPath().resolve("sdtemperaturehud.cfg")));
        assertArrayEquals(malformed,Files.readAllBytes(second));
        assertEquals(original,new PresetSchema().capture("all",false));
        assertFalse(service.hasUndo());
    }
    @Test public void scopedResetIgnoresInvalidValuesInUnrelatedFeature()throws Exception {
        PresetService service=(PresetService)service();
        dev.rlcraftceaddons.sdtemperaturehud.config.HudConfig.theme.severeCold="invalid";
        service.apply(service.defaults("hydration"));
        assertEquals("invalid",dev.rlcraftceaddons.sdtemperaturehud.config.HudConfig.theme.severeCold);
        assertTrue(dev.rlcraftceaddons.thirstpreview.ThirstPreviewConfig.showTooltip);
    }
    @Test public void directoryLinkCannotCreateAnExternalPresetFolder()throws Exception {
        Path external=Files.createTempDirectory("preset-outside");Path link=temp.getRoot().toPath().resolve("ceqol");
        try {
            try{Files.createSymbolicLink(link,external);}catch(java.io.IOException|UnsupportedOperationException e){
                if(!System.getProperty("os.name").startsWith("Windows"))org.junit.Assume.assumeNoException(e);
                // Directory junctions exercise real-path containment without Windows symlink privilege.
                Process process=new ProcessBuilder("cmd.exe","/d","/c","mklink","/J",link.toString(),external.toString()).redirectErrorStream(true).start();
                if(!process.waitFor(10,java.util.concurrent.TimeUnit.SECONDS)){process.destroyForcibly();fail("Junction setup timed out");}
                assertEquals("Could not create directory junction",0,process.exitValue());
            }
            try{((PresetService)service()).list("presets");fail("External directory link accepted");}catch(java.io.IOException expected){}
            assertFalse(Files.exists(external.resolve("presets")));
        }finally{Files.deleteIfExists(link);Files.deleteIfExists(external);}
    }
    @Test public void refreshFailureRestoresOriginalBytesAndRemainsRetryable()throws Exception {
        java.util.concurrent.atomic.AtomicInteger calls=new java.util.concurrent.atomic.AtomicInteger();
        PresetService service=new PresetService(temp.getRoot().toPath(),()->{if(calls.incrementAndGet()==1)throw new IllegalStateException("cache unavailable");});
        byte[] bytes="general {\n S:unrelated=keep\n}\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Path file=temp.getRoot().toPath().resolve("sdtemperaturehud.cfg");Files.write(file,bytes);
        JsonObject doc=service.defaults("temperature");
        try{service.apply(doc);fail("Refresh should fail");}catch(java.io.IOException expected){}
        assertArrayEquals(bytes,Files.readAllBytes(file));assertEquals(original,new PresetSchema().capture("all",false));
        service.apply(doc);assertTrue(new String(Files.readAllBytes(file),java.nio.charset.StandardCharsets.UTF_8).contains("S:unrelated=keep"));
    }
    @Test public void codecRejectsDuplicatesMissingKeysWrongTypesAndVersions()throws Exception {
        PresetSchema schema=new PresetSchema();JsonObject doc=capture("hydration");
        String text=new String(PresetJson.encode(doc),java.nio.charset.StandardCharsets.UTF_8);
        String duplicate=text.replace("\"version\": 1","\"version\": 1, \"version\": 1");
        try{PresetJson.decode(duplicate.getBytes(java.nio.charset.StandardCharsets.UTF_8),schema);fail("Duplicate accepted");}catch(java.io.IOException expected){}
        doc.getAsJsonObject("settings").getAsJsonObject("hydration").remove("showTooltip");
        reject(doc,schema);
        doc=capture("hydration");doc.getAsJsonObject("settings").getAsJsonObject("hydration").addProperty("showTooltip","true");reject(doc,schema);
        doc=capture("temperature");doc.getAsJsonObject("settings").getAsJsonObject("temperature").addProperty("theme.severeCold","#GG0000");reject(doc,schema);
        doc=capture("temperature");doc.getAsJsonObject("settings").getAsJsonObject("temperature").addProperty("analysis.displayMode","FAKE");reject(doc,schema);
        doc=capture("all");doc.addProperty("version",99);reject(doc,schema);
        try{PresetJson.decode(new byte[PresetJson.MAX_BYTES+1],schema);fail("Size limit ignored");}catch(java.io.IOException expected){}
    }
    private void reject(JsonObject doc,PresetSchema schema)throws Exception {
        try{PresetJson.validate(doc,schema);fail("Invalid preset accepted");}catch(java.io.IOException expected){}
    }
}
