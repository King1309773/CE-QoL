package dev.rlcraftceaddons.sdtemperaturehud.client.config;

/** GUI-pixel layout shared by drawing, hit testing and pagination. */
final class SettingsScreenLayout {
    private static final int ROW_GAP = 22;
    final int left, width, controlWidth, labelWidth, previewLeft, previewWidth, footerY, pagerY;
    final int tabsY, subTabsY, contentTop, contentBottom, asideBottom;
    final boolean compactHeader;
    private final int rowTop;

    private SettingsScreenLayout(int screenWidth, int screenHeight) {
        int padding = screenWidth >= 160 ? 8 : 4;
        width = Math.min(620, Math.max(1, screenWidth - 2 * padding));
        left = (screenWidth - width) / 2;
        int columns = Math.max(0, width - 16);
        controlWidth = Math.min(250, Math.min(columns, columns / 2 + Math.max(0, 200 - width) / 5));
        labelWidth = Math.min(74, Math.min(controlWidth * 3 / 5, Math.max(0, controlWidth - 32)));
        previewLeft = left + controlWidth + 16;
        previewWidth = columns - controlWidth;
        compactHeader = screenHeight < 150;
        tabsY = compactHeader ? 15 : 42;
        subTabsY = compactHeader ? 37 : 72;
        rowTop = compactHeader ? 61 : 96;
        contentTop = rowTop - 2;
        footerY = screenHeight - (compactHeader ? 23 : 27);
        contentBottom = footerY - (compactHeader ? 3 : 5);
        asideBottom = footerY - 14;
        pagerY = Math.max(rowY(1), footerY - 26);
    }
    static SettingsScreenLayout forScreen(int width, int height) {
        return new SettingsScreenLayout(width, height);
    }
    int rows() { return Math.min(9, (pagerY - rowTop) / ROW_GAP); }
    int rowY(int index) { return rowTop + index * ROW_GAP; }
    int pageCount(int count) { return Math.max(1, (count + rows() - 1) / rows()); }
    int clampPage(int page, int count) { return Math.max(0, Math.min(pageCount(count) - 1, page)); }
    int maxScroll(int bottom) { return Math.max(0, bottom - contentBottom); }
    boolean showsControl(int y, int height) { return y >= contentTop && y + height <= contentBottom; }
}

