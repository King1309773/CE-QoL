package dev.rlcraftceaddons.ceqol.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** Shared confirmation view for reviewing settings before committing them. */
public class SettingsChangesScreen extends GuiScreen {
    private static final int CONTENT_TOP = 45;
    private final GuiScreen parent;
    private final List<Line> content;
    private final String title, subtitle, actionLabel, backLabel, emptyLabel;
    private final Runnable confirm;
    private final String secondaryLabel;
    private final Runnable secondary;
    private final List<Line> lines = new ArrayList<>();
    private GuiButton previous, next;
    private int left, panelWidth, contentTop, rowHeight, rows, page;
    private boolean small;

    public SettingsChangesScreen(GuiScreen parent, List<Line> content, String title, String subtitle,
            String actionLabel, String backLabel, String emptyLabel, Runnable confirm) {
        this(parent, content, title, subtitle, actionLabel, backLabel, emptyLabel, confirm, "", null);
    }

    public SettingsChangesScreen(GuiScreen parent, List<Line> content, String title, String subtitle,
            String actionLabel, String backLabel, String emptyLabel, Runnable confirm,
            String secondaryLabel, Runnable secondary) {
        this.parent = parent;
        this.content = content;
        this.title = title;
        this.subtitle = subtitle;
        this.actionLabel = actionLabel;
        this.backLabel = backLabel;
        this.emptyLabel = emptyLabel;
        this.confirm = confirm;
        this.secondaryLabel = secondaryLabel;
        this.secondary = secondary;
    }

    public static SettingsChangesScreen guide(GuiScreen parent, List<Line> content, String title) {
        return new SettingsChangesScreen(parent, content, title, "", null, I18n.format("gui.back"), "", null);
    }

    @Override public void initGui() {
        buttonList.clear();
        lines.clear();
        boolean guide = actionLabel == null;
        small = guide ? width < 148 || height < 90 : width < 160 || height < 112;
        panelWidth = Math.max(1, Math.min(380, width - 24));
        left = (width - panelWidth) / 2;
        int footer = Math.max(0, height - 24);
        if (small) {
            addButton(new ConfigButton(1, left, footer, panelWidth, 20, guide ? backLabel : I18n.format("gui.cancel")));
            return;
        }
        contentTop = guide ? (height < 112 ? 24 : 30) : CONTENT_TOP;
        rowHeight = fontRenderer.FONT_HEIGHT + 3;
        rows = Math.max(1, (height - 48 - contentTop - 8) / rowHeight);
        for (Line line : content) addLine(line.text, line.color);
        if (lines.isEmpty()) addLine(emptyLabel, 0xD0D0D0);
        int buttonWidth = guide ? panelWidth : secondary == null ? (panelWidth - 6) / 2 : (panelWidth - 12) / 3;
        if (!guide) {
            GuiButton apply = addButton(new ConfigButton(0, left, footer, buttonWidth, 20, actionLabel).primary());
            apply.enabled = confirm != null;
        }
        if (secondary != null) {
            addButton(new ConfigButton(4, left + (panelWidth - buttonWidth) / 2, footer, buttonWidth, 20, secondaryLabel));
        }
        addButton(new ConfigButton(1, left + panelWidth - buttonWidth, footer, buttonWidth, 20,
                backLabel));
        previous = addButton(new ConfigButton(2, left, footer - 22, 24, 18, "<"));
        next = addButton(new ConfigButton(3, left + panelWidth - 24, footer - 22, 24, 18, ">"));
        setPage(page);
    }

    @Override public void drawScreen(int x, int y, float partialTicks) {
        drawDefaultBackground();
        if (height >= 40) drawCenteredString(fontRenderer, trim(title), width / 2, 10, 0xFFFFFF);
        if (small) {
            if (height >= 80) drawCenteredString(fontRenderer, trim(I18n.format("ceqol.config.window_small")),
                    width / 2, 30, 0xDDDDDD);
        } else {
            if (!subtitle.isEmpty()) drawCenteredString(fontRenderer, trim(subtitle), width / 2, 27, 0xD0D0D0);
            drawRect(left, contentTop, left + panelWidth, height - 48, 0xB0101010);
            int start = page * rows;
            for (int i = 0; i < rows && start + i < lines.size(); i++) {
                Line line = lines.get(start + i);
                drawString(fontRenderer, line.text, left + 8, contentTop + 5 + i * rowHeight, line.color);
            }
            if (pageCount() > 1) drawCenteredString(fontRenderer, I18n.format("ceqol.presets.preview.page", page + 1, pageCount()),
                    width / 2, height - 41, 0xCCCCCC);
        }
        super.drawScreen(x, y, partialTicks);
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (!button.enabled) return;
        switch (button.id) {
            case 0: if (confirm != null) confirm.run(); break;
            case 1: mc.displayGuiScreen(parent); break;
            case 2: setPage(page - 1); break;
            case 3: setPage(page + 1); break;
            case 4: if (secondary != null) secondary.run(); break;
            default: break;
        }
    }

    @Override protected void keyTyped(char character, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else if (!small && (key == Keyboard.KEY_NEXT || key == Keyboard.KEY_DOWN)) setPage(page + 1);
        else if (!small && (key == Keyboard.KEY_PRIOR || key == Keyboard.KEY_UP)) setPage(page - 1);
        else super.keyTyped(character, key);
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (!small && wheel != 0) setPage(page + (wheel < 0 ? 1 : -1));
    }

    void actionFeedback(String text) {
        for(GuiButton button:buttonList) if(button.id==0) button.displayString=text;
    }

    private void addLine(String text, int color) {
        for (String line : fontRenderer.listFormattedStringToWidth(text, panelWidth - 16)) {
            lines.add(new Line(line, color));
        }
    }

    private int pageCount() {
        return Math.max(1, (lines.size() + rows - 1) / rows);
    }

    private void setPage(int page) {
        int count = pageCount();
        this.page = Math.max(0, Math.min(page, count - 1));
        previous.visible = next.visible = count > 1;
        previous.enabled = this.page > 0;
        next.enabled = this.page + 1 < count;
    }

    private String trim(String text) {
        return fontRenderer.trimStringToWidth(text, panelWidth);
    }

    public static final class Line {
        final String text;
        final int color;

        public Line(String text, int color) {
            this.text = text;
            this.color = color;
        }
    }
}
