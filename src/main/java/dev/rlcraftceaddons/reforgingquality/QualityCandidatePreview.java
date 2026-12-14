package dev.rlcraftceaddons.reforgingquality;

import com.tmtravlr.qualitytools.config.QualityType;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

/** A modal drawn by the station, with no container or button actions of its own. */
final class QualityCandidatePreview {
    private static final String PREFIX = "reforgingquality.preview.";
    private static final int TEXT = 0x303030;
    private static final int BORDER = 0xFF555555;
    private static final int CONTENT = 0xFFDDDDDD;
    private static final int LUCK_CUE = 0x805100;
    private static final int DEFAULT_ROLLS = 30;
    private static final Logger LOG = LogManager.getLogger("CE QoL Reforge");

    private final SlotSnapshotCache<PreviewData> cache = new SlotSnapshotCache<>();
    private final DetailScroll current = new DetailScroll();
    private final DetailScroll candidate = new DetailScroll();
    private final CandidateSelection selection = new CandidateSelection();
    private final SavedReforgeTargets savedTargets;
    private final ReforgeTargetGroupsPanel groups;
    private boolean open;
    private PreviewData data;
    private int rolls = DEFAULT_ROLLS;
    private String targetSummary = "";
    private String targetHelp = "";
    private String saveFeedback = "", loadFeedback = "";
    private int feedbackTicks;
    private GuiTextField rollsInput;
    private GuiTextField searchInput;
    private int visibleRows;
    private boolean previousKeyRepeat;

    QualityCandidatePreview(SavedReforgeTargets savedTargets) {
        this.savedTargets = savedTargets;
        groups = new ReforgeTargetGroupsPanel(savedTargets, selection, this::updateTargetSummary, this::targetFeedback);
    }

    void initInput(FontRenderer font, int width, int height) {
        String search = searchInput == null ? "" : searchInput.getText();
        finishEdit();
        Layout layout = new Layout(font, width, height);
        visibleRows = Math.max(1, layout.list.visibleRows(layout.rowHeight, 2));
        Bounds input = layout.rollsInput;
        rollsInput = new GuiTextField(0, font, input.x, input.y, input.width(), input.bottom - input.y);
        rollsInput.setText(Integer.toString(rolls));
        rollsInput.setValidator(text -> {
            if (text.isEmpty()) return true;
            if (!text.matches("[0-9]{1,10}")) return false;
            long count = Long.parseLong(text);
            return count > 0 && count <= Integer.MAX_VALUE;
        });
        Bounds box = layout.searchInput;
        searchInput = new GuiTextField(1, font, box.x, box.y, box.width(), box.bottom - box.y);
        searchInput.setMaxStringLength(128);
        searchInput.setText(search);
        if (groups.isOpen()) groups.init(font, layout);
    }

    boolean isOpen() { return open; }
    void open() {
        cache.clear();
        open = true;
    }
    void close() {
        groups.close();
        finishEdit();
        feedbackTicks = 0;
        open = false;
    }

    void tick() {
        if (open) {
            rollsInput.updateCursorCounter();
            searchInput.updateCursorCounter();
            if (groups.isOpen()) groups.tick();
            if (feedbackTicks > 0) feedbackTicks--;
        }
    }

    boolean typeInput(char character, int key) {
        if (groups.isOpen()) {
            groups.typeInput(character, key);
            return true;
        }
        if (!rollsInput.isFocused() && !searchInput.isFocused()) return false;
        if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER || key == Keyboard.KEY_TAB) {
            finishEdit();
        } else if (searchInput.isFocused()) {
            if (key == Keyboard.KEY_UP || key == Keyboard.KEY_DOWN) return false;
            String previous = searchInput.getText();
            searchInput.textboxKeyTyped(character, key);
            if (!previous.equals(searchInput.getText())) {
                int previousSelection = selection.selected();
                selection.filter(data.searchText, searchInput.getText());
                selection.reveal(visibleRows);
                resetDetailIfSelectionChanged(previousSelection);
            }
        } else if (rollsInput.textboxKeyTyped(character, key) && !rollsInput.getText().isEmpty()) {
            int entered = Integer.parseInt(rollsInput.getText());
            if (entered != rolls) {
                rolls = entered;
                data.updateCumulativeOdds(rolls);
                updateTargetSummary();
            }
        }
        return true;
    }

    void back() {
        if (groups.isOpen()) groups.close();
        else close();
    }

    private void finishEdit() {
        if (rollsInput == null || (!rollsInput.isFocused() && !searchInput.isFocused())) return;
        if (rollsInput.isFocused()) {
            rollsInput.setText(Integer.toString(rolls));
            rollsInput.setFocused(false);
        }
        searchInput.setFocused(false);
        Keyboard.enableRepeatEvents(previousKeyRepeat);
    }

    void refresh(ItemStack stack, String language) {
        PreviewData latest = cache.get(stack, language, () -> new PreviewData(stack, rolls));
        if (data == latest) return;
        boolean samePool = data != null && data.pool == latest.pool;
        if (data != null && !samePool) {
            groups.close();
            searchInput.setText("");
            feedbackTicks = 0;
        }
        selection.refresh(data == null ? Collections.emptyList() : data.candidates,
                latest.candidates, latest.searchText, searchInput.getText(), samePool);
        data = latest;
        groups.updatePool(data.poolId, data.candidateIds);
        if (!samePool && hasPool()) groups.restoreActiveGroup();
        updateTargetSummary();
        current.offset = 0;
        candidate.offset = 0;
    }

    private void updateTargetSummary() {
        int count = selection.targetCount();
        if (count == 0) {
            targetSummary = targetHelp = "";
            return;
        }
        double odds = selection.targetOdds(data.probabilities);
        targetSummary = Double.isNaN(odds) ? I18n.format(PREFIX + "targets_unknown", count)
                : I18n.format(PREFIX + "targets", count,
                        ReforgeProbability.format(ReforgeProbability.withinRolls(odds, rolls), 1), rolls);
        targetHelp = Double.isNaN(odds) ? I18n.format(PREFIX + "odds_unavailable")
                : I18n.format(PREFIX + "targets_help", ReforgeProbability.format(odds, 2), rolls);
    }

    void draw(FontRenderer font, int width, int height, int mouseX, int mouseY, float liveLuck) {
        Layout layout = new Layout(font, width, height);
        Bounds dialog = layout.dialog;
        Gui.drawRect(0, 0, width, height, 0x88000000);
        dialog.fill(0xFF252525);
        Gui.drawRect(dialog.x + 1, dialog.y + 1, dialog.right - 1, dialog.bottom - 1, 0xFFC6C6C6);
        Gui.drawRect(dialog.x + 1, dialog.y + 1, dialog.right - 1, dialog.y + 2, 0xFFFFFFFF);
        Gui.drawRect(dialog.x + 1, dialog.y + 1, dialog.x + 2, dialog.bottom - 1, 0xFFFFFFFF);
        if (groups.isOpen()) {
            groups.draw(font, layout, mouseX, mouseY);
            return;
        }
        boolean luckChanged = luckChanged(liveLuck);
        Bounds luckLabel = drawHeader(font, layout, luckChanged);
        Bounds close = layout.close;
        drawControl(font, "\u00d7", close.x, close.y, close.right, close.bottom, close.contains(mouseX, mouseY));

        drawList(font, layout, mouseX, mouseY);
        drawSavedTargets(font, layout, mouseX, mouseY);
        current.draw(font, layout.current, I18n.format(PREFIX + "current"), data.current, layout.current.bottom);
        String cumulative = targetSummary.isEmpty() ? selectedCumulativeOdds() : targetSummary;
        int selected = selection.selected();
        QualityInfo choice = selected < 0 ? null : data.candidates.get(selected);
        candidate.draw(font, layout.candidate, I18n.format(PREFIX + "candidate"), choice, layout.candidateContentBottom);
        drawRolls(font, layout, cumulative, mouseX, mouseY);

        if (layout.saveTargets.contains(mouseX, mouseY) || layout.loadTargets.contains(mouseX, mouseY)) {
            boolean save = layout.saveTargets.contains(mouseX, mouseY);
            String help = I18n.format(PREFIX + (save ? "targets_save_help" : "targets_load_help"));
            String result = save ? saveFeedback : loadFeedback;
            GuiUtils.drawHoveringText(ItemStack.EMPTY, feedbackTicks > 0 && !result.isEmpty()
                    ? Arrays.asList(help, result) : Collections.singletonList(help), mouseX, mouseY, width, height, 220, font);
        } else if (layout.targetGroups.contains(mouseX, mouseY)) {
            GuiUtils.drawHoveringText(ItemStack.EMPTY, Collections.singletonList(I18n.format(PREFIX + "groups_help")),
                    mouseX, mouseY, width, height, 220, font);
        } else if (layout.searchInput.contains(mouseX, mouseY)) {
            GuiUtils.drawHoveringText(ItemStack.EMPTY, Collections.singletonList(I18n.format(PREFIX + "search_help")),
                    mouseX, mouseY, width, height, 220, font);
        } else if (layout.targetColumn.contains(mouseX, mouseY)) {
            int index = candidateAt(layout, mouseX, mouseY);
            if (index >= 0) GuiUtils.drawHoveringText(ItemStack.EMPTY,
                    Arrays.asList(data.candidates.get(index).name, I18n.format(PREFIX + "target_toggle")),
                    mouseX, mouseY, width, height, 220, font);
        } else if (!targetSummary.isEmpty() && layout.clearTargets.contains(mouseX, mouseY)) {
            GuiUtils.drawHoveringText(ItemStack.EMPTY, Collections.singletonList(I18n.format(PREFIX + "targets_clear")),
                    mouseX, mouseY, width, height, 220, font);
        } else if (data.recordedLuck != null && luckLabel.contains(mouseX, mouseY)) {
            List<String> help = new ArrayList<>();
            help.add(I18n.format(PREFIX + "luck_help"));
            if (luckChanged) {
                help.add(I18n.format(PREFIX + "luck_current", Float.toString(Math.max(0, liveLuck))));
            }
            GuiUtils.drawHoveringText(ItemStack.EMPTY, help, mouseX, mouseY, width, height, 220, font);
        } else if (!cumulative.isEmpty() && layout.candidate.contains(mouseX, mouseY)
                && mouseY >= layout.cumulativeTop) {
            List<String> help = Arrays.asList(cumulative, targetSummary.isEmpty()
                    ? I18n.format(PREFIX + "cumulative_help", rolls) : targetHelp);
            GuiUtils.drawHoveringText(ItemStack.EMPTY, help, mouseX, mouseY, width, height, 220, font);
        }
    }

    private void drawSavedTargets(FontRenderer font, Layout layout, int mouseX, int mouseY) {
        Bounds save = layout.saveTargets;
        Bounds load = layout.loadTargets;
        Bounds group = layout.targetGroups;
        drawControl(font, I18n.format(PREFIX + "targets_save"), save.x, save.y, save.right, save.bottom,
                save.contains(mouseX, mouseY), hasPool() && selection.targetCount() != 0);
        drawControl(font, I18n.format(PREFIX + "targets_load"), load.x, load.y, load.right, load.bottom,
                load.contains(mouseX, mouseY), hasPool());
        drawControl(font, I18n.format(PREFIX + "groups"), group.x, group.y, group.right, group.bottom,
                group.contains(mouseX, mouseY), hasPool());
    }

    private boolean hasPool() {
        return data.poolId != null && !data.candidates.isEmpty();
    }

    private void saveTargetSelection() {
        if (!hasPool() || selection.targetCount() == 0) return;
        List<String> ids = selection.targetIds(data.candidateIds);
        if (ReforgeTargetGroupsPanel.ambiguous(data.candidateIds, ids)) {
            targetFeedback(true, "targets_save_ambiguous");
            return;
        }
        try {
            savedTargets.save(data.poolId, ids);
            targetFeedback(true, "targets_saved", ids.size());
        } catch (IOException failure) {
            LOG.warn("Could not save reforge targets for {}", data.poolId, failure);
            targetFeedback(true, "targets_save_failed");
        }
    }

    private void loadTargetSelection() {
        if (!hasPool()) return;
        try {
            List<String> ids = savedTargets.load(data.poolId);
            if (ids.isEmpty()) {
                targetFeedback(false, "targets_not_saved");
                return;
            }
            int restored = selection.restoreTargets(data.candidateIds, ids);
            if (restored == 0) {
                targetFeedback(false, "targets_unavailable");
                return;
            }
            updateTargetSummary();
            if (restored == ids.size()) targetFeedback(false, "targets_loaded", restored);
            else targetFeedback(false, "targets_loaded_partial", restored, ids.size());
        } catch (IOException failure) {
            LOG.warn("Could not load reforge targets for {}", data.poolId, failure);
            targetFeedback(false, "targets_load_failed");
        }
    }

    private void targetFeedback(boolean save, String key, Object... args) {
        String message = I18n.format(PREFIX + key, args);
        saveFeedback = save ? message : "";
        loadFeedback = save ? "" : message;
        feedbackTicks = 80;
    }

    private boolean luckChanged(float liveLuck) {
        return data.recordedLuck != null && Float.isFinite(liveLuck) && data.recordedLuck != Math.max(0, liveLuck);
    }

    private String selectedCumulativeOdds() {
        int selected = selection.selected();
        return selected < 0 ? "" : data.cumulativeOdds.get(selected);
    }

    private void drawRolls(FontRenderer font, Layout layout, String cumulative, int mouseX, int mouseY) {
        Bounds pane = layout.candidate;
        Bounds input = layout.rollsInput;
        Gui.drawRect(pane.x + 3, layout.candidateContentBottom, pane.right - 3,
                layout.candidateContentBottom + 1, 0xFFBBBBBB);
        String label = ellipsize(font, I18n.format(PREFIX + "rolls"), input.x - pane.x - 10);
        font.drawString(label, pane.x + 5, input.y + (input.bottom - input.y - font.FONT_HEIGHT) / 2, TEXT);
        rollsInput.drawTextBox();
        Bounds clear = layout.clearTargets;
        if (!targetSummary.isEmpty()) {
            drawControl(font, "\u00d7", clear.x, clear.y, clear.right, clear.bottom, clear.contains(mouseX, mouseY));
        }
        if (!cumulative.isEmpty()) {
            int textWidth = (targetSummary.isEmpty() ? pane.right - 5 : clear.x - 3) - (pane.x + 5);
            font.drawString(ellipsize(font, cumulative, textWidth),
                    pane.x + 5, layout.cumulativeTop + 3, TEXT);
        }
    }

    private Bounds drawHeader(FontRenderer font, Layout layout, boolean luckChanged) {
        int left = layout.dialog.x + 7;
        int right = layout.close.x - 5;
        int y = layout.dialog.y + 8;
        String title = I18n.format(PREFIX + "toggle");
        int cueWidth = 0;
        if (luckChanged) {
            String cue = ellipsize(font, I18n.format(PREFIX + "luck_reinsert"), (right - left) / 3);
            int textWidth = font.getStringWidth(cue);
            font.drawString(cue, right - textWidth, y, LUCK_CUE);
            cueWidth = textWidth + 7;
        }
        String status = ellipsize(font, data.oddsStatus, (right - left) / 2);
        int statusWidth = font.getStringWidth(status);
        int statusLeft = right - cueWidth - statusWidth;
        font.drawString(ellipsize(font, title, statusLeft - left - 6), left, y, TEXT);
        if (!status.isEmpty()) font.drawString(status, statusLeft, y, TEXT);
        return new Bounds(statusLeft - 2, y - 3, right + 2, y + font.FONT_HEIGHT + 2);
    }

    private void drawList(FontRenderer font, Layout layout, int mouseX, int mouseY) {
        searchInput.drawTextBox();
        if (searchInput.getText().isEmpty() && !searchInput.isFocused()) {
            String hint = ellipsize(font, I18n.format(PREFIX + "search"), layout.searchInput.width() - 8);
            font.drawString(hint, searchInput.x + 4, searchInput.y + (searchInput.height - 8) / 2, 0xAAAAAA);
        }
        Bounds pane = layout.list;
        pane.inset();
        int visible = pane.visibleRows(layout.rowHeight, 2);
        selection.scroll(0, visible);
        if (selection.size() == 0 && !data.empty) {
            String key = data.candidates.isEmpty() ? "none" : "no_matches";
            drawLines(font, pane, pane.y + 2, layout.rowHeight, 0,
                    font.listFormattedStringToWidth(I18n.format(PREFIX + key), pane.width() - 12));
        }
        for (int i = 0; i < visible && selection.offset() + i < selection.size(); i++) {
            int index = selection.atRow(i);
            int y = pane.y + 2 + i * layout.rowHeight;
            if (index == selection.selected()) {
                Gui.drawRect(pane.x + 2, y, pane.right - 6, y + layout.rowHeight, 0xFFABBFD2);
                Gui.drawRect(pane.x + 2, y, pane.x + 4, y + layout.rowHeight, 0xFF4B647B);
            } else if (pane.contains(mouseX, mouseY) && mouseY >= y && mouseY < y + layout.rowHeight) {
                Gui.drawRect(pane.x + 2, y, pane.right - 6, y + layout.rowHeight, 0xFFC9CED3);
            }
            String odds = data.odds.get(index);
            int oddsWidth = font.getStringWidth(odds);
            int nameEnd = layout.targetColumn.x - (odds.isEmpty() ? 3 : oddsWidth + 6);
            String name = ellipsize(font, data.candidates.get(index).name, nameEnd - (pane.x + 6));
            drawText(font, name, pane.x + 6, y + 1);
            if (!odds.isEmpty()) font.drawString(odds, layout.targetColumn.x - oddsWidth - 3, y + 1, TEXT);
            drawTargetBox(layout.targetColumn.x + 1, y + (layout.rowHeight - 8) / 2, selection.isTarget(index));
        }
        drawScrollbar(pane, pane.y + 2, selection.size(), visible, selection.offset());
    }

    static void drawTargetBox(int x, int y, boolean checked) {
        Gui.drawRect(x, y, x + 8, y + 8, 0xFF555555);
        Gui.drawRect(x + 1, y + 1, x + 7, y + 7, checked ? 0xFF20715C : 0xFFF0F0F0);
        if (checked) {
            Gui.drawRect(x + 2, y + 4, x + 3, y + 6, 0xFFFFFFFF);
            Gui.drawRect(x + 3, y + 5, x + 4, y + 6, 0xFFFFFFFF);
            Gui.drawRect(x + 4, y + 3, x + 5, y + 5, 0xFFFFFFFF);
            Gui.drawRect(x + 5, y + 2, x + 6, y + 4, 0xFFFFFFFF);
        }
    }

    void click(FontRenderer font, int width, int height, int mouseX, int mouseY) {
        Layout layout = new Layout(font, width, height);
        if (groups.isOpen()) {
            groups.click(layout, mouseX, mouseY);
            return;
        }
        GuiTextField target = layout.rollsInput.contains(mouseX, mouseY) ? rollsInput :
                layout.searchInput.contains(mouseX, mouseY) ? searchInput : null;
        if (target != null) {
            boolean alreadyFocused = target.isFocused();
            if (!alreadyFocused) {
                finishEdit();
                previousKeyRepeat = Keyboard.areRepeatEventsEnabled();
                Keyboard.enableRepeatEvents(true);
            }
            target.mouseClicked(mouseX, mouseY, 0);
            if (!alreadyFocused && target == rollsInput) {
                rollsInput.setCursorPositionEnd();
                rollsInput.setSelectionPos(0);
            }
            return;
        }
        finishEdit();
        if (layout.close.contains(mouseX, mouseY)) {
            close();
        } else if (layout.saveTargets.contains(mouseX, mouseY)) {
            saveTargetSelection();
        } else if (layout.loadTargets.contains(mouseX, mouseY)) {
            loadTargetSelection();
        } else if (layout.targetGroups.contains(mouseX, mouseY) && hasPool()) {
            groups.open(font, layout);
        } else if (!targetSummary.isEmpty() && layout.clearTargets.contains(mouseX, mouseY)) {
            selection.clearTargets();
            updateTargetSummary();
        } else {
            int index = candidateAt(layout, mouseX, mouseY);
            if (index < 0) return;
            int previous = selection.selected();
            selection.select(index);
            resetDetailIfSelectionChanged(previous);
            if (layout.targetColumn.contains(mouseX, mouseY)) toggleSelectedTarget();
        }
    }

    private int candidateAt(Layout layout, int x, int y) {
        if (!layout.list.contains(x, y) || y < layout.list.y + 2) return -1;
        int row = (y - layout.list.y - 2) / layout.rowHeight;
        return row < layout.list.visibleRows(layout.rowHeight, 2) && selection.offset() + row < selection.size()
                ? selection.atRow(row) : -1;
    }

    void scroll(FontRenderer font, int width, int height, int mouseX, int mouseY, int wheel) {
        Layout layout = new Layout(font, width, height);
        int step = wheel > 0 ? -1 : 1;
        if (groups.isOpen()) {
            if (layout.groupList.contains(mouseX, mouseY)) groups.scroll(layout, step);
        } else if (layout.list.contains(mouseX, mouseY)) {
            selection.scroll(step, layout.list.visibleRows(layout.rowHeight, 2));
        } else if (layout.current.contains(mouseX, mouseY)) {
            current.scroll(font, layout.current, data.current, layout.current.bottom, step);
        } else if (layout.candidate.contains(mouseX, mouseY) && selection.selected() >= 0) {
            candidate.scroll(font, layout.candidate, data.candidates.get(selection.selected()), layout.candidateContentBottom, step);
        }
    }

    void step(int step) {
        int previous = selection.selected();
        selection.step(step, visibleRows);
        resetDetailIfSelectionChanged(previous);
    }

    void toggleSelectedTarget() {
        if (selection.selected() < 0) return;
        selection.toggleTarget(selection.selected());
        updateTargetSummary();
    }

    private void resetDetailIfSelectionChanged(int previous) {
        if (previous != selection.selected()) candidate.offset = 0;
    }

    static String ellipsize(FontRenderer font, String text, int width) {
        if (font.getStringWidth(text) <= width) return text;
        int ellipsis = font.getStringWidth("...");
        if (width <= ellipsis) return font.trimStringToWidth("...", Math.max(0, width));
        String prefix = font.trimStringToWidth(text, width - ellipsis);
        if (prefix.endsWith("\u00a7")) prefix = prefix.substring(0, prefix.length() - 1);
        return prefix + "...";
    }

    static void drawControl(FontRenderer font, String label, int x, int y, int right, int bottom, boolean hovered) {
        drawControl(font, label, x, y, right, bottom, hovered, true);
    }

    static void drawControl(FontRenderer font, String label, int x, int y, int right, int bottom,
                                    boolean hovered, boolean enabled) {
        Gui.drawRect(x, y, right, bottom, BORDER);
        Gui.drawRect(x + 1, y + 1, right - 1, bottom - 1, enabled && hovered ? 0xFFE2E2E2 : 0xFFBDBDBD);
        Gui.drawRect(x + 1, y + 1, right - 1, y + 2, 0xFFFFFFFF);
        label = ellipsize(font, label, right - x - 6);
        font.drawString(label, x + (right - x - font.getStringWidth(label)) / 2,
                y + (bottom - y - font.FONT_HEIGHT) / 2, enabled ? TEXT : 0x777777);
    }

    private static int clampOffset(int offset, int count, int visible) {
        return Math.max(0, Math.min(offset, count - visible));
    }

    private static void drawText(FontRenderer font, String line, int x, int y) {
        font.drawString(line, x, y, TEXT, line.indexOf('\u00a7') >= 0);
    }

    static void drawLines(FontRenderer font, Bounds pane, int y, int rowHeight, int offset, List<String> lines) {
        int visible = pane.visibleRows(rowHeight, y - pane.y);
        for (int i = 0; i < visible && offset + i < lines.size(); i++) {
            drawText(font, lines.get(offset + i), pane.x + 5, y + i * rowHeight);
        }
    }

    static void drawScrollbar(Bounds pane, int y, int count, int visible, int offset) {
        if (visible == 0 || visible >= count) return;
        int height = pane.bottom - y - 2;
        int thumb = Math.min(height, Math.max(6, height * visible / count));
        int top = y + (height - thumb) * offset / (count - visible);
        Gui.drawRect(pane.right - 5, y, pane.right - 2, y + height, 0xFFBBBBBB);
        Gui.drawRect(pane.right - 5, top, pane.right - 2, top + thumb, 0xFF737373);
    }

    private static final class PreviewData {
        final boolean empty;
        final QualityInfo current;
        final QualityType pool;
        final String poolId;
        final List<QualityInfo> candidates;
        final List<String> candidateIds;
        final Float recordedLuck;
        final List<String> odds;
        final double[] probabilities;
        final List<String> searchText;
        final List<String> cumulativeOdds;
        final String oddsStatus;

        PreviewData(ItemStack stack, int rolls) {
            empty = stack.isEmpty();
            current = QualityInfo.read(stack);
            QualityCandidates result = QualityCandidates.read(stack);
            pool = result.pool;
            poolId = result.poolId;
            candidates = result.entries;
            candidateIds = new ArrayList<>(candidates.size());
            recordedLuck = result.recordedLuck;
            odds = new ArrayList<>(candidates.size());
            probabilities = new double[candidates.size()];
            cumulativeOdds = new ArrayList<>(candidates.size());
            searchText = new ArrayList<>(candidates.size());
            for (int i = 0; i < candidates.size(); i++) {
                QualityInfo candidate = candidates.get(i);
                candidateIds.add(candidate.source.name);
                probabilities[i] = candidate.probability;
                odds.add(ReforgeProbability.format(candidate.probability, 2));
                searchText.add(QualitySearch.index(candidate.name, candidate.lines));
            }
            updateCumulativeOdds(rolls);
            if (recordedLuck != null) {
                oddsStatus = I18n.format(PREFIX + "luck", Float.toString(recordedLuck));
            } else if (!candidates.isEmpty() && Double.isNaN(candidates.get(0).probability)) {
                oddsStatus = I18n.format(PREFIX + "odds_unavailable");
            } else {
                oddsStatus = "";
            }
        }

        void updateCumulativeOdds(int rolls) {
            cumulativeOdds.clear();
            for (QualityInfo candidate : candidates) {
                double probability = candidate.probability;
                cumulativeOdds.add(Double.isNaN(probability) ? "" : I18n.format(PREFIX + "cumulative",
                        ReforgeProbability.format(ReforgeProbability.withinRolls(probability, rolls), 1), rolls));
            }
        }
    }

    private static final class DetailScroll {
        private int offset;
        private int width;
        private FontRenderer lastFont;
        private QualityInfo lastQuality;
        private List<String> lines = Collections.emptyList();

        private int prepare(FontRenderer font, Bounds pane, QualityInfo quality) {
            int wrapWidth = Math.max(1, pane.width() - 12);
            if (lastFont != font || lastQuality != quality || width != wrapWidth) {
                lastFont = font;
                lastQuality = quality;
                width = wrapWidth;
                lines = new ArrayList<>();
                if (quality != null) {
                    for (String line : quality.lines) lines.addAll(font.listFormattedStringToWidth(line, width));
                }
            }
            return pane.visibleRows(font.FONT_HEIGHT + 2, font.FONT_HEIGHT + 7);
        }

        private static Bounds contentBounds(Bounds pane, int bottom) {
            return bottom == pane.bottom ? pane : new Bounds(pane.x, pane.y, pane.right, bottom);
        }

        void draw(FontRenderer font, Bounds pane, String title, QualityInfo quality, int bottom) {
            pane.inset();
            font.drawString(ellipsize(font, title, pane.width() - 10), pane.x + 5, pane.y + 4, TEXT);
            Bounds content = contentBounds(pane, bottom);
            int visible = prepare(font, content, quality);
            offset = clampOffset(offset, lines.size(), visible);
            int y = pane.y + font.FONT_HEIGHT + 7;
            drawLines(font, content, y, font.FONT_HEIGHT + 2, offset, lines);
            drawScrollbar(content, y, lines.size(), visible, offset);
        }

        void scroll(FontRenderer font, Bounds pane, QualityInfo quality, int bottom, int step) {
            int visible = prepare(font, contentBounds(pane, bottom), quality);
            offset = clampOffset(offset + step, lines.size(), visible);
        }
    }

    static final class Layout {
        final Bounds dialog, close, list, current, candidate, rollsInput, searchInput, targetColumn, clearTargets;
        final Bounds saveTargets, loadTargets, targetGroups, groupList, groupName, groupSaveAs, groupRename;
        final int rowHeight, cumulativeTop, candidateContentBottom;

        Layout(FontRenderer font, int width, int height) {
            int dialogWidth = Math.min(300, width - 12);
            int dialogHeight = Math.min(204, height - 12);
            int x = (width - dialogWidth) / 2, y = (height - dialogHeight) / 2;
            int right = x + dialogWidth, bottom = y + dialogHeight;
            int listRight = x + 6 + (dialogWidth - 18) / 3;
            int detailMid = (y + 24 + bottom - 6) / 2;
            dialog = new Bounds(x, y, right, bottom);
            close = new Bounds(right - 20, y + 5, right - 6, y + 19);
            int inputHeight = Math.max(16, font.FONT_HEIGHT + 6);
            searchInput = new Bounds(x + 7, bottom - 7 - inputHeight, listRight - 1, bottom - 7);
            int controlBottom = searchInput.y - 3;
            int controlTop = controlBottom - Math.max(14, font.FONT_HEIGHT + 4);
            int third = searchInput.width() / 3;
            saveTargets = new Bounds(searchInput.x, controlTop, searchInput.x + third - 1, controlBottom);
            targetGroups = new Bounds(searchInput.x + third + 1, controlTop, searchInput.right - third - 1, controlBottom);
            loadTargets = new Bounds(searchInput.right - third + 1, controlTop, searchInput.right, controlBottom);
            list = new Bounds(x + 6, y + 24, listRight, controlTop - 3);
            targetColumn = new Bounds(list.right - 17, list.y, list.right - 6, list.bottom);
            current = new Bounds(listRight + 6, y + 24, right - 6, detailMid - 3);
            candidate = new Bounds(listRight + 6, detailMid + 3, right - 6, bottom - 6);
            cumulativeTop = candidate.bottom - font.FONT_HEIGHT - 6;
            clearTargets = new Bounds(candidate.right - 16, cumulativeTop + 1, candidate.right - 3, candidate.bottom - 1);
            int inputRight = candidate.right - 5;
            int inputBottom = cumulativeTop - 1;
            int inputWidth = Math.min(candidate.width() / 2, font.getStringWidth("2147483647") + 9);
            rollsInput = new Bounds(inputRight - inputWidth, inputBottom - inputHeight, inputRight, inputBottom);
            candidateContentBottom = rollsInput.y - 4;
            rowHeight = font.FONT_HEIGHT + 3;
            int nameBottom = bottom - font.FONT_HEIGHT - 11;
            int nameTop = nameBottom - inputHeight;
            int buttonWidth = Math.min(dialogWidth / 4, 62);
            int saveLeft = right - 7 - buttonWidth;
            int renameLeft = saveLeft - 4 - buttonWidth;
            groupList = new Bounds(x + 7, list.y, right - 7, nameTop - 4);
            groupName = new Bounds(groupList.x, nameTop, renameLeft - 4, nameBottom);
            groupRename = new Bounds(renameLeft, nameTop, saveLeft - 4, nameBottom);
            groupSaveAs = new Bounds(saveLeft, nameTop, groupList.right, nameBottom);
        }
    }

    static final class Bounds {
        final int x, y, right, bottom;

        Bounds(int x, int y, int right, int bottom) {
            this.x = x;
            this.y = y;
            this.right = right;
            this.bottom = bottom;
        }

        int width() { return right - x; }
        int visibleRows(int rowHeight, int paddingTop) {
            return Math.max(0, (bottom - y - paddingTop - 2) / rowHeight);
        }
        boolean contains(int px, int py) { return px >= x && px < right && py >= y && py < bottom; }
        void fill(int color) { Gui.drawRect(x, y, right, bottom, color); }
        void inset() {
            fill(0xFFFFFFFF);
            Gui.drawRect(x, y, right - 1, bottom - 1, 0xFF888888);
            Gui.drawRect(x + 1, y + 1, right - 1, bottom - 1, CONTENT);
        }
    }
}
