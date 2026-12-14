package dev.rlcraftceaddons.reforgingquality;

import java.util.List;
import java.util.Locale;
import net.minecraft.util.text.TextFormatting;

final class QualitySearch {
    static String index(String name, List<String> lines) {
        String visible = query(name + "\n" + String.join("\n", lines));
        return visible.contains("攻击速度") ? visible + "\n攻速" : visible;
    }

    static String query(String text) {
        return TextFormatting.getTextWithoutFormattingCodes(text).trim().toLowerCase(Locale.ROOT);
    }
}
