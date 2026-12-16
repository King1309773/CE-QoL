package smoke;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.SoundCategory;
import net.minecraftforge.fml.common.Loader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.Properties;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reviews, applies, and optionally undoes a real shared configuration in isolated processes. */
final class SharedSettingsSmoke {
    private static final String FIRST_AID = "firstaid.cfg";
    private static final String BLUES = "bluesclient.json";
    private static final String XAERO = "xaerohud.txt";
    private static final String XAERO_PROFILE = "xaero/minimap/profiles/default.cfg";
    private static final String BLUES_GROUP = "功能开关";
    private static final String BLUE_OPTION = "物品信息拖动";
    private static final String BLUE_PRIVATE = "开锁世界种子";
    private static final Pattern FIRST_AID_X = Pattern.compile("(?m)^[ \\t]*I:xOffset=(-?\\d+)(?=\\r?$)");
    private static final Pattern FIRST_AID_Y = Pattern.compile("(?m)^[ \\t]*I:yOffset=(-?\\d+)(?=\\r?$)");
    private static final Pattern HARD_MODE = Pattern.compile("(?m)^[ \\t]*B:hardMode=(true|false)(?=\\r?$)");
    private static final Pattern MAP_X = Pattern.compile(
            "(?m)^module;(?=[^\\r\\n]*\\bid=xaerominimap:minimap;)[^\\r\\n]*?\\bx=(-?\\d+)(?=;)");
    private static final Pattern MAP_SCALE = Pattern.compile("(?m)^minimap_ui_scale[ \\t]*=[ \\t]*(\\d+)(?=\\r?$)");
    private static final String PENDING = "helper-settings-pending.json";
    private static final String JOURNAL = "helper-settings-in-progress.json";

    private SharedSettingsSmoke() { }

    static void check(Minecraft mc, String stage) throws Exception {
        require(mc.gameSettings.getSoundLevel(SoundCategory.MASTER) == 0, "Shared settings test must be muted");
        require("../helper-library".equals(System.getProperty("ceqol.helperSettingsDirectory")),
                "Expected the fixture-only helper library");
        Path config = Loader.instance().getConfigDir().toPath().toAbsolutePath().normalize();
        Path game = mc.gameDir.toPath().toAbsolutePath().normalize();
        require(config.equals(game.resolve("config")) && "game".equals(game.getFileName().toString())
                        && "build".equals(game.getParent().getParent().getFileName().toString()),
                "Shared settings test must use a disposable game fixture");
        Path fixture = game.getParent();
        Path library = fixture.resolve("helper-library");
        Path receipt = fixture.resolve("shared-settings-smoke.properties");
        boolean undo = Boolean.getBoolean("drops.checkSharedSettingsUndo");
        if ("queue".equals(stage)) {
            queue(mc, config, fixture.resolve("helper-source").resolve("config"), library, receipt, undo);
        } else if ("applied".equals(stage)) {
            Properties expected = verifyRestart(config, library, receipt);
            if (undo) queueUndo(mc, config, receipt, expected);
        } else if (undo && "undone".equals(stage)) {
            verifyUndo(mc, config, library, fixture, loadReceipt(receipt));
        } else {
            throw new AssertionError("Unknown shared settings test stage");
        }
    }

    private static void queue(Minecraft mc, Path config, Path source, Path library, Path receipt, boolean undo)
            throws Exception {
        require(!Files.exists(library) && !Files.exists(source), "Shared settings fixture is not fresh");
        Files.createDirectories(source);
        byte[] firstAid = Files.readAllBytes(config.resolve(FIRST_AID));
        byte[] blues = Files.readAllBytes(config.resolve(BLUES));
        byte[] xaero = Files.readAllBytes(config.resolve(XAERO));
        byte[] xaeroProfile = Files.readAllBytes(config.resolve(XAERO_PROFILE));
        int firstAidBefore = Integer.parseInt(value(text(firstAid), FIRST_AID_X));
        int firstAidAfter = firstAidBefore == 17 ? 19 : 17;
        int firstAidYBefore = Integer.parseInt(value(text(firstAid), FIRST_AID_Y));
        int firstAidYAfter = firstAidYBefore == 31 ? 32 : 31;
        boolean hardMode = Boolean.parseBoolean(value(text(firstAid), HARD_MODE));
        boolean bluesBefore = blueValue(blues);
        int xaeroBefore = Integer.parseInt(value(text(xaero), MAP_X));
        int xaeroAfter = xaeroBefore == 34 ? 37 : 34;
        int scaleBefore = Integer.parseInt(value(text(xaeroProfile), MAP_SCALE));
        int scaleAfter = scaleBefore == 4 ? 5 : 4;
        require(firstAidX() == firstAidBefore && firstAidY() == firstAidYBefore
                        && firstAidHardMode() == hardMode && blueLoaded() == bluesBefore
                        && minimapScale() == scaleBefore,
                "Running client does not match the original fixture");

        String firstAidSource = replace(text(firstAid), FIRST_AID_X, Integer.toString(firstAidAfter));
        if (undo) firstAidSource = replace(firstAidSource, FIRST_AID_Y, Integer.toString(firstAidYAfter));
        Files.write(source.resolve(FIRST_AID), replace(firstAidSource, HARD_MODE, Boolean.toString(!hardMode))
                .getBytes(StandardCharsets.UTF_8));
        JsonObject bluesSource = parse(blues);
        bluesSource.getAsJsonObject(BLUES_GROUP).addProperty(BLUE_OPTION, !bluesBefore);
        bluesSource.getAsJsonObject(BLUES_GROUP).addProperty(BLUE_PRIVATE, "test-private-seed");
        Files.write(source.resolve(BLUES), bluesSource.toString().getBytes(StandardCharsets.UTF_8));
        Files.write(source.resolve(XAERO), replace(text(xaero), MAP_X, Integer.toString(xaeroAfter))
                .getBytes(StandardCharsets.UTF_8));
        Files.createDirectories(source.resolve(XAERO_PROFILE).getParent());
        Files.write(source.resolve(XAERO_PROFILE), replace(text(xaeroProfile), MAP_SCALE, Integer.toString(scaleAfter))
                .getBytes(StandardCharsets.UTF_8));

        Path profile = export(source, library);
        require(library.equals(profile.getParent()), "Profile was saved outside the fixture library");
        JsonObject files = parse(Files.readAllBytes(profile)).getAsJsonObject("files");
        require(files.entrySet().size() == 4 && files.has("firstaid") && files.has("bluesclient")
                        && files.has("xaerominimap.hud") && files.has("xaerominimap.profile"),
                "Shared archive is missing a sampled mod");
        require(!files.getAsJsonObject("bluesclient").getAsJsonObject(BLUES_GROUP).has(BLUE_PRIVATE),
                "Export included the private BluesClient field");
        require(!files.getAsJsonObject("firstaid").toString().contains("hardMode"),
                "Export included the First Aid gameplay setting");

        openSharedSettings(mc);
        boolean onboarding = Boolean.getBoolean("drops.checkBackupOnboarding");
        if (onboarding) checkOnboarding(mc);
        if (undo) require(!DropsSmoke.button(mc.currentScreen, 6).enabled, "Undo enabled before the first apply");
        queueFirstProfile(mc);
        require(Files.isRegularFile(control(config, PENDING)), "Confirm did not create a pending profile");
        click(mc, 3, "SharedSettingsScreen");
        require(!Files.exists(control(config, PENDING)), "Cancel did not remove the pending profile");
        queueFirstProfile(mc);
        require(Files.isRegularFile(control(config, PENDING)) && !Files.exists(control(config, JOURNAL)),
                "Reconfirm did not leave a pending startup-only restore");
        require(firstAidX() == firstAidBefore && firstAidY() == firstAidYBefore
                        && blueLoaded() == bluesBefore && minimapScale() == scaleBefore
                        && Arrays.equals(firstAid, Files.readAllBytes(config.resolve(FIRST_AID)))
                        && Arrays.equals(blues, Files.readAllBytes(config.resolve(BLUES)))
                        && Arrays.equals(xaero, Files.readAllBytes(config.resolve(XAERO)))
                        && Arrays.equals(xaeroProfile, Files.readAllBytes(config.resolve(XAERO_PROFILE))),
                "Queuing overwrote files or settings used by the running client");

        Properties expected = new Properties();
        expected.setProperty("profile", profile.getFileName().toString());
        expected.setProperty("firstAid.before", Integer.toString(firstAidBefore));
        expected.setProperty("firstAid.after", Integer.toString(firstAidAfter));
        expected.setProperty("firstAid.y.before", Integer.toString(firstAidYBefore));
        expected.setProperty("firstAid.y.after", Integer.toString(undo ? firstAidYAfter : firstAidYBefore));
        expected.setProperty("firstAid.hardMode", Boolean.toString(hardMode));
        expected.setProperty("blues.before", Boolean.toString(bluesBefore));
        expected.setProperty("xaero.before", Integer.toString(xaeroBefore));
        expected.setProperty("xaero.after", Integer.toString(xaeroAfter));
        expected.setProperty("xaero.scale.before", Integer.toString(scaleBefore));
        expected.setProperty("xaero.scale.after", Integer.toString(scaleAfter));
        saveReceipt(receipt, expected);
        if (onboarding) checkExportButton(mc, library, profile);
        System.out.println("DROPS_SMOKE_SHARED_SETTINGS_QUEUE_PASS nativeUi=true cancel=true "
                + "firstAid=true blues=true xaero=true filesUnchanged=true");
    }

    private static Properties verifyRestart(Path config, Path library, Path receipt) throws Exception {
        Properties expected = loadReceipt(receipt);
        int firstAidBefore = Integer.parseInt(expected.getProperty("firstAid.before"));
        int firstAidAfter = Integer.parseInt(expected.getProperty("firstAid.after"));
        boolean hardMode = Boolean.parseBoolean(expected.getProperty("firstAid.hardMode"));
        boolean bluesBefore = Boolean.parseBoolean(expected.getProperty("blues.before"));
        int xaeroBefore = Integer.parseInt(expected.getProperty("xaero.before"));
        int xaeroAfter = Integer.parseInt(expected.getProperty("xaero.after"));
        int scaleBefore = Integer.parseInt(expected.getProperty("xaero.scale.before"));
        int scaleAfter = Integer.parseInt(expected.getProperty("xaero.scale.after"));
        require(!Files.exists(control(config, PENDING)) && !Files.exists(control(config, JOURNAL)),
                "Startup left a pending transaction or an unfinished journal");
        require("applied".equals(text(Files.readAllBytes(control(config, "helper-settings-status.txt")))),
                "Startup did not report the queued settings as applied");
        require(Files.isRegularFile(library.resolve(expected.getProperty("profile"))),
                "Shared profile was not retained for the next instance");

        String firstAid = text(Files.readAllBytes(config.resolve(FIRST_AID)));
        require(firstAidX() == firstAidAfter && Integer.parseInt(value(firstAid, FIRST_AID_X)) == firstAidAfter,
                "First Aid did not read the new overlay offset at startup");
        require(firstAidY() == Integer.parseInt(expected.getProperty("firstAid.y.after"))
                        && value(firstAid, FIRST_AID_Y).equals(expected.getProperty("firstAid.y.after")),
                "First Aid did not read the expected vertical offset at startup");
        require(firstAidHardMode() == hardMode && Boolean.parseBoolean(value(firstAid, HARD_MODE)) == hardMode,
                "Restoring the overlay modified First Aid gameplay settings");
        require(blueLoaded() != bluesBefore && blueValue(Files.readAllBytes(config.resolve(BLUES))) != bluesBefore,
                "BluesClient did not read the transferred tooltip preference");
        require(Integer.parseInt(value(text(Files.readAllBytes(config.resolve(XAERO))), MAP_X)) == xaeroAfter,
                "Xaero's saved minimap horizontal position did not transfer");
        require(minimapScale() == scaleAfter
                        && Integer.parseInt(value(text(Files.readAllBytes(config.resolve(XAERO_PROFILE))), MAP_SCALE)) == scaleAfter,
                "Xaero did not read the transferred minimap scale at startup");

        try (DirectoryStream<Path> originals = Files.newDirectoryStream(control(config, ""),
                "helper-settings-originals-*.json")) {
            Path original = null;
            for (Path candidate : originals) {
                require(original == null, "More than one archive was captured for a single restore");
                original = candidate;
            }
            require(original != null, "No original files were kept");
            expected.setProperty("appliedArchive", original.getFileName().toString());
            JsonObject files = parse(Files.readAllBytes(original)).getAsJsonObject("files");
            require(Integer.parseInt(value(text(original(files, "firstaid", FIRST_AID)), FIRST_AID_X)) == firstAidBefore
                            && value(text(original(files, "firstaid", FIRST_AID)), FIRST_AID_Y)
                            .equals(expected.getProperty("firstAid.y.before"))
                            && blueValue(original(files, "bluesclient", BLUES)) == bluesBefore
                            && Integer.parseInt(value(text(original(files, "xaerominimap.hud", XAERO)), MAP_X)) == xaeroBefore
                            && Integer.parseInt(value(text(original(files, "xaerominimap.profile", XAERO_PROFILE)), MAP_SCALE)) == scaleBefore,
                    "Archived rollback values do not match the previous configuration");
        }
        System.out.println("DROPS_SMOKE_SHARED_SETTINGS_RESTART_PASS firstAidLoaded=true hardModePreserved=true "
                + "bluesLoaded=true xaeroLoaded=true xaeroPositionSaved=true archive=true pendingCleared=true");
        return expected;
    }

    private static void queueUndo(Minecraft mc, Path config, Path receipt, Properties expected) throws Exception {
        Path firstAidConfig = config.resolve(FIRST_AID);
        int manualY = "71".equals(expected.getProperty("firstAid.y.before")) ? 72 : 71;
        String edited = replace(text(Files.readAllBytes(firstAidConfig)), FIRST_AID_Y, Integer.toString(manualY));
        Files.write(firstAidConfig, edited.getBytes(StandardCharsets.UTF_8));
        Object overlay = firstAidOverlay();
        overlay.getClass().getField("yOffset").setInt(overlay, manualY);
        expected.setProperty("firstAid.y.manual", Integer.toString(manualY));
        expected.setProperty("xaero.manual", "47".equals(expected.getProperty("xaero.before")) ? "48" : "47");
        Path archive = control(config, expected.getProperty("appliedArchive"));
        Files.copy(archive, receipt.resolveSibling("shared-settings-original-before-undo.json"));
        saveReceipt(receipt, expected);

        String[] checkedFiles = {FIRST_AID, BLUES, XAERO, XAERO_PROFILE};
        byte[][] beforeQueue = new byte[checkedFiles.length][];
        for (int i = 0; i < checkedFiles.length; i++) {
            beforeQueue[i] = Files.readAllBytes(config.resolve(checkedFiles[i]));
        }
        openSharedSettings(mc);
        click(mc, 6, "SettingsChangesScreen");
        click(mc, 1, "SharedSettingsScreen");
        require(!Files.exists(control(config, PENDING)), "Closing undo preview queued an operation");
        click(mc, 6, "SettingsChangesScreen");
        click(mc, 0, "SharedSettingsScreen");
        require(Files.isRegularFile(control(config, PENDING)), "Confirm did not queue undo");
        click(mc, 3, "SharedSettingsScreen");
        require(!Files.exists(control(config, PENDING)), "Cancel did not clear the queued undo");
        click(mc, 6, "SettingsChangesScreen");
        click(mc, 0, "SharedSettingsScreen");
        require(Files.isRegularFile(control(config, PENDING)) && !Files.exists(control(config, JOURNAL)),
                "Undo must wait for the next startup");
        for (int i = 0; i < checkedFiles.length; i++) {
            require(Arrays.equals(beforeQueue[i], Files.readAllBytes(config.resolve(checkedFiles[i]))),
                    "Undo preview or confirmation rewrote " + checkedFiles[i]);
        }
        System.out.println("DROPS_SMOKE_SHARED_SETTINGS_UNDO_QUEUE_PASS nativeUi=true previewCancel=true "
                + "queueCancel=true filesUnchanged=true");
    }

    private static void verifyUndo(Minecraft mc, Path config, Path library, Path fixture, Properties expected)
            throws Exception {
        require(!Files.exists(control(config, PENDING)) && !Files.exists(control(config, JOURNAL)),
                "Startup left a pending undo or an unfinished journal");
        require("undone".equals(text(Files.readAllBytes(control(config, "helper-settings-status.txt")))),
                "Startup did not report the queued undo as complete");
        require(Files.isRegularFile(library.resolve(expected.getProperty("profile"))),
                "Undo removed a shared backup");

        String firstAid = text(Files.readAllBytes(config.resolve(FIRST_AID)));
        String firstAidXBefore = expected.getProperty("firstAid.before");
        String manualY = expected.getProperty("firstAid.y.manual");
        require(firstAidX() == Integer.parseInt(firstAidXBefore) && value(firstAid, FIRST_AID_X).equals(firstAidXBefore),
                "Undo did not restore the untouched First Aid setting");
        require(firstAidY() == Integer.parseInt(manualY) && value(firstAid, FIRST_AID_Y).equals(manualY),
                "Undo overwrote a manual First Aid change in the same file");
        require(firstAidHardMode() == Boolean.parseBoolean(expected.getProperty("firstAid.hardMode"))
                        && value(firstAid, HARD_MODE).equals(expected.getProperty("firstAid.hardMode")),
                "Undo modified First Aid gameplay settings");
        boolean bluesBefore = Boolean.parseBoolean(expected.getProperty("blues.before"));
        require(blueLoaded() == bluesBefore && blueValue(Files.readAllBytes(config.resolve(BLUES))) == bluesBefore,
                "Undo did not restore BluesClient");
        String oldScale = expected.getProperty("xaero.scale.before");
        require(minimapScale() == Integer.parseInt(oldScale)
                        && value(text(Files.readAllBytes(config.resolve(XAERO_PROFILE))), MAP_SCALE).equals(oldScale),
                "Undo did not restore Xaero's untouched minimap scale");
        require(value(text(Files.readAllBytes(config.resolve(XAERO))), MAP_X).equals(expected.getProperty("xaero.manual")),
                "Undo overwrote a Xaero HUD change made after confirmation");

        require(Arrays.equals(Files.readAllBytes(control(config, expected.getProperty("appliedArchive"))),
                        Files.readAllBytes(fixture.resolve("shared-settings-original-before-undo.json"))),
                "Undo modified the archived original settings");
        openSharedSettings(mc);
        require(!DropsSmoke.button(mc.currentScreen, 6).enabled, "Completed undo unexpectedly offers another undo");
        System.out.println("DROPS_SMOKE_SHARED_SETTINGS_UNDO_RESTART_PASS firstAidRestored=true manualFieldPreserved=true "
                + "bluesRestored=true xaeroScaleRestored=true lateEditPreserved=true archive=true pendingCleared=true noRedo=true");
    }

    private static Properties loadReceipt(Path receipt) throws Exception {
        Properties expected = new Properties();
        try (InputStream input = Files.newInputStream(receipt)) {
            expected.load(input);
        }
        return expected;
    }

    private static void saveReceipt(Path receipt, Properties expected) throws Exception {
        try (OutputStream output = Files.newOutputStream(receipt)) {
            expected.store(output, "Expected values after the isolated restart");
        }
    }

    private static void openSharedSettings(Minecraft mc) throws Exception {
        mc.displayGuiScreen(new CEQoLConfigScreen(mc.currentScreen));
        click(mc, 15, "CategoryScreen");
        click(mc, DropsSmoke.categoryLink(mc.currentScreen,"HELPER_SETTINGS").id, "SharedSettingsScreen");
    }

    private static void checkOnboarding(Minecraft mc) throws Exception {
        GuiScreen parent = mc.currentScreen;
        mc.displayGuiScreen(new CEQoLConfigScreen(parent));
        requireLabel(mc.currentScreen, 15, "ceqol.nav.BACKUPS");
        click(mc, 15, "CategoryScreen");
        click(mc, DropsSmoke.categoryLink(mc.currentScreen,"PRESET_LIBRARY").id, "PresetConfigScreen");
        requireLabel(mc.currentScreen, 4, "ceqol.presets.save_current");
        requireLabel(mc.currentScreen, 5, "ceqol.presets.apply");
        checkGuide(mc, 19, "PresetConfigScreen");

        mc.displayGuiScreen(new CEQoLConfigScreen(parent));
        click(mc, 15, "CategoryScreen");
        click(mc, DropsSmoke.categoryLink(mc.currentScreen,"PERSONAL_BACKUP").id, "PersonalBackupScreen");
        requireLabel(mc.currentScreen, 7, "ceqol.shared.title");
        checkGuide(mc, 8, "PersonalBackupScreen");
        click(mc, 7, "SharedSettingsScreen");
        requireLabel(mc.currentScreen, 1, "ceqol.shared.save");
        requireLabel(mc.currentScreen, 7, "ceqol.shared.guide");
        checkGuide(mc, 7, "SharedSettingsScreen");

        GuiScreen helper = mc.currentScreen;
        int width = helper.width;
        int height = helper.height;
        helper.setWorldAndResolution(mc, 256, 184);
        try {
            GuiButton export = DropsSmoke.button(helper, 1);
            GuiButton guide = DropsSmoke.button(helper, 7);
            GuiButton profile = DropsSmoke.button(helper, 10);
            require(export.x + export.width <= guide.x && export.y + export.height <= profile.y
                            && profile.y + profile.height <= DropsSmoke.button(helper, 0).y,
                    "Help, export, backup list or footer overlap at 256x184");
            click(mc, 7, "SettingsChangesScreen");
            click(mc, 1, "SharedSettingsScreen");
        } finally {
            helper.setWorldAndResolution(mc, width, height);
        }
    }

    private static void checkGuide(Minecraft mc, int button, String page) throws Exception {
        click(mc, button, "SettingsChangesScreen");
        click(mc, 1, page);
    }

    private static void requireLabel(GuiScreen screen, int id, String key) {
        require(I18n.hasKey(key) && I18n.format(key).equals(DropsSmoke.button(screen, id).displayString),
                "Missing translated action " + key);
    }

    private static void checkExportButton(Minecraft mc, Path library, Path profile) throws Exception {
        click(mc, 1, "SharedSettingsScreen");
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(library, "*.json")) {
            int exported = 0;
            for (Path path : entries) {
                if (path.equals(profile)) continue;
                JsonObject files = parse(Files.readAllBytes(path)).getAsJsonObject("files");
                require(files.has("firstaid") && files.has("bluesclient") && files.has("xaerominimap.hud"),
                        "Export button did not capture the supported helper mods");
                exported++;
            }
            require(exported == 1, "Expected one new shared JSON from the export button");
        }
        System.out.println("DROPS_SMOKE_BACKUP_ONBOARDING_PASS translatedActions=true guides=true "
                + "compactLayout=true sourceExport=true");
    }

    private static Path export(Path source, Path library) throws ReflectiveOperationException {
        Class<?> service = Class.forName("dev.rlcraftceaddons.ceqol.presets.SharedSettingsService");
        Predicate<String> installed = mod -> "firstaid".equals(mod) || "bluesclient".equals(mod) || "xaerominimap".equals(mod);
        Object instance = service.getConstructor(Path.class, Path.class, Predicate.class).newInstance(source, library, installed);
        return (Path) service.getMethod("exportCurrent").invoke(instance);
    }

    private static void queueFirstProfile(Minecraft mc) throws Exception {
        click(mc, 10, "SettingsChangesScreen");
        click(mc, 0, "SharedSettingsScreen");
    }

    private static void click(Minecraft mc, int id, String expected) throws Exception {
        GuiScreen screen = mc.currentScreen;
        require(screen != null, "Helper settings screen closed unexpectedly");
        GuiButton button = DropsSmoke.button(screen, id);
        require(button.enabled, "Expected active helper settings button " + id);
        DropsSmoke.click(screen, button);
        require(mc.currentScreen != null && expected.equals(mc.currentScreen.getClass().getSimpleName()),
                "Helper settings button " + id + " did not open " + expected);
    }

    private static int firstAidX() throws ReflectiveOperationException {
        Object overlay = firstAidOverlay();
        return overlay.getClass().getField("xOffset").getInt(overlay);
    }

    private static int firstAidY() throws ReflectiveOperationException {
        Object overlay = firstAidOverlay();
        return overlay.getClass().getField("yOffset").getInt(overlay);
    }

    private static Object firstAidOverlay() throws ReflectiveOperationException {
        return Class.forName("ichttt.mods.firstaid.FirstAidConfig").getField("overlay").get(null);
    }

    private static boolean firstAidHardMode() throws ReflectiveOperationException {
        return Class.forName("ichttt.mods.firstaid.FirstAidConfig").getField("hardMode").getBoolean(null);
    }

    private static boolean blueLoaded() throws ReflectiveOperationException {
        Object value = Class.forName("com.blue.bluesclient.config.BCConfig").getField("ToolTipScroller").get(null);
        return (Boolean) value.getClass().getMethod("getBooleanValue").invoke(value);
    }

    private static int minimapScale() throws ReflectiveOperationException {
        Class<?> hudMod = Class.forName("xaero.common.HudMod");
        Object instance = hudMod.getField("INSTANCE").get(null);
        Object channel = hudMod.getMethod("getHudConfigs").invoke(instance);
        Object manager = channel.getClass().getMethod("getClientConfigManager").invoke(channel);
        Object option = Class.forName("xaero.hud.minimap.common.config.option.MinimapProfiledConfigOptions")
                .getField("UI_SCALE").get(null);
        Class<?> configOption = Class.forName("xaero.lib.common.config.option.ConfigOption");
        return ((Number) manager.getClass().getMethod("getEffective", configOption).invoke(manager, option)).intValue();
    }

    private static boolean blueValue(byte[] configuration) {
        return parse(configuration).getAsJsonObject(BLUES_GROUP).get(BLUE_OPTION).getAsBoolean();
    }

    private static byte[] original(JsonObject files, String key, String name) {
        JsonObject entry = files.getAsJsonObject(key);
        require(entry != null && name.equals(entry.get("path").getAsString()), "Unexpected saved path for " + key);
        return Base64.getDecoder().decode(entry.get("original").getAsString());
    }

    private static Path control(Path config, String file) {
        return config.resolve("ceqol").resolve(file);
    }

    private static JsonObject parse(byte[] bytes) {
        return new JsonParser().parse(text(bytes)).getAsJsonObject();
    }

    private static String text(byte[] bytes) {
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static String value(String text, Pattern field) {
        Matcher match = field.matcher(text);
        require(match.find(), "Missing expected fixture setting");
        return match.group(1);
    }

    private static String replace(String text, Pattern field, String value) {
        Matcher match = field.matcher(text);
        require(match.find(), "Missing expected source setting");
        return text.substring(0, match.start(1)) + value + text.substring(match.end(1));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
