package smoke;

import dev.rlcraftceaddons.ceqol.compat.drops.MobDropFavoritesStore;
import dev.rlcraftceaddons.reforgingquality.SavedReforgeTargets;
import dev.rlcraftceaddons.reforgingquality.SavedReforgeTargets.Groups;
import dev.rlcraftceaddons.thirstpreview.ThirstPreviewConfig;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfile;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfileStore;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.fml.common.Loader;

/** Exercises the backup menu, selective restore, and undo in the isolated fixture. */
final class PersonalBackupSmoke {
    static void check(Minecraft mc, GuiScreen home) throws Exception {
        Path config = Loader.instance().getConfigDir().toPath();
        SavedReforgeTargets targets = new SavedReforgeTargets(config.resolve(SavedReforgeTargets.FILE_NAME).toFile());
        Map<String, Groups> originalTargets = targets.library();
        BindingProfileStore profiles = new BindingProfileStore(config);
        Map<String, BindingProfile> originalProfiles = profiles.library();
        MobDropFavoritesStore favorites = new MobDropFavoritesStore(config.resolve(MobDropFavoritesStore.FILE_NAME).toFile());
        List<String> originalFavorites = favorites.portableEntries();
        String red = "lycanitesmobs:dawon 0 1", blue = "lycanitesmobs:dawon 0 2", later = "minecraft:zombie -1 -1";
        String conflictName = "Backup sample keys", addedName = "Backup slot keys";
        String missingKey = "key.ceqol.backup_test_unavailable";
        KeyBinding jump = mc.gameSettings.keyBindJump;
        int oldKey = jump.getKeyCode();
        KeyModifier oldModifier = jump.getKeyModifier();
        boolean tooltip = ThirstPreviewConfig.showTooltip;
        try {
            Map<String, List<String>> sets = new LinkedHashMap<>();
            sets.put("Mining set", Collections.singletonList("quality.legendary.name"));
            sets.put("Archived set", Collections.singletonList("quality.common.name"));
            Map<String, Groups> backedTargets = new LinkedHashMap<>(originalTargets);
            backedTargets.put("tools", new Groups("Mining set", sets, Collections.singleton("Archived set")));
            require(targets.replaceLibrary(originalTargets, backedTargets), "Could not set up the target library");
            Map<String, BindingProfile.Value> savedKeys = new LinkedHashMap<>();
            savedKeys.put(jump.getKeyDescription(), new BindingProfile.Value(43, KeyModifier.NONE));
            savedKeys.put(missingKey, new BindingProfile.Value(17, KeyModifier.CONTROL));
            BindingProfile savedProfile = new BindingProfile(conflictName, savedKeys);
            Map<String, BindingProfile> backedProfiles = new LinkedHashMap<>(originalProfiles);
            backedProfiles.put(conflictName, savedProfile);
            backedProfiles.put(addedName, new BindingProfile(addedName, savedKeys));
            List<String> backedFavorites = new ArrayList<>(originalFavorites);
            backedFavorites.add(red);
            backedFavorites.add(blue);
            require(profiles.replaceLibrary(originalProfiles, backedProfiles), "Could not set up saved key schemes");
            require(favorites.replacePortableEntries(originalFavorites, backedFavorites), "Could not set up favorite variants");
            TooltipSmoke.GuiDrive.openBySearch(home, 15);
            GuiScreen library = mc.currentScreen;
            require(library.getClass().getSimpleName().equals("PersonalBackupScreen"), "The backup screen did not open");
            require(find(library, 1).displayString.equals(I18n.format("ceqolbackup.export")), "Export label was not localized");
            if (Boolean.getBoolean("smoke.captureBackupOnboarding")) captureOnboarding(mc, library);
            click(library, 1);
            GuiButton file = find(library, 10);
            Path exported = config.resolve("ceqol/personal-backups").resolve(file.displayString);
            String json = new String(Files.readAllBytes(exported), StandardCharsets.UTF_8);
            require(json.contains("ceqol-personal-backup") && json.contains("key.jump")
                            && json.contains("temperature") && json.contains("quality.legendary.name")
                            && json.contains("Mining set") && json.contains("Archived set")
                            && json.contains(conflictName) && json.contains(addedName) && json.contains(red) && json.contains(blue),
                    "The backup did not capture settings, bindings and the full target library");

            int oldRange=dev.rlcraftceaddons.ceqol.client.tools.ToolSettings.highlightRange();
            com.google.gson.JsonObject document=new com.google.gson.JsonParser().parse(json).getAsJsonObject();
            com.google.gson.JsonObject options=document.getAsJsonObject("options");
            int newRange=oldRange==55?77:55;
            boolean oldRod=dev.rlcraftceaddons.ceqol.config.Feature.FISHING_ROD_ONLY.enabled();
            options.addProperty("containers.range",String.valueOf(newRange));
            options.addProperty("features.fishingRodOnly",String.valueOf(!oldRod));
            options.addProperty("mobs.stars","6");
            options.addProperty("sounds.rules","fixture:test");
            options.addProperty("menu.favorites","QUICK_POINT,BLIGHT");
            Files.write(exported,document.toString().getBytes(StandardCharsets.UTF_8));
            int temporaryKey = oldKey == 68 ? 67 : 68;
            jump.setKeyModifierAndCode(KeyModifier.NONE, temporaryKey);
            KeyBinding.resetKeyBindingArrayAndHash();
            Map<String, Groups> local = new LinkedHashMap<>(originalTargets);
            local.put("tools", new Groups("Mining set",
                    Collections.singletonMap("Mining set", Collections.singletonList("quality.common.name")),
                    Collections.emptySet()));
            require(targets.replaceLibrary(backedTargets, local), "Could not set up the local conflict");
            BindingProfile localProfile = new BindingProfile(conflictName,
                    Collections.singletonMap(jump.getKeyDescription(), new BindingProfile.Value(46, KeyModifier.NONE)));
            Map<String, BindingProfile> localProfiles = new LinkedHashMap<>(originalProfiles);
            localProfiles.put(conflictName, localProfile);
            require(profiles.replaceLibrary(backedProfiles, localProfiles), "Could not set up the local profile conflict");
            require(favorites.replacePortableEntries(backedFavorites, originalFavorites), "Could not clear backed-up favorites");
            ThirstPreviewConfig.showTooltip = !tooltip;
            click(library, 10);
            GuiScreen scope = mc.currentScreen;
            for(int i=10;i<=21;i++)find(scope,i);
            net.minecraft.client.renderer.GlStateManager.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT);
            TooltipSmoke.GuiDrive.capture("backup-groups");
            int width=scope.width,height=scope.height;
            scope.setWorldAndResolution(mc,176,184);
            if(find(scope,21).y+find(scope,21).height>find(scope,1).y)throw new AssertionError("Group overlaps review");
            scope.setWorldAndResolution(mc,width,height);
            click(scope, 1);
            GuiScreen review = mc.currentScreen;
            List<?> content = (List<?>) TooltipSmoke.HudChecks.field(review, "content");
            require(hasLine(content, I18n.format("ceqolbackup.review.conflict_keep", "tools", "Mining set"))
                            && hasLine(content, I18n.format("ceqolbackup.review.profile.keep", conflictName))
                            && hasLine(content, I18n.format("ceqolbackup.review.profile.missing", addedName, missingKey))
                            && hasLine(content, I18n.format("ceqolbackup.review.favorite.missing",
                                    MobDropFavoritesStore.label(blue)))
                            && !hasLine(content, I18n.format("quality.legendary.name")),
                    "The initial preview did not keep the local conflicting target set");
            click(review, 4);
            review = mc.currentScreen;
            content = (List<?>) TooltipSmoke.HudChecks.field(review, "content");
            require(hasLine(content, I18n.format("ceqol.presets.field.hydration.showTooltip"))
                            && hasLine(content, I18n.format("key.jump"))
                            && hasLine(content, I18n.format("quality.legendary.name"))
                            && hasLine(content, I18n.format("ceqolbackup.review.profile.replace", conflictName))
                            && hasLine(content, I18n.format("ceqolbackup.review.conflict_replace", "tools", "Mining set")),
                    "The backup preview did not show all actual differences");
            require(jump.getKeyCode() == temporaryKey && ThirstPreviewConfig.showTooltip != tooltip,
                    "Opening the review unexpectedly changed live settings");
            click(review, 1);
            require(mc.currentScreen == scope, "Cancel lost the scope selection");
            click(scope, 10);
            click(scope, 11);
            click(scope, 12);
            click(scope, 15);
            click(scope, 16);
            click(scope, 1);
            content = (List<?>) TooltipSmoke.HudChecks.field(mc.currentScreen, "content");
            require(!hasLine(content, I18n.format("ceqolbackup.scope.profiles"))
                            && !hasLine(content, I18n.format("ceqolbackup.scope.favorites")),
                    "Unchecked library groups appeared in the restore preview");
            click(mc.currentScreen, 1);
            click(scope, 15);
            click(scope, 16);
            click(scope, 1);
            click(mc.currentScreen, 4);
            review = mc.currentScreen;
            require(!hasLine((List<?>) TooltipSmoke.HudChecks.field(review, "content"),
                    I18n.format("ceqol.presets.field.hydration.showTooltip")), "Unchecked hydration appeared in the preview");
            List<?> optionReview=(List<?>)TooltipSmoke.HudChecks.field(review,"content");
            for(String section:new String[]{"features","tools","mobs","sounds","pins"})
                require(hasLine(optionReview,I18n.format("ceqolbackup.scope."+section)), "Missing group "+section);
            net.minecraft.client.renderer.GlStateManager.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT);
            TooltipSmoke.GuiDrive.capture("personal-backup-review");
            click(review, 0);
            require(dev.rlcraftceaddons.ceqol.client.tools.ToolSettings.highlightRange()==newRange &&
                    dev.rlcraftceaddons.ceqol.config.Feature.FISHING_ROD_ONLY.enabled()!=oldRod,"Runtime settings stale");
            require(mc.currentScreen == library && jump.getKeyCode() == oldKey
                            && jump.getKeyModifier() == oldModifier && ThirstPreviewConfig.showTooltip != tooltip
                            && targets.load("tools").equals(Collections.singletonList("quality.legendary.name"))
                            && backedTargets.equals(targets.library()) && backedProfiles.equals(profiles.library())
                            && backedFavorites.equals(favorites.portableEntries()),
                    "Selective restoration did not restore the full target library and retain unchecked settings");
            click(library, 0);
            require(mc.currentScreen == home, "Back did not return to the config home");

            targets.save("tools", Collections.singletonList("quality.later.name"));
            BindingProfile changed = savedProfile.withBinding(jump.getKeyDescription(),
                    new BindingProfile.Value(49, KeyModifier.NONE));
            profiles.save(changed, true);
            List<String> laterFavorites = new ArrayList<>(backedFavorites);
            laterFavorites.add(later);
            require(favorites.replacePortableEntries(backedFavorites, laterFavorites), "Could not save a later favorite");
            TooltipSmoke.GuiDrive.openBySearch(home, 15);
            library = mc.currentScreen;
            click(library, 6);
            GuiScreen undo = mc.currentScreen;
            content = (List<?>) TooltipSmoke.HudChecks.field(undo, "content");
            require(hasLine(content, I18n.format("key.jump"))
                            && !hasLine(content, I18n.format("quality.later.name")),
                    "Undo did not preview the original key independently of later target changes");
            click(undo, 1);
            require(mc.currentScreen == library && jump.getKeyCode() == oldKey, "Cancel applied the undo");
            click(library, 6);
            TooltipSmoke.GuiDrive.capture("personal-backup-undo");
            click(mc.currentScreen, 0);
            require(mc.currentScreen == library && jump.getKeyCode() == temporaryKey
                            && targets.load("tools").equals(Collections.singletonList("quality.later.name"))
                            && !targets.library().get("tools").entries.containsKey("Archived set")
                            && !profiles.names().contains(addedName)
                            && profiles.load(conflictName).bindings().size() == 1
                            && profiles.load(conflictName).bindings().get(jump.getKeyDescription()).keyCode() == 49
                            && favorites.portableEntries().contains(later)
                            && !favorites.portableEntries().contains(red) && !favorites.portableEntries().contains(blue),
                    "Undo did not restore the key and preserve the later target change");
            for (GuiButton button : TooltipSmoke.GuiDrive.buttons(library)) {
                require(button.id != 6 || !button.enabled, "The backup undo could be applied twice");
            }
            click(library, 0);
            require(dev.rlcraftceaddons.ceqol.client.tools.ToolSettings.highlightRange()==oldRange &&
                    dev.rlcraftceaddons.ceqol.config.Feature.FISHING_ROD_ONLY.enabled()==oldRod,"Undo did not refresh runtime settings");
            System.out.println("SMOKE_PERSONAL_BACKUP_PASS export=true scope=true preview=true cancel=true selective=true "
                    + "undo=true fullTargets=true archive=true conflictPreview=true profiles=true favorites=true missing=true");
        } finally {
            jump.setKeyModifierAndCode(oldModifier, oldKey);
            KeyBinding.resetKeyBindingArrayAndHash();
            mc.gameSettings.saveOptions();
            ThirstPreviewConfig.showTooltip = tooltip;
            require(targets.replaceLibrary(targets.library(), originalTargets), "Could not restore the fixture's original targets");
            require(profiles.replaceLibrary(profiles.library(), originalProfiles), "Could not restore the fixture's original profiles");
            require(favorites.replacePortableEntries(favorites.portableEntries(), originalFavorites),
                    "Could not restore the fixture's original favorites");
        }
    }

    private static void captureOnboarding(Minecraft mc, GuiScreen library) throws Exception {
        TooltipSmoke.GuiDrive.capture("personal-backup-home");
        click(library, 8);
        GuiScreen guide = mc.currentScreen;
        List<?> contents = (List<?>) TooltipSmoke.HudChecks.field(guide, "content");
        require(hasLine(contents, I18n.format("ceqolbackup.guide.copy"))
                && hasLine(contents, I18n.format("ceqolbackup.guide.restore")), "Personal move instructions are missing");
        TooltipSmoke.GuiDrive.capture("personal-backup-guide");
        click(guide, 1);
        require(mc.currentScreen == library, "Returning from the personal guide lost the library");
        click(library, 7);
        GuiScreen helpers = mc.currentScreen;
        TooltipSmoke.GuiDrive.capture("helper-settings-home");
        click(helpers, 7);
        guide = mc.currentScreen;
        contents = (List<?>) TooltipSmoke.HudChecks.field(guide, "content");
        require(hasLine(contents, I18n.format("ceqol.shared.guide.mods"))
                && hasLine(contents, I18n.format("ceqol.shared.guide.restore_steps")), "Helper mod move instructions are missing");
        TooltipSmoke.GuiDrive.capture("helper-settings-guide");
        click(guide, 1);
        require(mc.currentScreen == helpers, "Returning from the shared guide lost its library");
        click(helpers, 0);
        require(mc.currentScreen == library, "Returning from helper settings lost the personal library");
    }

    private static boolean hasLine(List<?> content, String value) throws Exception {
        for (Object line : content) {
            if (((String) TooltipSmoke.HudChecks.field(line, "text")).contains(value)) return true;
        }
        return false;
    }

    private static GuiButton find(GuiScreen screen, int id) throws Exception {
        for (GuiButton button : TooltipSmoke.GuiDrive.buttons(screen)) {
            if (button.id == id && button.visible && button.enabled) return button;
        }
        throw new AssertionError("Missing backup button " + id + " in " + screen.getClass().getSimpleName());
    }

    private static void click(GuiScreen screen, int id) throws Exception {
        GuiButton button = find(screen, id);
        KeyChangeSmoke.clickAt(screen, button.x + button.width / 2, button.y + button.height / 2);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
