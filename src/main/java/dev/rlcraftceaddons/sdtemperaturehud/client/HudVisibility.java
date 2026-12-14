/*
 * Decompiled with CFR 0.152.
 */
package dev.rlcraftceaddons.sdtemperaturehud.client;

import dev.rlcraftceaddons.sdtemperaturehud.temperature.TemperatureSnapshot;
import dev.rlcraftceaddons.sdtemperaturehud.temperature.TemperatureWarning;
import dev.rlcraftceaddons.sdtemperaturehud.temperature.TemperatureWarningLevel;

final class HudVisibility {
    private HudVisibility() {
    }

    static boolean showCompact(TemperatureSnapshot snapshot, boolean warningsOnly) {
        return !warningsOnly || snapshot.isAvailable()
                && TemperatureWarning.classifyBodyTemperature(snapshot.getBodyTemperature()) != TemperatureWarningLevel.NORMAL;
    }

    static boolean screenAllowsOverlay(boolean screenOpen, boolean chat) {
        return !screenOpen || chat;
    }

    static boolean shouldRender(boolean hasPlayer, boolean hasWorld, boolean hasPlayerController, boolean hideGui, boolean survivalOrAdventure, boolean temperatureEnabled, boolean alternateTemperatureEnabled, boolean screenOpen, boolean chat) {
        return hasPlayer && hasWorld && hasPlayerController && !hideGui && survivalOrAdventure && temperatureEnabled && alternateTemperatureEnabled && screenAllowsOverlay(screenOpen, chat);
    }

    static String compactText(String body, String trend, String target, boolean showTrend, boolean showTarget) {
        StringBuilder text = new StringBuilder(body);
        if (showTrend) {
            text.append(trend);
        }
        if (showTarget) {
            text.append(target);
        }
        return text.toString();
    }

    static boolean shouldRenderAnalysis(boolean requested, boolean dataAvailable, boolean measuredPanel) {
        return requested && dataAvailable && measuredPanel;
    }
}
