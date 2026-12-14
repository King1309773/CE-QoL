package dev.rlcraftceaddons.visualcontrols.client;

import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfile;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfilePlan;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfilePlan.Change;
import dev.rlcraftceaddons.visualcontrols.binding.BindingProfilePlan.Conflict;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** Edits a pending application without touching either the live keys or the saved profile. */
final class BindingProfileConflictsScreen extends GuiScreen {
    private static final int BACK = 0, KEEP = 1, RECORD = 2, PREVIOUS = 3, NEXT = 4, FIRST_ROW = 10;
    private static final int ROW_TOP = 52, ROW_HEIGHT = 21;
    private final BindingProfile draft;
    private final Consumer<BindingProfile> review;
    private final List<Change> changes = new ArrayList<>();
    private final CaptureSession capture = new CaptureSession();
    private final List<ConfigButton> rowButtons = new ArrayList<>();
    private GuiButton keep, record, previous, next;
    private int panelWidth, rows, page;
    private Change selected;
    private boolean compact;

    BindingProfileConflictsScreen(BindingProfile draft, BindingProfilePlan plan, Consumer<BindingProfile> review) {
        this.draft = draft;
        this.review = review;
        Set<KeyBinding> affected = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Conflict conflict : plan.conflicts) {
            affected.add(conflict.first);
            affected.add(conflict.second);
        }
        for (Change change : plan.changes) {
            if (affected.contains(change.binding)) changes.add(change);
        }
        if (!changes.isEmpty()) selected = changes.get(0);
    }

    private static String tr(String key, Object... args) {
        return VisualControlsScreen.tr("profiles.resolve." + key, args);
    }

    @Override public void initGui() {
        buttonList.clear();
        rowButtons.clear();
        panelWidth = Math.max(1, Math.min(380, width - 24));
        int left = (width - panelWidth) / 2;
        int footer = Math.max(0, height - 24);
        compact = width < 160 || height < 130;
        if (compact) {
            capture.cancel();
            addButton(new ConfigButton(BACK, left, footer, panelWidth, 20, I18n.format("gui.back")));
            return;
        }
        int buttonWidth = (panelWidth - 8) / 3;
        addButton(new ConfigButton(BACK, left + panelWidth - buttonWidth, footer, buttonWidth, 20,
                I18n.format("gui.back")));
        keep = addButton(new ConfigButton(KEEP, left, footer, buttonWidth, 20, tr("keep")));
        record = addButton(new ConfigButton(RECORD, left + (panelWidth - buttonWidth) / 2, footer,
                buttonWidth, 20, tr("record")).primary());
        previous = addButton(new ConfigButton(PREVIOUS, left, footer - 21, 24, 17, "<"));
        next = addButton(new ConfigButton(NEXT, left + panelWidth - 24, footer - 21, 24, 17, ">"));
        rows = Math.max(1, Math.min(changes.size(), (footer - 24 - ROW_TOP) / ROW_HEIGHT));
        for (int i = 0; i < rows; i++) {
            rowButtons.add(addButton(new ConfigButton(FIRST_ROW + i, left, ROW_TOP + i * ROW_HEIGHT,
                    panelWidth, ROW_HEIGHT - 2, "")));
        }
        setPage(page);
    }

    private int pageCount() { return Math.max(1, (changes.size() + rows - 1) / rows); }

    private void setPage(int requested) {
        page = Math.max(0, Math.min(requested, pageCount() - 1));
        previous.visible = next.visible = pageCount() > 1;
        previous.enabled = page > 0;
        next.enabled = page + 1 < pageCount();
        keep.enabled = record.enabled = selected != null;
        for (int i = 0; i < rows; i++) {
            int index = page * rows + i;
            ConfigButton button = rowButtons.get(i);
            button.visible = button.enabled = index < changes.size();
            if (button.visible) {
                Change change = changes.get(index);
                button.displayString = VisualControlsScreen.tr("profiles.review.change", name(change),
                        change.previousModifier.getLocalizedComboName(change.previousCode),
                        change.nextModifier.getLocalizedComboName(change.nextCode));
                button.selected(change == selected);
            }
        }
    }

    private static String name(Change change) { return I18n.format(change.binding.getKeyDescription()); }

    @Override public void drawScreen(int x, int y, float partialTicks) {
        drawDefaultBackground();
        if (height >= 38) drawCenteredString(fontRenderer, fontRenderer.trimStringToWidth(tr("title"), panelWidth),
                width / 2, 10, 0xFFFFFF);
        if (height >= 72) {
            if (compact) {
                drawHint(I18n.format("ceqol.config.window_small"), 29, 0xDDDDDD);
            } else if (capture.isRecording()) {
                drawHint(name(selected), 25, 0xFFD180);
                drawHint(tr("recording_hint"), 38, 0xDDDDDD);
            } else {
                drawHint(tr("hint"), 25, 0xDDDDDD);
                drawHint(tr("hint_preview"), 38, 0xBEBEBE);
            }
        }
        if (!compact && pageCount() > 1) drawCenteredString(fontRenderer,
                I18n.format("ceqol.presets.preview.page", page + 1, pageCount()), width / 2, height - 40, 0xCCCCCC);
        super.drawScreen(x, y, partialTicks);
    }

    private void drawHint(String text, int y, int color) {
        drawCenteredString(fontRenderer, fontRenderer.trimStringToWidth(text, panelWidth), width / 2, y, color);
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (!button.enabled) return;
        switch (button.id) {
            case BACK: review.accept(draft); break;
            case KEEP: review.accept(draft.withBinding(selected.id, null)); break;
            case RECORD: capture.begin(); break;
            case PREVIOUS: setPage(page - 1); break;
            case NEXT: setPage(page + 1); break;
            default:
                selected = changes.get(page * rows + button.id - FIRST_ROW);
                setPage(page);
        }
    }

    @Override protected void keyTyped(char character, int code) throws IOException {
        if (capture.isRecording()) finishCapture(capture.keyDown(code, KeyModifier.getActiveModifier()));
        else if (code == Keyboard.KEY_ESCAPE) {
            if (!Keyboard.isRepeatEvent()) review.accept(draft);
        } else if (!compact && (code == Keyboard.KEY_NEXT || code == Keyboard.KEY_PRIOR)) {
            setPage(page + (code == Keyboard.KEY_NEXT ? 1 : -1));
        } else super.keyTyped(character, code);
    }

    @Override public void handleKeyboardInput() throws IOException {
        if (capture.isRecording()) {
            keyHandled = true;
            int code = Keyboard.getEventKey();
            finishCapture(Keyboard.getEventKeyState() ? capture.keyDown(code, KeyModifier.getActiveModifier()) : capture.keyUp(code));
        } else super.handleKeyboardInput();
    }

    @Override protected void mouseClicked(int x, int y, int button) throws IOException {
        if (capture.isRecording()) {
            mouseHandled = true;
            finishCapture(capture.mouseDown(button, KeyModifier.getActiveModifier()));
        } else super.mouseClicked(x, y, button);
    }

    @Override public void handleMouseInput() throws IOException {
        boolean recording = capture.isRecording();
        super.handleMouseInput();
        if (!recording && !capture.isRecording() && !compact && Mouse.getEventDWheel() != 0) {
            setPage(page + (Mouse.getEventDWheel() < 0 ? 1 : -1));
        }
    }

    private void finishCapture(CaptureSession.Result result) {
        if (result.kind == CaptureSession.Kind.APPLY) {
            review.accept(draft.withBinding(selected.id, new BindingProfile.Value(result.keyCode, result.modifier)));
        }
    }
}
