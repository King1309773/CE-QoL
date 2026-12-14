package dev.rlcraftceaddons.reforgingquality;

import static dev.rlcraftceaddons.reforgingquality.QualityCandidatePreview.drawControl;
import static dev.rlcraftceaddons.reforgingquality.QualityCandidatePreview.drawLines;
import static dev.rlcraftceaddons.reforgingquality.QualityCandidatePreview.drawScrollbar;
import static dev.rlcraftceaddons.reforgingquality.QualityCandidatePreview.drawTargetBox;
import static dev.rlcraftceaddons.reforgingquality.QualityCandidatePreview.ellipsize;
import dev.rlcraftceaddons.reforgingquality.QualityCandidatePreview.Bounds;
import dev.rlcraftceaddons.reforgingquality.QualityCandidatePreview.Layout;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

/** Edits named target groups against the current pool and shared candidate selection. */
final class ReforgeTargetGroupsPanel {
    private static final String PREFIX = "reforgingquality.preview.";
    private static final int TEXT = 0x303030;
    private static final int LUCK_CUE = 0x805100;
    private static final Logger LOG = LogManager.getLogger("CE QoL Reforge");
    private final SavedReforgeTargets savedTargets;
    private final CandidateSelection selection;
    private final Runnable onTargetsChanged;
    private final Feedback feedback;
    private String poolId;
    private List<String> candidateIds = Collections.emptyList();

    private final List<Map.Entry<String, List<String>>> entries = new ArrayList<>();
    private GuiTextField nameInput;
    private String active;
    private String managed;
    private Set<String> archived = Collections.emptySet();
    private String message = "";
    private int offset;
    private boolean keyRepeat;

    ReforgeTargetGroupsPanel(SavedReforgeTargets savedTargets, CandidateSelection selection,
                             Runnable onTargetsChanged, Feedback feedback) {
        this.savedTargets = savedTargets;
        this.selection = selection;
        this.onTargetsChanged = onTargetsChanged;
        this.feedback = feedback;
    }

    void updatePool(String poolId, List<String> candidateIds) {
        this.poolId = poolId;
        this.candidateIds = candidateIds;
    }

    void tick() {
        nameInput.updateCursorCounter();
    }

    void typeInput(char character, int key) {
        if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) submit();
        else nameInput.textboxKeyTyped(character, key);
    }

    boolean isOpen() { return nameInput != null; }

    void open(FontRenderer font, Layout layout) {
        try {
            read();
        } catch (IOException failure) {
            LOG.warn("Could not open reforge target groups for {}", poolId, failure);
            message = I18n.format(PREFIX + "targets_load_failed");
        }
        init(font, layout);
        keyRepeat = Keyboard.areRepeatEventsEnabled();
        Keyboard.enableRepeatEvents(true);
    }

    void init(FontRenderer font, Layout layout) {
        String name = nameInput == null ? "" : nameInput.getText();
        Bounds box = layout.groupName;
        nameInput = new GuiTextField(2, font, box.x, box.y, box.width(), box.bottom - box.y);
        nameInput.setMaxStringLength(SavedReforgeTargets.MAX_NAME_LENGTH);
        nameInput.setText(name);
        nameInput.setFocused(true);
        scroll(layout, 0);
    }

    void close() {
        if (!isOpen()) return;
        nameInput = null;
        entries.clear();
        active = null;
        managed = null;
        archived = Collections.emptySet();
        offset = 0;
        message = "";
        Keyboard.enableRepeatEvents(keyRepeat);
    }

    private void read() throws IOException {
        SavedReforgeTargets.Groups stored = savedTargets.groups(poolId);
        active = stored.active;
        archived = stored.archived;
        entries.clear();
        entries.addAll(stored.entries.entrySet());
    }

    void draw(FontRenderer font, Layout layout, int mouseX, int mouseY) {
        Bounds close = layout.close;
        drawControl(font, "\u00d7", close.x, close.y, close.right, close.bottom, close.contains(mouseX, mouseY));
        Bounds list = layout.groupList;
        font.drawString(I18n.format(PREFIX + "groups_title"), list.x, layout.dialog.y + 8, TEXT);
        list.inset();
        if (entries.isEmpty()) {
            drawLines(font, list, list.y + 4, layout.rowHeight, 0,
                    font.listFormattedStringToWidth(I18n.format(PREFIX + "groups_empty"), list.width() - 12));
        }
        int visible = list.visibleRows(layout.rowHeight, 2);
        for (int row = 0; row < visible && offset + row < entries.size(); row++) {
            String name = entries.get(offset + row).getKey();
            int y = list.y + 2 + row * layout.rowHeight;
            boolean selected = name.equals(active);
            boolean hovered = list.contains(mouseX, mouseY) && mouseY >= y && mouseY < y + layout.rowHeight;
            if (selected || hovered || name.equals(managed)) {
                Gui.drawRect(list.x + 2, y, list.right - 6, y + layout.rowHeight,
                        selected ? 0xFFABBFD2 : 0xFFC9CED3);
            }
            drawTargetBox(list.x + 5, y + (layout.rowHeight - 8) / 2, selected);
            String label = displayName(name);
            boolean isArchived = archived.contains(name);
            if (isArchived) label = I18n.format(PREFIX + "groups_archived_label", label);
            Bounds tools = toolsBounds(layout, row);
            font.drawString(ellipsize(font, label, tools.x - list.x - 21), list.x + 18, y + 1,
                    isArchived ? 0x606060 : TEXT);
            drawControl(font, name.equals(managed) ? "×" : "…", tools.x, tools.y, tools.right, tools.bottom,
                    tools.contains(mouseX, mouseY));
        }
        drawScrollbar(list, list.y + 2, entries.size(), visible, offset);
        nameInput.drawTextBox();
        if (nameInput.getText().isEmpty()) {
            font.drawString(ellipsize(font, I18n.format(PREFIX + "groups_name"), layout.groupName.width() - 10),
                    nameInput.x + 6, nameInput.y + (nameInput.height - 8) / 2, 0xAAAAAA);
        }
        Bounds save = layout.groupSaveAs;
        if (managed == null) {
            drawControl(font, I18n.format(PREFIX + "groups_save"), save.x, save.y, save.right, save.bottom,
                    save.contains(mouseX, mouseY), selection.targetCount() > 0);
        } else {
            Bounds rename = layout.groupRename;
            drawControl(font, I18n.format(PREFIX + "groups_rename"), rename.x, rename.y, rename.right, rename.bottom,
                    rename.contains(mouseX, mouseY));
            String key = archived.contains(managed) ? "groups_restore" : "groups_archive";
            drawControl(font, I18n.format(PREFIX + key), save.x, save.y, save.right, save.bottom,
                    save.contains(mouseX, mouseY));
        }
        if (!message.isEmpty()) {
            font.drawString(ellipsize(font, message, list.width()), list.x, save.bottom + 3, LUCK_CUE);
        }
    }

    void click(Layout layout, int mouseX, int mouseY) {
        if (layout.close.contains(mouseX, mouseY)) {
            close();
        } else if (layout.groupName.contains(mouseX, mouseY)) {
            nameInput.mouseClicked(mouseX, mouseY, 0);
        } else if (layout.groupSaveAs.contains(mouseX, mouseY)) {
            if (managed == null) save();
            else toggleArchive();
        } else if (managed != null && layout.groupRename.contains(mouseX, mouseY)) {
            rename();
        } else if (layout.groupList.contains(mouseX, mouseY) && mouseY >= layout.groupList.y + 2) {
            int row = (mouseY - layout.groupList.y - 2) / layout.rowHeight;
            if (row < layout.groupList.visibleRows(layout.rowHeight, 2) && offset + row < entries.size()) {
                String name = entries.get(offset + row).getKey();
                if (toolsBounds(layout, row).contains(mouseX, mouseY) || archived.contains(name)) {
                    manage(name);
                } else {
                    activate(name);
                }
            }
        }
    }

    private Bounds toolsBounds(Layout layout, int row) {
        int y = layout.groupList.y + 2 + row * layout.rowHeight;
        int right = layout.groupList.right - 8;
        return new Bounds(right - 18, y, right, y + layout.rowHeight - 1);
    }

    private String displayName(String name) {
        return name.isEmpty() ? I18n.format(PREFIX + "groups_default") : name;
    }

    private void manage(String name) {
        managed = name.equals(managed) ? null : name;
        nameInput.setText(managed == null ? "" : managed);
        nameInput.setFocused(true);
        message = managed == null ? "" : I18n.format(PREFIX + "groups_managing", displayName(managed));
    }

    void scroll(Layout layout, int step) {
        int visible = layout.groupList.visibleRows(layout.rowHeight, 2);
        offset = Math.max(0, Math.min(offset + step, entries.size() - visible));
    }

    void submit() {
        if (managed == null) save();
        else rename();
    }

    private void rename() {
        String name = nameInput.getText().trim();
        if (!SavedReforgeTargets.validName(name)) {
            message = I18n.format(PREFIX + "groups_invalid_name");
            return;
        }
        if (name.equals(managed)) return;
        try {
            if (!savedTargets.rename(poolId, managed, name)) {
                message = I18n.format(PREFIX + "groups_duplicate");
                return;
            }
            read();
            managed = name;
            message = I18n.format(PREFIX + "groups_renamed", name);
        } catch (IOException failure) {
            LOG.warn("Could not rename reforge target group for {}", poolId, failure);
            message = I18n.format(PREFIX + "targets_save_failed");
        }
    }

    private void toggleArchive() {
        boolean next = !archived.contains(managed);
        try {
            String previousActive = active;
            if (!savedTargets.archive(poolId, managed, next)) {
                read();
                message = I18n.format(PREFIX + "groups_gone");
                return;
            }
            read();
            if (!Objects.equals(previousActive, active)) {
                selection.clearTargets();
                restoreActiveGroup();
                onTargetsChanged.run();
            }
            message = I18n.format(PREFIX + (next ? "groups_archived" : "groups_restored"), displayName(managed));
        } catch (IOException failure) {
            LOG.warn("Could not change reforge target archive for {}", poolId, failure);
            message = I18n.format(PREFIX + "targets_save_failed");
        }
    }

    private void save() {
        String name = nameInput.getText().trim();
        List<String> ids = selection.targetIds(candidateIds);
        if (ids.isEmpty()) {
            message = I18n.format(PREFIX + "groups_no_targets");
        } else if (ambiguous(candidateIds, ids)) {
            message = I18n.format(PREFIX + "targets_save_ambiguous");
        } else if (!SavedReforgeTargets.validName(name)) {
            message = I18n.format(PREFIX + "groups_invalid_name");
        } else {
            try {
                if (savedTargets.saveNamed(poolId, name, ids)) {
                    close();
                    feedback.show(true, "targets_saved", ids.size());
                } else {
                    message = I18n.format(PREFIX + "groups_duplicate");
                }
            } catch (IOException failure) {
                LOG.warn("Could not save reforge target group for {}", poolId, failure);
                message = I18n.format(PREFIX + "targets_save_failed");
            }
        }
    }

    private void activate(String name) {
        try {
            if (!savedTargets.activate(poolId, name)) {
                read();
                message = I18n.format(PREFIX + "groups_gone");
                return;
            }
            List<String> ids = savedTargets.load(poolId);
            selection.clearTargets();
            int restored = selection.restoreTargets(candidateIds, ids);
            onTargetsChanged.run();
            close();
            if (restored == ids.size()) feedback.show(false, "targets_loaded", restored);
            else feedback.show(false, "targets_loaded_partial", restored, ids.size());
        } catch (IOException failure) {
            LOG.warn("Could not activate reforge target group for {}", poolId, failure);
            message = I18n.format(PREFIX + "targets_load_failed");
        }
    }

    void restoreActiveGroup() {
        try {
            selection.restoreTargets(candidateIds, savedTargets.load(poolId));
        } catch (IOException failure) {
            LOG.warn("Could not load active reforge target group for {}", poolId, failure);
        }
    }

    static boolean ambiguous(List<String> candidateIds, List<String> ids) {
        for (String id : ids) {
            if (candidateIds.indexOf(id) != candidateIds.lastIndexOf(id)) return true;
        }
        return false;
    }

    interface Feedback {
        void show(boolean save, String key, Object... args);
    }
}
