package dev.rlcraftceaddons.sdtemperaturehud.client.config;

import org.junit.Test;
import static org.junit.Assert.*;

public class SettingsScreenLayoutTest {
    @Test public void narrowerWindowKeepsContentInsideScreenMargins() {
        SettingsScreenLayout layout = SettingsScreenLayout.forScreen(280, 180);

        assertTrue(layout.left >= 8);
        assertTrue(layout.previewLeft + layout.previewWidth <= 272);
        assertTrue(layout.controlWidth - layout.labelWidth >= 40);
    }

    @Test public void shortAlertsPageRevealsDurationAbovePinnedActions() {
        SettingsScreenLayout layout = SettingsScreenLayout.forScreen(320, 210);
        int durationY = 184;
        int buttonHeight = 20;
        int scrolledDurationY = durationY - layout.maxScroll(durationY + buttonHeight);

        assertEquals(183, layout.footerY);
        assertFalse(layout.showsControl(durationY, buttonHeight));
        assertTrue(layout.showsControl(scrolledDurationY, buttonHeight));
        assertTrue(scrolledDurationY + buttonHeight < layout.footerY);
        assertTrue(layout.asideBottom + 11 < layout.footerY);
    }

    @Test public void shortListsKeepTheirPagerReachable() {
        SettingsScreenLayout layout = SettingsScreenLayout.forScreen(280, 160);
        int scrolledPagerY = layout.pagerY - layout.maxScroll(layout.pagerY + 20);

        assertEquals(1, layout.rows());
        assertTrue(layout.rowY(0) + 20 < layout.pagerY);
        assertTrue(layout.showsControl(scrolledPagerY, 20));
    }

    @Test public void tinyWindowHasRoomForTabsAndAScrollableControl() {
        SettingsScreenLayout layout = SettingsScreenLayout.forScreen(140, 120);
        int lastRowY = layout.rowY(4);

        assertTrue(layout.tabsY + 20 <= layout.subTabsY);
        assertTrue(layout.subTabsY + 20 <= layout.contentTop);
        assertTrue(layout.showsControl(layout.rowY(0), 20));
        assertTrue(layout.showsControl(lastRowY - layout.maxScroll(lastRowY + 20), 20));
        assertTrue(layout.footerY + 20 <= 120);
        assertTrue(layout.controlWidth - layout.labelWidth >= 32);
        assertTrue(layout.previewLeft + layout.previewWidth <= 140);
    }

    @Test public void controlsFitMinimumGuiWithoutCrossingFooter() {
        SettingsScreenLayout layout = SettingsScreenLayout.forScreen(320, 240);
        assertTrue(layout.left >= 0);
        assertTrue(layout.left + layout.width <= 320);
        assertTrue(layout.rows() >= 4);
        assertTrue(layout.rowY(layout.rows() - 1) + 20 < layout.footerY);
        assertEquals(0, layout.maxScroll(206));
        assertTrue(layout.controlWidth >= 140);
        assertTrue(layout.previewWidth >= 130);
    }
    @Test public void largerScreensReducePaginationInsteadOfMakingControlsHuge() {
        SettingsScreenLayout small = SettingsScreenLayout.forScreen(320, 240);
        SettingsScreenLayout large = SettingsScreenLayout.forScreen(1280, 720);
        assertTrue(large.width <= 620);
        assertTrue(large.rows() > small.rows());
        assertEquals(0, large.clampPage(5, 3));
        assertEquals(2, small.clampPage(10, 9));
    }
}

