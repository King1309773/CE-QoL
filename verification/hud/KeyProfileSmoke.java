package smoke;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.northwestwind.forgeautofish.keybind.KeyBinds;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.input.Keyboard;

/** Drives the key profile library against the real Forge bindings and options file. */
final class KeyProfileSmoke {
    private static final int LIBRARY = 7, UNDO = 6;
    private static final int DONE = 0, IMPORT_TAB = 2, SAVE = 3, PREVIEW = 4, EXPORT = 5, IMPORT = 6, ROW = 20;
    private static final int APPLY = 0, BACK = 1, NEXT_REVIEW_PAGE = 3;
    private static final int RESOLVE = 4, KEEP_CURRENT = 1, RECORD = 2;
    private static final String OWN = "按键试验", INCOMING = "来自别的整合包";
    private static final String FISHING_ID = "key.forgeautofish.autofish";
    private static final String MISSING = "key.ceqol_smoke.other_pack";

    static void check(Minecraft mc, GuiScreen controls) throws Exception {
        KeyBinding fishing = KeyBinds.autofish;
        KeyBinding jump = mc.gameSettings.keyBindJump;
        KeyBinding sprint = mc.gameSettings.keyBindSprint;
        require(!value(fishing).equals(value(jump)), "Fixture needs distinct fishing and jump bindings");
        require(!value(sprint).equals(setting(Keyboard.KEY_F9, KeyModifier.CONTROL)), "Fixture needs a changed sprint binding");
        Path options = mc.gameDir.toPath().resolve("options.txt");
        Path directory = directory(mc);
        byte[] original = Files.readAllBytes(options);
        Map<KeyBinding, JsonObject> before = new IdentityHashMap<>();
        for (KeyBinding binding : mc.gameSettings.keyBindings) {
            if (binding != null) before.put(binding, value(binding));
        }

        GuiScreen library = openLibrary(mc, controls);
        field(library, "name", GuiTextField.class).setText(OWN);
        click(library, SAVE);
        require(mc.currentScreen == library, "Saving a fresh name left the library");
        Path saved = directory.resolve("profiles/" + OWN + ".json");
        JsonObject local = read(saved);
        JsonObject localBindings = local.getAsJsonObject("bindings");
        require(OWN.equals(local.get("name").getAsString())
                && value(fishing).equals(localBindings.getAsJsonObject(FISHING_ID))
                && value(jump).equals(localBindings.getAsJsonObject(jump.getKeyDescription())),
                "Saved profile missed bindings outside the current controls filter");
        click(mc.currentScreen, ROW);
        click(library, EXPORT);
        JsonObject exported = read(directory.resolve("exports/" + OWN + ".json"));
        require(local.equals(exported), "Export did not preserve the saved profile");
        unchanged(options, original, before);

        JsonObject fromAnotherPack = new JsonParser().parse(exported.toString()).getAsJsonObject();
        fromAnotherPack.addProperty("name", INCOMING);
        JsonObject profileBindings = new JsonObject();
        profileBindings.add(FISHING_ID, setting(jump.getKeyCode(), KeyModifier.NONE));
        profileBindings.add(sprint.getKeyDescription(), setting(Keyboard.KEY_F9, KeyModifier.CONTROL));
        profileBindings.add(jump.getKeyDescription(), value(jump));
        profileBindings.add(MISSING, setting(Keyboard.KEY_F10, KeyModifier.NONE));
        fromAnotherPack.add("bindings", profileBindings);
        Path importFile = directory.resolve("imports/foreign-pack.json");
        Files.createDirectories(importFile.getParent());
        Files.write(importFile, fromAnotherPack.toString().getBytes(StandardCharsets.UTF_8));
        click(library, IMPORT_TAB);
        click(library, ROW);
        click(library, IMPORT);
        require(mc.currentScreen == library, "Import should return to the library");
        require(fromAnotherPack.equals(read(directory.resolve("profiles/" + INCOMING + ".json"))),
                "Import discarded the missing function or changed a key");
        unchanged(options, original, before);

        click(library, PREVIEW);
        GuiScreen preview = mc.currentScreen;
        require(preview.getClass().getSimpleName().equals("SettingsChangesScreen"), "Missing application preview");
        List<String> lines = textLines(preview);
        String change = I18n.format(fishing.getKeyDescription());
        String conflict = I18n.format(jump.getKeyDescription());
        require(lines.stream().anyMatch(line -> line.contains(change) && line.contains(conflict)),
                "Preview omitted the new conflict with unchanged Jump: " + lines);
        require(lines.contains(changeLine(fishing, jump.getKeyCode(), KeyModifier.NONE))
                && lines.contains(changeLine(sprint, Keyboard.KEY_F9, KeyModifier.CONTROL))
                && !lines.contains(changeLine(jump, jump.getKeyCode(), jump.getKeyModifier())),
                "Preview omitted before/after values or included an unchanged binding: " + lines);
        require(lines.stream().anyMatch(line -> line.contains(MISSING)), "Preview omitted missing binding: " + lines);
        unchanged(options, original, before);
        TooltipSmoke.GuiDrive.capture("key-profiles-preview");
        int previewWidth = preview.width, previewHeight = preview.height;
        preview.setWorldAndResolution(mc, 208, 130);
        requireFits(preview);
        click(preview, NEXT_REVIEW_PAGE);
        require((Integer) TooltipSmoke.HudChecks.field(preview, "page") == 1, "Narrow preview could not advance");
        preview.setWorldAndResolution(mc, previewWidth, previewHeight);
        click(preview, BACK);
        require(mc.currentScreen == library, "Cancel did not return to the selected profile");
        unchanged(options, original, before);

        if (Boolean.getBoolean("smoke.expectKeyProfileResolution")) {
            click(library, PREVIEW);
            click(mc.currentScreen, RESOLVE);
            GuiScreen resolver = mc.currentScreen;
            require(resolver.getClass().getSimpleName().equals("BindingProfileConflictsScreen"), "Conflict editor did not open");
            requireFits(resolver);
            TooltipSmoke.GuiDrive.capture("key-profile-resolve-conflicts");
            click(resolver, KEEP_CURRENT);
            require(!textLines(mc.currentScreen).contains(changeLine(fishing, jump.getKeyCode(), KeyModifier.NONE)),
                    "Keeping the current key did not remove the pending overwrite");
            unchanged(options, original, before);
            click(mc.currentScreen, BACK);

            click(library, PREVIEW);
            click(mc.currentScreen, RESOLVE);
            resolver = mc.currentScreen;
            click(resolver, RECORD);
            TooltipSmoke.HudChecks.input(resolver, "keyTyped", "func_73869_a",
                    new Class[]{char.class, int.class}, '\0', Keyboard.KEY_ESCAPE);
            require(mc.currentScreen == resolver, "Cancelling capture left the resolver");
            int code = unusedKey(mc);
            click(resolver, RECORD);
            TooltipSmoke.HudChecks.input(resolver, "keyTyped", "func_73869_a",
                    new Class[]{char.class, int.class}, '\0', code);
            require(textLines(mc.currentScreen).contains(changeLine(fishing, code, KeyModifier.NONE)),
                    "Picking a key did not rebuild the preview");
            require(textLines(mc.currentScreen).stream().noneMatch(line -> line.contains(change) && line.contains(conflict)),
                    "The resolved conflict was still reported");
            unchanged(options, original, before);
            click(mc.currentScreen, APPLY);
            require(fishing.getKeyCode() == code && saved(options, fishing), "Apply ignored the edited draft");
            require(fromAnotherPack.equals(read(directory.resolve("profiles/" + INCOMING + ".json"))),
                    "Editing the draft replaced the stored profile");
            click(library, DONE);
            click(controls, UNDO);
            requireBindings(before);
            click(controls, LIBRARY);
            library = mc.currentScreen;
            select(library, INCOMING);
            System.out.println("SMOKE_KEY_PROFILE_RESOLUTION_PASS keep=true capture=true cancel=true rescan=true draftOnly=true applied=true undo=true");
        }

        click(library, PREVIEW);
        click(mc.currentScreen, APPLY);
        require(mc.currentScreen == library, "Apply did not return to the key profile library");
        requireApplied(fishing, sprint, profileBindings);
        require(saved(options, fishing) && saved(options, sprint) && !Arrays.equals(original, Files.readAllBytes(options)),
                "Applied bindings were not saved");
        for (Map.Entry<KeyBinding, JsonObject> entry : before.entrySet()) {
            if (entry.getKey() != fishing && entry.getKey() != sprint) {
                require(entry.getValue().equals(value(entry.getKey())), "Apply changed a key outside the profile");
            }
        }
        require(Files.readAllLines(options, StandardCharsets.UTF_8).stream().noneMatch(line -> line.startsWith("key_" + MISSING + ":")),
                "Missing binding was written to options");
        click(library, DONE);
        require(mc.currentScreen == controls, "Library did not return to controls");
        click(controls, UNDO);
        requireBindings(before);
        require(saved(options, fishing) && saved(options, sprint), "Undo did not restore both bindings in options");

        click(controls, LIBRARY);
        library = mc.currentScreen;
        select(library, INCOMING);
        applySelection(mc, library);
        requireApplied(fishing, sprint, profileBindings);
        select(library, OWN);
        applySelection(mc, library);
        requireBindings(before);
        select(library, INCOMING);
        applySelection(mc, library);
        requireApplied(fishing, sprint, profileBindings);
        System.out.println("SMOKE_KEY_PROFILES_PASS save=true export=true import=true preview=true missing=true "
                + "conflict=true cancel=true apply=true undo=true switch=true untouched=true smallGui=true");
    }

    static void checkRestart(Minecraft mc) throws Exception {
        Path profiles = directory(mc).resolve("profiles");
        JsonObject local = read(profiles.resolve(OWN + ".json")).getAsJsonObject("bindings");
        JsonObject imported = read(profiles.resolve(INCOMING + ".json")).getAsJsonObject("bindings");
        KeyBinding fishing = KeyBinds.autofish;
        KeyBinding sprint = mc.gameSettings.keyBindSprint;
        require(local.has(FISHING_ID) && local.has(sprint.getKeyDescription()) && imported.has(MISSING),
                "Backup or cross-pack entry disappeared on restart");
        requireApplied(fishing, sprint, imported);
        require(!value(fishing).equals(local.get(FISHING_ID)), "Restart reverted to the backed-up profile");
        System.out.println("SMOKE_KEY_PROFILES_RESTART_PASS library=true applied=true missingPreserved=true");
    }

    private static String changeLine(KeyBinding binding, int nextCode, KeyModifier nextModifier) {
        return I18n.format("visualcontrols.profiles.review.change", I18n.format(binding.getKeyDescription()),
                binding.getKeyModifier().getLocalizedComboName(binding.getKeyCode()),
                nextModifier.getLocalizedComboName(nextCode));
    }

    private static int unusedKey(Minecraft mc) {
        for (int code = 2; code <= 255; code++) {
            if (Keyboard.getKeyName(code) == null || KeyModifier.isKeyCodeModifier(code)) continue;
            final int next = code;
            if (Arrays.stream(mc.gameSettings.keyBindings).noneMatch(key -> key.getKeyCode() == next)) return code;
        }
        throw new AssertionError("No unused key in the keyboard fixture");
    }

    private static void requireApplied(KeyBinding fishing, KeyBinding sprint, JsonObject expected) {
        require(value(fishing).equals(expected.get(FISHING_ID))
                && value(sprint).equals(expected.get(sprint.getKeyDescription())),
                "Applied profile did not match both keys and the modifier");
    }

    private static Path directory(Minecraft mc) {
        return mc.gameDir.toPath().resolve("config/ceqol/key-profiles");
    }

    private static void applySelection(Minecraft mc, GuiScreen library) throws Exception {
        click(library, PREVIEW);
        require(mc.currentScreen != library, "Switching profile omitted the preview");
        click(mc.currentScreen, APPLY);
        require(mc.currentScreen == library, "Switching profile did not return to the library");
    }

    private static void select(GuiScreen library, String name) throws Exception {
        for (GuiButton button : TooltipSmoke.GuiDrive.buttons(library)) {
            if (button.id >= ROW && button.displayString.equals(name)) {
                click(library, button.id);
                return;
            }
        }
        throw new AssertionError("Missing profile in library: " + name);
    }

    private static GuiScreen openLibrary(Minecraft mc, GuiScreen controls) throws Exception {
        int width = controls.width, height = controls.height;
        try {
            controls.setWorldAndResolution(mc, 208, 210);
            requireFits(controls);
            click(controls, LIBRARY);
        } finally {
            controls.setWorldAndResolution(mc, width, height);
        }
        GuiScreen library = mc.currentScreen;
        require(library.getClass().getSimpleName().equals("BindingProfilesScreen"), "Key profile library did not open");
        width = library.width;
        height = library.height;
        try {
            library.setWorldAndResolution(mc, 208, 210);
            requireFits(library);
        } finally {
            library.setWorldAndResolution(mc, width, height);
        }
        return library;
    }

    private static List<String> textLines(GuiScreen preview) throws Exception {
        List<String> result = new ArrayList<>();
        for (Object line : field(preview, "content", List.class)) {
            result.add(field(line, "text", String.class));
        }
        return result;
    }

    private static void requireFits(GuiScreen screen) throws Exception {
        List<GuiButton> buttons = TooltipSmoke.GuiDrive.buttons(screen);
        for (GuiButton button : buttons) {
            if (!button.visible) continue;
            require(button.x >= 0 && button.y >= 0 && button.x + button.width <= screen.width
                    && button.y + button.height <= screen.height, "Button outside narrow screen: " + button.id);
            for (GuiButton other : buttons) {
                if (other.id <= button.id || !other.visible) continue;
                require(button.x >= other.x + other.width || other.x >= button.x + button.width
                        || button.y >= other.y + other.height || other.y >= button.y + button.height,
                        "Buttons overlap in narrow screen: " + button.id + "/" + other.id);
            }
        }
    }

    private static <T> T field(Object target, String name, Class<T> type) throws Exception {
        return type.cast(TooltipSmoke.HudChecks.field(target, name));
    }

    private static JsonObject read(Path file) throws Exception {
        require(Files.isRegularFile(file), "Missing profile file: " + file);
        return new JsonParser().parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static JsonObject value(KeyBinding binding) {
        return setting(binding.getKeyCode(), binding.getKeyModifier());
    }

    private static JsonObject setting(int code, KeyModifier modifier) {
        JsonObject result = new JsonObject();
        result.addProperty("code", code);
        result.addProperty("modifier", modifier.name());
        return result;
    }

    private static void unchanged(Path options, byte[] original, Map<KeyBinding, JsonObject> before) throws Exception {
        requireBindings(before);
        require(Arrays.equals(original, Files.readAllBytes(options)), "Preview or library changed options");
    }

    private static void requireBindings(Map<KeyBinding, JsonObject> before) {
        for (Map.Entry<KeyBinding, JsonObject> entry : before.entrySet()) {
            require(entry.getValue().equals(value(entry.getKey())),
                    "Changed binding " + entry.getKey().getKeyDescription());
        }
    }

    private static boolean saved(Path options, KeyBinding binding) throws Exception {
        String line = "key_" + binding.getKeyDescription() + ":" + binding.getKeyCode();
        if (binding.getKeyModifier() != KeyModifier.NONE) line += ":" + binding.getKeyModifier();
        return Files.readAllLines(options, StandardCharsets.UTF_8).contains(line);
    }

    private static void click(GuiScreen screen, int id) throws Exception {
        for (GuiButton button : TooltipSmoke.GuiDrive.buttons(screen)) {
            if (button.id == id && button.enabled && button.visible) {
                KeyChangeSmoke.clickAt(screen, button.x + button.width / 2, button.y + button.height / 2);
                return;
            }
        }
        throw new AssertionError("Expected an enabled button " + id + " in " + screen.getClass().getSimpleName());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
