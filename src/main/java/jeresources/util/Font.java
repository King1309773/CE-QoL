package jeresources.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

/**
 * CE QoL adaptation of JER's Font by way2muchnoise.
 * The original license is bundled in META-INF/licenses/jer/LICENSE.md.
 */
public class Font {
    public static final Font small = new Font(true);
    public static final Font normal = new Font(false);

    private final boolean unicode;

    private Font(boolean unicode) {
        this.unicode = unicode;
    }

    public void print(Object value, int x, int y) {
        print(value, x, y, 8, false);
    }

    public void print(Object value, int x, int y, int color) {
        print(value, x, y, color, false);
    }

    public void print(Object value, int x, int y, int color, boolean shadow) {
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        boolean previous = font.getUnicodeFlag();
        if (previous != unicode) font.setUnicodeFlag(unicode);
        try {
            font.drawString(String.valueOf(value), x, y, color, shadow);
        } finally {
            if (previous != unicode) font.setUnicodeFlag(previous);
        }
    }

    public int getStringWidth(String value) {
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        boolean previous = font.getUnicodeFlag();
        if (previous != unicode) font.setUnicodeFlag(unicode);
        try {
            return font.getStringWidth(value);
        } finally {
            if (previous != unicode) font.setUnicodeFlag(previous);
        }
    }
}
