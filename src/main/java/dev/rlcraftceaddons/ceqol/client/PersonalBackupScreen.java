package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.CEQoL;
import dev.rlcraftceaddons.ceqol.client.SettingsChangesScreen.Line;
import dev.rlcraftceaddons.ceqol.compat.drops.MobDropFavoritesStore;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.ApplyPreview;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.FavoriteChange;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.Group;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.ProfileChange;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.Snapshot;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.StaleBackupException;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.TargetChange;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.TargetConflict;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.UndoPreview;
import dev.rlcraftceaddons.reforgingquality.SavedReforgeTargets;
import dev.rlcraftceaddons.visualcontrols.binding.BindingEditor;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfilePlan;
import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

/** Exports the current preferences and reviews selected groups of a portable snapshot. */
final class PersonalBackupScreen extends GuiScreen {
    private static final Logger LOG = LogManager.getLogger(PersonalBackupScreen.class);
    private static final int BACK = 0, EXPORT = 1, FOLDER = 2, REFRESH = 3, PREVIOUS = 4, NEXT = 5, UNDO = 6,
            HELPERS = 7, GUIDE = 8, FILE = 10;
    private static final int TEXT = 0xF0F0F0, MUTED = 0xCCCCCC, EMPHASIS = 0xF5D381;
    private static final int HELPERS_TOP = 24, NOTES_TOP = 48, ROW = 22;
    private final GuiScreen parent;
    private PersonalBackupService service;
    private List<Path> backups = Collections.emptyList();
    private int page, pages, rows, contentWidth, lineHeight, listHeaderY, listTop;
    private boolean wide;
    private String message = "";
    private boolean small;
    private boolean canUndo;

    PersonalBackupScreen(GuiScreen parent) { this.parent = parent; }

    @Override public void initGui() {
        if (service == null) {
            Path config = Loader.instance().getConfigDir().toPath();
            BindingEditor keys = new BindingEditor(() -> mc.gameSettings.keyBindings, () -> mc.gameSettings.saveOptions(),
                    mc.gameDir.toPath().resolve("options.txt"));
            service = new PersonalBackupService(config, CEQoL.presets(), keys,
                    new SavedReforgeTargets(config.resolve(SavedReforgeTargets.FILE_NAME).toFile()));
        }
        reloadFiles();
    }

    private static String tr(String key, Object... arguments) {
        return I18n.format("ceqolbackup." + key, arguments);
    }

    private void reloadFiles() {
        try {
            backups = service.backups();
            Collections.reverse(backups);
        } catch (IOException | RuntimeException failure) {
            backups = Collections.emptyList();
            report("read_error", failure);
        }
        try {
            canUndo = service.hasUndo();
        } catch (IOException | RuntimeException failure) {
            canUndo = false;
            report("undo.read_error", failure);
        }
        rebuild();
    }

    private void rebuild() {
        buttonList.clear();
        contentWidth = Math.max(1, Math.min(396, width - 24));
        int left = (width - contentWidth) / 2, footer = Math.max(0, height - 24);
        small = width < 170 || height < 168;
        if (small) {
            addButton(new ConfigButton(BACK, left, footer, contentWidth, 20, I18n.format("gui.back")));
            return;
        }
        lineHeight = fontRenderer.FONT_HEIGHT + 2;
        wide = contentWidth >= 280;
        int half = (contentWidth - 6) / 2;
        int right = left + contentWidth - half;
        int actionsY = wide ? NOTES_TOP + lineHeight + 6 : HELPERS_TOP + 46;
        addButton(new ConfigButton(EXPORT, left, HELPERS_TOP, wide ? half : contentWidth, 20, tr("export")).primary());
        addButton(new ConfigButton(HELPERS, wide ? right : left, wide ? HELPERS_TOP : HELPERS_TOP + 23,
                wide ? half : contentWidth, 20, I18n.format("ceqol.shared.title")));
        addButton(new ConfigButton(FOLDER, left, actionsY, half, 20, tr("folder")));
        addButton(new ConfigButton(GUIDE, right, actionsY, half, 20, tr("guide.button")));
        listHeaderY = actionsY + 28;
        listTop = listHeaderY + 14;

        int buttonWidth = (contentWidth - 8) / 3;
        addButton(new ConfigButton(REFRESH, left, footer, buttonWidth, 20, tr("refresh")));
        addButton(new ConfigButton(UNDO, left + buttonWidth + 4, footer, buttonWidth, 20, tr("undo.button")))
                .enabled = canUndo;
        addButton(new ConfigButton(BACK, left + contentWidth - buttonWidth, footer, buttonWidth, 20, I18n.format("gui.back")));
        rows = Math.max(1, (footer - listTop) / ROW);
        pages = Math.max(1, (backups.size() + rows - 1) / rows);
        page = Math.min(page, pages - 1);
        if (pages > 1) {
            addButton(new ConfigButton(PREVIOUS, left, listHeaderY - 3, 20, 13, "<")).enabled = page > 0;
            addButton(new ConfigButton(NEXT, left + contentWidth - 20, listHeaderY - 3, 20, 13, ">")).enabled = page < pages - 1;
        }
        for (int row = 0; row < rows && page * rows + row < backups.size(); row++) {
            int index = page * rows + row;
            addButton(new ConfigButton(FILE + index, left, listTop + row * ROW, contentWidth, 20,
                    backups.get(index).getFileName().toString()));
        }
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (!button.enabled) return;
        switch (button.id) {
            case BACK: mc.displayGuiScreen(parent); break;
            case EXPORT: exportCurrent(); break;
            case FOLDER: openFolder(); break;
            case REFRESH: message = ""; reloadFiles(); break;
            case UNDO: reviewUndo(); break;
            case HELPERS: mc.displayGuiScreen(new SharedSettingsScreen(this)); break;
            case GUIDE: openGuide(); break;
            case PREVIOUS: page--; rebuild(); break;
            case NEXT: page++; rebuild(); break;
            default:
                try {
                    Snapshot snapshot = service.read(backups.get(button.id - FILE));
                    mc.displayGuiScreen(new RestoreScopeScreen(snapshot));
                } catch (IOException | RuntimeException failure) {
                    report("read_error", failure);
                }
                break;
        }
    }

    private List<String> wrap(String text) {
        return fontRenderer.listFormattedStringToWidth(text, contentWidth);
    }

    private void openGuide() {
        List<Line> lines = new ArrayList<>();
        lines.add(new Line(tr("guide.contents"), TEXT));
        lines.add(new Line(tr("guide.export"), TEXT));
        lines.add(new Line(tr("guide.copy"), TEXT));
        lines.add(new Line(tr("guide.restore"), TEXT));
        mc.displayGuiScreen(SettingsChangesScreen.guide(this, lines, tr("guide.title")));
    }

    private void reviewUndo() {
        try {
            UndoPreview plan = service.previewUndo();
            if (plan == null) {
                message = tr("undo.missing");
                reloadFiles();
                return;
            }
            List<Line> lines = reviewLines(plan.changes);
            int count = plan.changes.changeCount();
            String summary = plan.skippedCount == 0 ? tr("review.count", count)
                    : tr("undo.summary", count, plan.skippedCount);
            mc.displayGuiScreen(new SettingsChangesScreen(this, lines, tr("undo.title"), summary,
                    tr("undo.apply"), I18n.format("gui.back"), tr("undo.empty"), count == 0 ? null : () -> undo(plan)));
        } catch (IOException | RuntimeException failure) {
            report("undo.read_error", failure);
        }
    }

    private void undo(UndoPreview preview) {
        try {
            service.undo(preview);
            message = tr("undo.applied");
        } catch (IOException | RuntimeException failure) {
            report(failure instanceof StaleBackupException && failure.getSuppressed().length == 0
                    ? "stale" : "undo.apply_error", failure);
        }
        mc.displayGuiScreen(this);
    }

    private void exportCurrent() {
        try {
            Path exported = service.exportCurrent();
            message = tr("exported", exported.getFileName());
            page = 0;
            reloadFiles();
        } catch (IOException | RuntimeException failure) {
            report("write_error", failure);
        }
    }

    private void openFolder() {
        try {
            Path directory = service.directory();
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                message = tr("folder_path", directory);
                return;
            }
            Desktop.getDesktop().open(directory.toFile());
        } catch (IOException | RuntimeException failure) {
            report("folder_error", failure);
        }
    }

    private void report(String key, Exception failure) {
        LOG.warn("Personal backup operation failed", failure);
        message = tr(key);
    }

    @Override protected void keyTyped(char character, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else super.keyTyped(character, key);
    }

    @Override public void drawScreen(int x, int y, float ticks) {
        drawDefaultBackground();
        if (height >= 40) center(tr("home_title"), 10, TEXT);
        if (small) {
            if (height >= 80) center(I18n.format("ceqol.config.window_small"), 32, MUTED);
        } else {
            int left = (width - contentWidth) / 2;
            if (wide) {
                int half = (contentWidth - 6) / 2;
                drawCenteredString(fontRenderer, ConfigButton.fit(fontRenderer, tr("description.short"), half),
                        left + half / 2, NOTES_TOP, MUTED);
                drawCenteredString(fontRenderer, ConfigButton.fit(fontRenderer, tr("helpers.short"), half),
                        left + contentWidth - half / 2, NOTES_TOP, MUTED);
            }
            drawRect(left, listHeaderY - 5, left + contentWidth, listHeaderY - 4, 0xAA808080);
            drawRect(left, listTop - 1, left + contentWidth, height - 28, 0x55000000);
            String header = listHeader();
            drawCenteredString(fontRenderer, ConfigButton.fit(fontRenderer, header, listHeaderWidth()),
                    width / 2, listHeaderY, message.isEmpty() ? MUTED : EMPHASIS);
        }
        super.drawScreen(x, y, ticks);
        for (GuiButton button : buttonList) {
            if (button.isMouseOver() && (button.id == HELPERS || button.id == EXPORT)) {
                drawHoveringText(wrap(tr(button.id == HELPERS ? "helpers.note" : "description")), x, y);
                return;
            }
            if (button.isMouseOver() && fontRenderer.getStringWidth(button.displayString) > button.width - 8) {
                drawHoveringText(Collections.singletonList(button.displayString), x, y);
                return;
            }
        }
        if (!small && y >= listHeaderY - 1 && y < listHeaderY + lineHeight) {
            String header = listHeader();
            if (fontRenderer.getStringWidth(header) > listHeaderWidth()) drawHoveringText(wrap(header), x, y);
        }
    }

    private String listHeader() {
        if (!message.isEmpty()) return message;
        if (backups.isEmpty()) return tr("empty");
        return pages > 1 ? tr("files.page", page + 1, pages) : tr("hint");
    }

    private int listHeaderWidth() {
        return pages > 1 ? contentWidth - 48 : contentWidth;
    }

    private void center(String text, int y, int color) {
        drawCenteredString(fontRenderer, ConfigButton.fit(fontRenderer, text, contentWidth), width / 2, y, color);
    }

    private final class RestoreScopeScreen extends GuiScreen {
        private static final int REVIEW = 1, FIRST_GROUP = 10;
        private final Snapshot snapshot;
        private final EnumSet<Group> selected;
        private GuiButton review;
        private int panelWidth;
        private boolean compact;
        private String feedback = "";

        RestoreScopeScreen(Snapshot snapshot) {
            this.snapshot = snapshot;
            this.selected = snapshot.groups();
        }

        @Override public void initGui() {
            buttonList.clear();
            panelWidth = Math.max(1, Math.min(316, width - 24));
            int left = (width - panelWidth) / 2, footer = Math.max(0, height - 24);
            compact = width < 170 || height < 184;
            review = null;
            if (compact) {
                addButton(new ConfigButton(BACK, left, footer, panelWidth, 20, I18n.format("gui.back")));
                return;
            }
            int half = (panelWidth - 6) / 2;
            review = addButton(new ConfigButton(REVIEW, left, footer, half, 20, tr("review")).primary());
            review.enabled = !selected.isEmpty();
            addButton(new ConfigButton(BACK, left + panelWidth - half, footer, half, 20, I18n.format("gui.back")));
            EnumSet<Group> groups = snapshot.groups();
            int columns = groups.size() > 5 ? 2 : 1;
            int columnWidth = columns == 2 ? half : panelWidth;
            int index = 0;
            for (Group group : groups) {
                int x = left + index % columns * (columnWidth + 6);
                int y = 40 + index / columns * Math.min(20,(height-65)/((groups.size()+columns-1)/columns));
                ConfigButton button = addButton(new ConfigButton(FIRST_GROUP + group.ordinal(),
                        x, y, columnWidth, 18, ""));
                setGroupLabel(button, group);
                index++;
            }
        }

        private void setGroupLabel(ConfigButton button, Group group) {
            boolean enabled = selected.contains(group);
            button.displayString = tr("scope.option", tr("scope." + group.key()),
                    I18n.format(enabled ? "options.on" : "options.off"));
            button.toggle(enabled);
        }

        @Override protected void actionPerformed(GuiButton button) {
            if (!button.enabled) return;
            if (button.id == BACK) {
                mc.displayGuiScreen(PersonalBackupScreen.this);
            } else if (button.id == REVIEW) {
                review(false);
            } else {
                Group group = Group.values()[button.id - FIRST_GROUP];
                if (!selected.remove(group)) selected.add(group);
                setGroupLabel((ConfigButton) button, group);
                review.enabled = !selected.isEmpty();
            }
        }

        @Override protected void keyTyped(char character, int key) throws IOException {
            if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(PersonalBackupScreen.this);
            else super.keyTyped(character, key);
        }

        @Override public void drawScreen(int x, int y, float ticks) {
            drawDefaultBackground();
            if (height >= 40) line(tr("scope"), 10, TEXT);
            if (compact) {
                if (height >= 80) line(I18n.format("ceqol.config.window_small"), 32, MUTED);
            } else {
                line(snapshot.name, 27, MUTED);
                if(!feedback.isEmpty()) line(feedback, height - 39, EMPHASIS);
            }
            super.drawScreen(x, y, ticks);
            for (GuiButton button : buttonList) {
                if (button.isMouseOver() && fontRenderer.getStringWidth(button.displayString) > button.width - 26) {
                    drawHoveringText(Collections.singletonList(button.displayString), x, y);
                    return;
                }
            }
        }

        private void line(String text, int y, int color) {
            drawCenteredString(fontRenderer, ConfigButton.fit(fontRenderer, text, panelWidth), width / 2, y, color);
        }

        private void review(boolean replaceConflicts) {
            try {
                ApplyPreview plan = service.preview(snapshot, selected, replaceConflicts);
                feedback = "";
                boolean conflicts = !plan.targetConflicts.isEmpty() || !plan.profileConflicts.isEmpty();
                mc.displayGuiScreen(new SettingsChangesScreen(this, reviewLines(plan),
                        tr("review.title"), tr("review.count", plan.changeCount()), tr("apply"), I18n.format("gui.back"),
                        tr("review.empty"), plan.changeCount() == 0 ? null : () -> apply(plan),
                        tr(replaceConflicts ? "review.keep" : "review.replace"),
                        conflicts ? () -> review(!replaceConflicts) : null));
            } catch (IOException | RuntimeException failure) {
                LOG.warn("Could not prepare backup preview", failure);
                feedback = tr("read_error");
            }
        }

        private void apply(ApplyPreview preview) {
            try {
                service.apply(preview);
                message = tr("applied");
                mc.displayGuiScreen(PersonalBackupScreen.this);
            } catch (IOException | RuntimeException failure) {
                LOG.warn("Could not restore personal backup", failure);
                feedback = failure instanceof StaleBackupException && failure.getSuppressed().length == 0
                        ? tr("stale") : tr("apply_error");
                mc.displayGuiScreen(this);
            }
        }
    }

    private static String optionName(String key) {
        if(key.startsWith("itemlock."))return I18n.format("ceqol.tools.lock."+key.substring(9));
        if(key.startsWith("features."))return I18n.format("ceqol."+key);
        if(I18n.hasKey("ceqolbackup.option."+key))return tr("option."+key);
        String tool=key.startsWith("actions.")?key.substring(8):key;
        return I18n.hasKey("ceqol.tools."+tool)?I18n.format("ceqol.tools."+tool):key;
    }
    private static String optionValue(String key,String value) {
        if(value.isEmpty())return tr("emptyValue");
        if("true".equals(value)||"false".equals(value))return I18n.format("options."+("true".equals(value)?"on":"off"));
        if("containers.color".equals(key) || key.startsWith("mobs.") && key.endsWith("Color"))return String.format(java.util.Locale.ROOT,"#%06X",Integer.parseInt(value));
        if(key.equals("drops.details")) return I18n.format("ceqol.tools.drops.filters",value.split(",").length);
        if(key.equals("drops.disabledGroups")) {
            List<String> groups=new ArrayList<>();
            for(String group:value.split(",")) groups.add(I18n.format("ceqol.tools.drops."+group));
            return String.join(", ",groups);
        }
        if(key.equals("sounds.volume") || key.equals("camera.healthThreshold"))return value+"%";
        if(key.equals("mobs.labelPriority"))return I18n.format("ceqol.tools.mobs.order."+value);
        if(key.equals("menu.favorites")||key.equals("sounds.presets")) {
            List<String> names=new ArrayList<>();
            for(String id:value.split(","))names.add(I18n.format(key.equals("menu.favorites")?
                    SettingsSearch.Entry.valueOf(id).titleKey:"ceqol.tools.sound."+id));
            return String.join(", ",names);
        }
        return value;
    }

    private static List<Line> reviewLines(ApplyPreview plan) {
        List<Line> lines = new ArrayList<>();
        if (plan.settings != null) lines.addAll(PresetChangesScreen.format(plan.settings.changes()));
        if (plan.options != null) {
            for(Group group:Group.values()) {
                boolean heading=false;
                for(String k:plan.options.changes) {
                    if(BackupOptions.group(k)!=group)continue;
                    if(!heading) {lines.add(new Line(tr("scope."+group.key()),EMPHASIS));heading=true;}
                    lines.add(new Line(tr("optionChange",optionName(k),optionValue(k,plan.options.oldValue(k)),
                            optionValue(k,plan.options.newValue(k))),TEXT));
                    if(k.equals("features.baubleRefill") && plan.options.newValue(k).equals("true"))
                        lines.add(new Line(I18n.format("ceqol.features.baubleRefill.help"),EMPHASIS));
                    if(k.startsWith("features.")) for(dev.rlcraftceaddons.ceqol.config.Feature feature:
                            dev.rlcraftceaddons.ceqol.config.Feature.values())
                        if(k.equals("features."+feature.key) && feature.restart
                                && feature.enabled()!=Boolean.parseBoolean(plan.options.newValue(k)))
                            lines.add(new Line(I18n.format("ceqol.features.restart"),EMPHASIS));
                }
            }
        }
        if (plan.bindings != null) addBindings(lines, plan.bindings);
        if (!plan.targets.isEmpty() || !plan.targetConflicts.isEmpty()) {
            lines.add(new Line(tr("scope.targets"), EMPHASIS));
            for (TargetConflict conflict : plan.targetConflicts) {
                lines.add(new Line(tr(conflict.replaced ? "review.conflict_replace" : "review.conflict_keep",
                        conflict.pool, targetName(conflict.name)), EMPHASIS));
            }
            for (TargetChange change : plan.targets) {
                if (change.name == null) {
                    lines.add(new Line(tr("review.active", change.pool,
                            targetName(change.beforeActive), targetName(change.afterActive)), MUTED));
                } else {
                    String key = change.before == null ? "review.add" : change.after == null ? "review.remove"
                            : "review.group";
                    lines.add(new Line(tr(key, change.pool, targetName(change.name)), MUTED));
                    List<String> before = change.before == null ? Collections.emptyList() : change.before;
                    List<String> after = change.after == null ? Collections.emptyList() : change.after;
                    if (change.beforeArchived != change.afterArchived && change.after != null) {
                        lines.add(new Line(tr(change.afterArchived ? "review.archived" : "review.unarchived"), TEXT));
                    }
                    for (String id : before) if (!after.contains(id)) lines.add(new Line("- " + I18n.format(id), TEXT));
                    for (String id : after) if (!before.contains(id)) lines.add(new Line("+ " + I18n.format(id), TEXT));
                }
            }
        }
        addProfiles(lines, plan);
        addFavorites(lines, plan);
        return lines;
    }

    private static void addProfiles(List<Line> lines, ApplyPreview plan) {
        if (plan.profileChanges.isEmpty() && plan.profileConflicts.isEmpty() && plan.missingProfileControls.isEmpty()) return;
        lines.add(new Line(tr("scope.profiles"), EMPHASIS));
        for (String name : plan.profileConflicts) {
            lines.add(new Line(tr(plan.replaceConflicts ? "review.profile.replace" : "review.profile.keep", name), EMPHASIS));
        }
        for (ProfileChange change : plan.profileChanges) {
            String key = change.before == null ? "add" : change.after == null ? "remove" : "update";
            lines.add(new Line(tr("review.profile." + key, change.name), TEXT));
        }
        plan.missingProfileControls.forEach((name, missing) -> {
            for (String id : missing) lines.add(new Line(tr("review.profile.missing", name, I18n.format(id)), MUTED));
        });
    }

    private static void addFavorites(List<Line> lines, ApplyPreview plan) {
        if (plan.favoriteChanges.isEmpty() && plan.missingFavorites.isEmpty() && plan.fullFavorites.isEmpty()) return;
        lines.add(new Line(tr("scope.favorites"), EMPHASIS));
        for (FavoriteChange change : plan.favoriteChanges) {
            lines.add(new Line(tr(change.added ? "review.favorite.add" : "review.favorite.remove",
                    MobDropFavoritesStore.label(change.identifier)), TEXT));
        }
        for (String id : plan.missingFavorites) {
            lines.add(new Line(tr("review.favorite.missing", MobDropFavoritesStore.label(id)), MUTED));
        }
        for (String id : plan.fullFavorites) {
            lines.add(new Line(tr("review.favorite.full", MobDropFavoritesStore.label(id)), EMPHASIS));
        }
    }

    private static String targetName(String name) {
        if (name == null) return tr("review.no_active");
        return name.isEmpty() ? I18n.format("reforgingquality.preview.groups_default") : name;
    }

    private static void addBindings(List<Line> lines, BindingProfilePlan plan) {
        if (plan.changes.isEmpty() && plan.conflicts.isEmpty() && plan.missing.isEmpty() && plan.ambiguous.isEmpty()) return;
        lines.add(new Line(tr("scope.keys"), EMPHASIS));
        for (BindingProfilePlan.Conflict conflict : plan.conflicts) {
            lines.add(new Line(I18n.format("visualcontrols.profiles.review.conflict",
                    bindingName(conflict.first), bindingName(conflict.second)), EMPHASIS));
        }
        for (String id : plan.missing) {
            lines.add(new Line(I18n.format("visualcontrols.profiles.review.missing", id), MUTED));
        }
        for (String id : plan.ambiguous) {
            lines.add(new Line(I18n.format("visualcontrols.profiles.review.ambiguous", id), MUTED));
        }
        for (BindingProfilePlan.Change change : plan.changes) {
            lines.add(new Line(I18n.format("visualcontrols.profiles.review.change", bindingName(change.binding),
                    change.previousModifier.getLocalizedComboName(change.previousCode),
                    change.nextModifier.getLocalizedComboName(change.nextCode)), TEXT));
        }
    }

    private static String bindingName(KeyBinding key) { return I18n.format(key.getKeyDescription()); }
}
