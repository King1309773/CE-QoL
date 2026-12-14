package dev.rlcraftceaddons.ceqol.client;

import com.google.gson.JsonPrimitive;
import dev.rlcraftceaddons.ceqol.presets.PresetService;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

final class PresetChangesScreen extends SettingsChangesScreen {
    private static final String PREFIX = "ceqol.presets.";

    PresetChangesScreen(PresetConfigScreen parent, PresetService.ApplyPreview preview, boolean defaults) {
        this(parent, preview.changes(), tr(defaults ? "confirm_defaults" : "confirm_apply"),
                defaults ? tr("preview.count", preview.changes().size())
                        : tr("preview.named_count", preview.name(), preview.changes().size()),
                tr("preview.apply"), tr("preview.empty"), preview.changes().isEmpty() ? null : () -> parent.applyConfirmed(preview));
    }

    PresetChangesScreen(GuiScreen parent, List<PresetService.FieldChange> changes, String title,
            String subtitle, String actionLabel, String emptyLabel, Runnable confirm) {
        super(parent, format(changes), title, subtitle, actionLabel,
                I18n.format(confirm == null ? "gui.done" : "gui.cancel"), emptyLabel, confirm);
    }

    static List<Line> format(List<PresetService.FieldChange> changes) {
        List<Line> lines = new ArrayList<>();
        String previousGroup = null;
        for (PresetService.FieldChange change : changes) {
            if (!change.group.equals(previousGroup)) {
                if (previousGroup != null) lines.add(new Line("", 0));
                lines.add(new Line(tr("scope." + change.group), 0xF5D381));
                previousGroup = change.group;
            }
            lines.add(new Line(tr("preview.change", fieldLabel(change), valueLabel(change, change.before),
                    valueLabel(change, change.after)), 0xF0F0F0));
        }
        return lines;
    }

    private static String fieldLabel(PresetService.FieldChange change) {
        String key = PREFIX + "field." + change.group + "." + change.field;
        if (I18n.hasKey(key)) return I18n.format(key);
        return change.labelKey != null && I18n.hasKey(change.labelKey)
                ? I18n.format(change.labelKey) : change.field;
    }

    private static String valueLabel(PresetService.FieldChange change, JsonPrimitive value) {
        if (value.isBoolean()) return I18n.format(value.getAsBoolean() ? "options.on" : "options.off");
        if (!"temperature".equals(change.group)) return value.getAsString();
        switch (change.field) {
            case "layout.version": return tr(value.getAsInt() == 0 ? "preview.legacy" : "preview.normalized");
            case "layout.compactX":
            case "layout.compactY":
            case "layout.analysisX":
            case "layout.analysisY":
                return value.getAsBigDecimal().movePointRight(2).stripTrailingZeros().toPlainString() + "%";
            case "analysis.displayMode":
                return I18n.format("sdtemperaturehud.config.analysis_mode." + value.getAsString().toLowerCase(Locale.ROOT));
            case "theme.preset":
                return I18n.format("sdtemperaturehud.config.theme.preset." + value.getAsString().toLowerCase(Locale.ROOT));
            default: return value.getAsString();
        }
    }

    private static String tr(String key, Object... arguments) {
        return I18n.format(PREFIX + key, arguments);
    }

}
