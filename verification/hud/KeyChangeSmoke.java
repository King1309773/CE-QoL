package smoke;

import com.northwestwind.forgeautofish.keybind.KeyBinds;
import dev.rlcraftceaddons.visualcontrols.layout.ControlsLayout;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.input.Keyboard;

/** Drives the prefiltered AutoFish row and checks the actual options file in the isolated game. */
final class KeyChangeSmoke {
    static void check(Minecraft mc, GuiScreen screen) throws Exception {
        KeyBinding target = KeyBinds.autofish;
        KeyBinding jump = mc.gameSettings.keyBindJump;
        ControlsLayout layout = (ControlsLayout) TooltipSmoke.HudChecks.field(screen, "layout");
        Path options = mc.gameDir.toPath().resolve("options.txt");
        int oldCode = target.getKeyCode(), candidate = jump.getKeyCode();
        KeyModifier oldModifier = target.getKeyModifier();
        byte[] original = Files.readAllBytes(options);
        clickAt(screen, layout.bindingX + 5, layout.listY + 5);
        key(screen, candidate);
        GuiScreen preview = mc.currentScreen;
        require(preview != screen && preview.getClass().getSimpleName().equals("BindingConflictScreen"), "No conflict preview");
        List<?> affected = (List<?>) TooltipSmoke.HudChecks.field(preview, "conflicts");
        require(affected.contains(jump), "Filtered-out Jump binding missing from conflict preview");
        List<?> lines = (List<?>) TooltipSmoke.HudChecks.field(preview, "lines");
        require(lines.toString().contains(I18n.format(jump.getKeyDescription())), "Jump label missing");
        require(target.getKeyCode() == oldCode && Arrays.equals(original, Files.readAllBytes(options)), "Preview changed the binding");
        TooltipSmoke.GuiDrive.capture("binding-conflict-preview");
        click(preview, 0);
        require(mc.currentScreen == screen, "Retry failed to return to editor");
        key(screen, Keyboard.KEY_ESCAPE);
        require(mc.currentScreen == screen && target.getKeyCode() == oldCode
                && Arrays.equals(original, Files.readAllBytes(options)), "Retry or Escape saved the edit");

        clickAt(screen, layout.bindingX + 5, layout.listY + 5);
        key(screen, candidate);
        click(mc.currentScreen, 1);
        require(mc.currentScreen == screen && target.getKeyCode() == candidate, "Confirm did not apply");
        require(saved(options, target), "Confirmed binding missing from options");
        click(screen, 6);
        require(target.getKeyCode() == oldCode && target.getKeyModifier() == oldModifier && saved(options, target),
                "Undo did not restore saved binding");

        clickAt(screen, layout.clearX + 4, layout.listY + 5);
        require(target.getKeyCode() == 0, "Clear failed");
        target.setKeyModifierAndCode(KeyModifier.SHIFT, candidate);
        KeyBinding.resetKeyBindingArrayAndHash();
        mc.gameSettings.saveOptions();
        byte[] external = Files.readAllBytes(options);
        click(screen, 6);
        require(target.getKeyCode() == candidate && target.getKeyModifier() == KeyModifier.SHIFT
                && Arrays.equals(external, Files.readAllBytes(options)), "Undo overwrote later edit");
        target.setKeyModifierAndCode(oldModifier, oldCode);
        KeyBinding.resetKeyBindingArrayAndHash();
        mc.gameSettings.saveOptions();
        System.out.println("SMOKE_KEY_CHANGE_PASS preview=true filteredConflict=true retry=true confirm=true undo=true externalEditPreserved=true");
    }

    private static boolean saved(Path options, KeyBinding binding) throws Exception {
        String line = "key_" + binding.getKeyDescription() + ":" + binding.getKeyCode();
        if (binding.getKeyModifier() != KeyModifier.NONE) line += ":" + binding.getKeyModifier();
        return Files.readAllLines(options, StandardCharsets.UTF_8).contains(line);
    }

    private static void key(GuiScreen screen, int code) throws Exception {
        TooltipSmoke.HudChecks.input(screen, "keyTyped", "func_73869_a", new Class[]{char.class, int.class}, '\0', code);
    }

    private static void click(GuiScreen screen, int id) throws Exception {
        for (GuiButton button : TooltipSmoke.GuiDrive.buttons(screen)) if (button.id == id && button.enabled && button.visible) {
            clickAt(screen, button.x + button.width / 2, button.y + button.height / 2);
            return;
        }
        throw new AssertionError("Expected enabled button " + id);
    }

    static void clickAt(GuiScreen screen, int x, int y) throws Exception {
        Method click;
        try { click = GuiScreen.class.getDeclaredMethod("mouseClicked", int.class, int.class, int.class); }
        catch (NoSuchMethodException missing) {
            click = GuiScreen.class.getDeclaredMethod("func_73864_a", int.class, int.class, int.class);
        }
        click.setAccessible(true);
        click.invoke(screen, x, y, 0);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
