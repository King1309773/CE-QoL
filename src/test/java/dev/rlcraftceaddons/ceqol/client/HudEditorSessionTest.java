package dev.rlcraftceaddons.ceqol.client;

import com.northwestwind.forgeautofish.AutoFishSettings;
import dev.rlcraftceaddons.ceqol.config.ConfigFileStore;
import dev.rlcraftceaddons.sdtemperaturehud.client.HudSettings;
import dev.rlcraftceaddons.sdtemperaturehud.client.layout.*;
import dev.rlcraftceaddons.sdtemperaturehud.config.HudConfig;
import dev.rlcraftceaddons.sdtemperaturehud.config.HudConfigNormalizer;
import dev.rlcraftceaddons.ceqol.presets.*;
import com.google.gson.JsonObject;
import java.nio.file.*;
import java.lang.reflect.Field;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class HudEditorSessionTest {
    @Rule public TemporaryFolder temp=new TemporaryFolder();
    private Field home;private Object oldHome;private JsonObject original;
    @Before public void before()throws Exception {home=FMLInjectionData.class.getDeclaredField("minecraftHome");home.setAccessible(true);oldHome=home.get(null);home.set(null,temp.getRoot());original=new PresetSchema().capture("all",false);}
    @After public void after()throws Exception {new PresetSchema().applyLive(original);home.set(null,oldHome);}
    private HudEditorSession session(){return new HudEditorSession(HudSettings.of(0,0,1,214),new FishingHudLayout(8,58),320,180,40,10,100,70);}

    @Test public void draftUndoTreatsAnEntireGestureAsOneEditAndKeepsOtherPanels() {
        HudEditorSession draft = session();
        HudLayoutState original = draft.temperature().state(HudPanel.COMPACT);
        draft.edit(() -> draft.fishing(draft.fishing().withScale(1.5)));
        FishingHudLayout scaledFishing = draft.fishing();
        draft.beginEdit();
        draft.temperature().beginDrag(0, 0, 320, 180, 40, 10);
        draft.temperature().dragTo(20, -10, 320, 180, 40, 10);
        draft.temperature().dragTo(35, -20, 320, 180, 40, 10);
        draft.temperature().endDrag();
        draft.finishEdit();
        HudLayoutState moved = draft.temperature().state(HudPanel.COMPACT);
        assertNotEquals(original, moved);

        draft.temperature().select(HudPanel.ANALYSIS);
        draft.undo();
        assertEquals(original, draft.temperature().state(HudPanel.COMPACT));
        assertEquals(scaledFishing, draft.fishing());
        assertEquals(HudPanel.ANALYSIS, draft.temperature().selected());
        draft.redo();
        assertEquals(moved, draft.temperature().state(HudPanel.COMPACT));
        assertEquals(scaledFishing, draft.fishing());
    }

    @Test public void noOpKeepsRedoAndChangingAnyPanelClearsIt() {
        HudEditorSession draft = session();
        FishingHudLayout before = draft.fishing();
        draft.edit(() -> draft.fishing(draft.fishing().withScale(1.5)));
        draft.undo();
        draft.edit(() -> draft.fishing(before));
        draft.redo();
        assertEquals(1.5, draft.fishing().scale(), 0);
        draft.undo();
        draft.edit(() -> draft.reset(HudPanel.ANALYSIS, 640, 360, 40, 10, 100, 70));
        draft.redo();
        assertEquals(before, draft.fishing());
        assertEquals(0, temp.getRoot().list().length);
    }

    @Test public void savingAtTheStartOfHistoryWritesNoLayout() throws Exception {
        HudEditorSession draft = session();
        draft.edit(() -> draft.fishing(new FishingHudLayout(70, 90, 1.5)));
        draft.undo();
        draft.save(new PresetService(temp.getRoot().toPath(), () -> {}), 320, 180, 40, 10, 100, 70);
        draft.redo();
        assertTrue(draft.isClosed());
        assertEquals(new FishingHudLayout(8, 58), draft.fishing());
        assertEquals(0, temp.getRoot().list().length);
    }

    @Test public void fishingScaleSavesAndUndoesWithoutChangingOtherFishingOptions() throws Exception {
        AutoFishSettings.hudScale = 1.0;
        HudEditorSession draft = session();
        draft.fishing(draft.fishing().withScale(1.5));
        PresetService service = new PresetService(temp.getRoot().toPath(), () -> {});
        draft.save(service, 320, 180, 40, 10, 100, 70);
        assertEquals(1.5, AutoFishSettings.hudScale, 0);
        Path path = temp.getRoot().toPath().resolve("ceqol.cfg");
        assertEquals(1.5, ConfigFileStore.read(path.toFile()).get("fishing", "hudScale", 1.0).getDouble(), 0);
        assertTrue(service.previewUndo().affects("fishing", "hudScale"));
        AutoFishSettings.durabilityReserve = 33;
        service.undo();
        assertEquals(1.0, AutoFishSettings.hudScale, 0);
        assertEquals(33, AutoFishSettings.durabilityReserve);
        service.undo();
        assertEquals(1.5, AutoFishSettings.hudScale, 0);
    }

    @Test public void olderFishingPresetKeepsTheCurrentScale() throws Exception {
        AutoFishSettings.hudScale = 1.5;
        PresetService service = new PresetService(temp.getRoot().toPath(), () -> {});
        JsonObject document = service.capture("Old fishing", "fishing");
        JsonObject fishing = document.getAsJsonObject("settings").getAsJsonObject("fishing");
        fishing.remove("hudScale");
        fishing.addProperty("durabilityReserve", 37);
        service.apply(document);
        assertEquals(37, AutoFishSettings.durabilityReserve);
        assertEquals(1.5, AutoFishSettings.hudScale, 0);
    }

    @Test public void scaledFishingBoundsAndMovementStayInsideTheWindow() {
        FishingHudLayout layout = new FishingHudLayout(4096, 0).withScale(2);
        HudBounds bounds = layout.bounds(320, 180, 80, 9);
        assertEquals(166, bounds.getWidth());
        assertEquals(24, bounds.getHeight());
        assertEquals(319, bounds.getX() + bounds.getWidth());
        assertEquals(179, bounds.getY() + bounds.getHeight());
        assertEquals(2.0, layout.moveBy(-1, -1, 320, 180, 80, 9).scale(), 0);
        assertEquals(2.0, layout.withScale(3).scale(), 0);
    }
    @Test public void cancelAndReplacementCannotPersistEvenAfterDragging()throws Exception {
        HudEditorSession draft=session();draft.fishing(new FishingHudLayout(70,90));draft.cancel();draft.cancel();
        draft.save(new PresetService(temp.getRoot().toPath(),()->{}),320,180,40,10,100,70);
        assertTrue(draft.isClosed());assertEquals(0,temp.getRoot().list().length);
    }
    @Test public void failedSaveKeepsDraftForRetryAndSuccessfulSaveClosesIt()throws Exception {
        HudEditorSession draft=session();draft.fishing(new FishingHudLayout(70,90));
        Path blocked=temp.getRoot().toPath().resolve("ceqol.cfg");Files.createDirectory(blocked);
        PresetService service=new PresetService(temp.getRoot().toPath(),()->{});
        try{draft.save(service,320,180,40,10,100,70);fail("Expected blocked save");}catch(java.io.IOException expected){}
        assertFalse(draft.isClosed());assertEquals(70,draft.fishing().x());
        Files.delete(blocked);draft.save(service,320,180,40,10,100,70);
        assertTrue(draft.isClosed());assertEquals(70,com.northwestwind.forgeautofish.AutoFishSettings.hudX);
        assertFalse(Files.exists(temp.getRoot().toPath().resolve("sdtemperaturehud.cfg")));
    }
    @Test public void resetUsesCurrentResolutionAndResizeKeepsDraftCoordinates() {
        HudEditorSession draft=session();HudLayoutState old=draft.temperature().state(HudPanel.COMPACT);
        draft.fishing(new FishingHudLayout(70,90));
        draft.reset(HudPanel.COMPACT,640,360,40,10,100,70);
        assertNotEquals(old,draft.temperature().state(HudPanel.COMPACT));
        assertEquals((360-65-10)/360D,draft.temperature().state(HudPanel.COMPACT).getNormalizedY(),.00001);
        assertEquals(70,draft.fishing().x());assertEquals(90,draft.fishing().bottom());
    }
    @Test public void undoAndRedoFishingPositionPreserveNewerProtectionSettings()throws Exception {
        AutoFishSettings.hudX=8;AutoFishSettings.hudBottom=58;
        AutoFishSettings.protectRod=true;AutoFishSettings.durabilityReserve=10;
        HudEditorSession draft=session();draft.fishing(new FishingHudLayout(70,90));
        Path root=temp.getRoot().toPath();
        draft.save(new PresetService(root,()->{}),320,180,40,10,100,70);

        java.io.File file=root.resolve("ceqol.cfg").toFile();
        ConfigFileStore.write(file,c->{
            c.get("fishing","protectRod",true).set(false);
            c.get("fishing","durabilityReserve",10).set(27);
        },c->!c.get("fishing","protectRod",true).getBoolean());
        AutoFishSettings.protectRod=false;AutoFishSettings.durabilityReserve=27;

        PresetService reopened=new PresetService(root,()->{});
        reopened.undo();
        assertEquals(8,AutoFishSettings.hudX);assertEquals(58,AutoFishSettings.hudBottom);
        assertFalse(AutoFishSettings.protectRod);assertEquals(27,AutoFishSettings.durabilityReserve);
        assertEquals(27,ConfigFileStore.read(file).get("fishing","durabilityReserve",10).getInt());

        reopened.undo();
        assertEquals(70,AutoFishSettings.hudX);assertEquals(90,AutoFishSettings.hudBottom);
        assertFalse(AutoFishSettings.protectRod);assertEquals(27,AutoFishSettings.durabilityReserve);
    }
    @Test public void undoSkipsPositionComponentEditedAgain()throws Exception {
        AutoFishSettings.hudX=8;AutoFishSettings.hudBottom=58;
        HudEditorSession draft=session();draft.fishing(new FishingHudLayout(70,90));
        PresetService service=new PresetService(temp.getRoot().toPath(),()->{});
        draft.save(service,320,180,40,10,100,70);
        PresetService.UndoPreview original=service.previewUndo();
        AutoFishSettings.hudX=95;

        try{service.undo(original);fail("Confirmation should be refreshed after a newer edit");}catch(java.io.IOException expected){}
        assertEquals(90,AutoFishSettings.hudBottom);
        PresetService.UndoPreview current=service.previewUndo();
        assertTrue(current.isHudLayout());assertTrue(current.affects("fishing","hudBottom"));
        assertFalse(current.affects("fishing","hudX"));
        service.undo();
        assertEquals(95,AutoFishSettings.hudX);assertEquals(58,AutoFishSettings.hudBottom);
        service.undo();
        assertEquals(95,AutoFishSettings.hudX);assertEquals(90,AutoFishSettings.hudBottom);
    }
    @Test public void undoLegacyMigrationRestoresBothPanelsAndKeepsNewAppearance()throws Exception {
        HudConfig.layout.version=0;HudConfig.xOffset=16;HudConfig.yOffset=-8;HudConfig.scale=1.4;
        HudConfig.layout.compactX=.7;HudConfig.layout.compactY=.6;HudConfig.layout.compactScale=1;
        HudConfig.layout.analysisX=.8;HudConfig.layout.analysisY=.9;HudConfig.layout.analysisScale=1;
        HudConfig.backgroundAlpha=214;
        HudEditorSession draft=new HudEditorSession(HudSettings.fromConfig(),new FishingHudLayout(8,58),320,180,40,10,100,70);
        draft.reset(HudPanel.COMPACT,320,180,40,10,100,70);
        PresetService service=new PresetService(temp.getRoot().toPath(),()->{});
        draft.save(service,320,180,40,10,100,70);
        assertEquals(1,HudConfig.layout.version);
        assertNotEquals(.8,HudConfig.layout.analysisX,0);
        java.io.File file=temp.getRoot().toPath().resolve("sdtemperaturehud.cfg").toFile();
        ConfigFileStore.write(file,c->{
            c.get("general","BackgroundAlpha",214).set(155);
            c.get("general","XOffset",16).set(20);
        },c->c.get("general","BackgroundAlpha",214).getInt()==155);
        HudConfig.backgroundAlpha=155;HudConfig.xOffset=20;

        service.undo();
        assertEquals(0,HudConfig.layout.version);
        assertEquals(.7,HudConfig.layout.compactX,0);assertEquals(.6,HudConfig.layout.compactY,0);
        assertEquals(.8,HudConfig.layout.analysisX,0);assertEquals(.9,HudConfig.layout.analysisY,0);
        assertEquals(1,HudConfig.layout.analysisScale,0);
        assertEquals(155,HudConfig.backgroundAlpha);assertEquals(20,HudConfig.xOffset);
        assertEquals(155,ConfigFileStore.read(file).get("general","BackgroundAlpha",214).getInt());
        assertEquals(20,ConfigFileStore.read(file).get("general","XOffset",16).getInt());
    }
    @Test public void undoKeepsBothModernPanelsWhenANewerEditConflictsWithMigration()throws Exception {
        HudConfig.layout.version=0;AutoFishSettings.hudX=8;AutoFishSettings.hudBottom=58;
        HudEditorSession draft=session();
        draft.reset(HudPanel.COMPACT,640,360,40,10,100,70);
        draft.fishing(new FishingHudLayout(70,90));
        PresetService service=new PresetService(temp.getRoot().toPath(),()->{});
        draft.save(service,640,360,40,10,100,70);
        double compactX=HudConfig.layout.compactX;
        HudConfig.layout.analysisScale=1.5;

        service.undo();
        assertEquals(1,HudConfig.layout.version);
        assertEquals(compactX,HudConfig.layout.compactX,0);
        assertEquals(1.5,HudConfig.layout.analysisScale,0);
        assertEquals(8,AutoFishSettings.hudX);assertEquals(58,AutoFishSettings.hudBottom);
    }
    @Test public void failedUndoRestoresBothConfigFilesAndRetainsCheckpointForRetry()throws Exception {
        HudConfig.layout.version=0;AutoFishSettings.hudX=8;AutoFishSettings.hudBottom=58;
        HudEditorSession draft=session();
        draft.reset(HudPanel.COMPACT,640,360,40,10,100,70);
        draft.fishing(new FishingHudLayout(70,90));
        Path root=temp.getRoot().toPath();
        java.util.concurrent.atomic.AtomicInteger refreshes=new java.util.concurrent.atomic.AtomicInteger();
        PresetService service=new PresetService(root,()->{if(refreshes.incrementAndGet()==2)throw new IllegalStateException("cache unavailable");});
        draft.save(service,640,360,40,10,100,70);
        Path fishing=root.resolve("ceqol.cfg"),temperature=root.resolve("sdtemperaturehud.cfg");
        byte[] fishingBytes=Files.readAllBytes(fishing),temperatureBytes=Files.readAllBytes(temperature);

        try{service.undo();fail("Undo should report the failed refresh");}catch(java.io.IOException expected){}
        assertArrayEquals(fishingBytes,Files.readAllBytes(fishing));
        assertArrayEquals(temperatureBytes,Files.readAllBytes(temperature));
        assertEquals(1,HudConfig.layout.version);assertEquals(70,AutoFishSettings.hudX);
        service.undo();
        assertEquals(0,HudConfig.layout.version);assertEquals(8,AutoFishSettings.hudX);
    }
    @Test public void undoCanRestoreLegacyLayoutAfterForgeNormalizesPanelScale()throws Exception {
        HudConfig.layout.version=0;
        HudConfig.layout.compactScale=1.35;HudConfig.layout.analysisScale=1.37;
        HudEditorSession draft=new HudEditorSession(HudSettings.fromConfig(),new FishingHudLayout(8,58),320,180,40,10,100,70);
        draft.temperature().wheel(120,320,180,40,10);
        PresetService service=new PresetService(temp.getRoot().toPath(),()->{});
        draft.save(service,320,180,40,10,100,70);
        assertEquals(1,HudConfig.layout.version);
        HudConfigNormalizer.normalize();
        assertEquals(1.4,HudConfig.layout.compactScale,0);

        service.undo();
        assertEquals(0,HudConfig.layout.version);
        assertEquals(1.35,HudConfig.layout.compactScale,0);
        assertEquals(1.35,HudConfig.layout.analysisScale,0);
        service.undo();
        assertEquals(1,HudConfig.layout.version);
        assertEquals(1.4,HudConfig.layout.compactScale,0);
    }
}
