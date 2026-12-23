package dev.rlcraftceaddons.ceqol.client;

import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.resources.I18n;

/** Shared actions for local switch drafts. Backup and import confirmations are separate. */
final class SwitchFooter {
    static final int REVIEW = 0, BACK = 1, SAVE = 6;
    private SwitchFooter() {}

    static void add(List<GuiButton> buttons, int left, int y, int width, int height, boolean changed, String back) {
        int side = (width - 8) / 3;
        int review = width - 8 - 2 * side;
        String label = I18n.format(review < 92 ? "ceqol.features.review.short" : "ceqol.features.review.open");
        ConfigButton preview = new ConfigButton(REVIEW, left, y, review, height, label);
        ConfigButton save = new ConfigButton(SAVE, left + review + 4, y, side, height,
                I18n.format("ceqol.config.save")).primary();
        preview.enabled = save.enabled = changed;
        buttons.add(preview);
        buttons.add(save);
        buttons.add(new ConfigButton(BACK, left + width - side, y, side, height, back));
    }
}
