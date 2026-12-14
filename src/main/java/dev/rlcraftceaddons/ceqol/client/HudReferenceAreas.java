package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.sdtemperaturehud.client.layout.HudBounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.fml.common.Loader;

/** Read-only estimates used while editing. Never loads chunks or changes external HUD positions. */
final class HudReferenceAreas {
    final String key;
    final HudBounds bounds;

    private HudReferenceAreas(String key, HudBounds bounds) {
        this.key = key;
        this.bounds = bounds;
    }

    static List<HudReferenceAreas> read(Minecraft mc, int width, int height) {
        List<HudReferenceAreas> areas = new ArrayList<>(3);
        boolean example = mc.world == null || mc.player == null;
        int bars = example ? 52 : Math.max(42, Math.max(GuiIngameForge.left_height, GuiIngameForge.right_height));
        bars = Math.min(bars, height);
        areas.add(new HudReferenceAreas("bars", new HudBounds(width / 2 - 92, height - bars, 184, bars)));
        if (example) {
            int side = Math.min(94, Math.min(width / 4, height / 3));
            areas.add(new HudReferenceAreas("map", new HudBounds(width - side - 4, 4, side, side)));
            areas.add(new HudReferenceAreas("scores", new HudBounds(width - 78, height / 2 - 24, 78, 48)));
        } else {
            HudBounds sidebar = sidebar(mc, width, height);
            if (sidebar != null) areas.add(new HudReferenceAreas("scores", sidebar));
            if (Loader.isModLoaded("xaerominimap")) {
                try {
                    HudBounds map = Xaero.bounds(mc, width, height);
                    if (map != null) areas.add(new HudReferenceAreas("map", map));
                } catch (LinkageError | RuntimeException unavailable) {
                    // An unsupported Xaero build must not prevent editing the other panels.
                }
            }
        }
        return areas;
    }

    private static HudBounds sidebar(Minecraft mc, int width, int height) {
        Scoreboard scores = mc.world.getScoreboard();
        ScorePlayerTeam team = scores.getPlayersTeam(mc.player.getName());
        int color = team == null ? -1 : team.getColor().getColorIndex();
        ScoreObjective objective = color < 0 ? null : scores.getObjectiveInDisplaySlot(3 + color);
        if (objective == null) objective = scores.getObjectiveInDisplaySlot(1);
        if (objective == null) return null;
        List<Score> rows = new ArrayList<>();
        for (Score score : scores.getSortedScores(objective)) {
            String name = score.getPlayerName();
            if (name != null && !name.startsWith("#")) rows.add(score);
        }
        if (rows.isEmpty()) return null;
        FontRenderer font = mc.fontRenderer;
        int widest = font.getStringWidth(objective.getDisplayName());
        for (int i = Math.max(0, rows.size() - 15); i < rows.size(); i++) {
            Score score = rows.get(i);
            String name = score.getPlayerName();
            String label = ScorePlayerTeam.formatPlayerName(scores.getPlayersTeam(name), name);
            widest = Math.max(widest, font.getStringWidth(label + ": " + score.getScorePoints()));
        }
        int body = Math.min(15, rows.size()) * font.FONT_HEIGHT;
        int bottom = height / 2 + body / 3;
        int h = body + font.FONT_HEIGHT + 2;
        return new HudBounds(width - widest - 4, bottom - h, widest + 4, h);
    }

    // Keep references to optional Xaero types out of the editor and its vanilla path.
    private static final class Xaero {
        static HudBounds bounds(Minecraft mc, int width, int height) {
            xaero.hud.minimap.module.MinimapSession session =
                    xaero.hud.minimap.BuiltInHudModules.MINIMAP.getCurrentSession();
            if (session == null || !session.isActive()) return null;
            double scale = new ScaledResolution(mc).getScaleFactor();
            int w = session.getWidth(scale), h = session.getHeight(scale);
            if (w <= 0 || h <= 0) return null;
            xaero.hud.pushbox.PushboxHandler.State last = session.getModule().getPushState();
            if (last != null && last.w == w && last.h == h && last.x >= 0 && last.y >= 0
                    && last.x + w <= width && last.y + h <= height) {
                return new HudBounds(last.x, last.y, w, h);
            }
            return new HudBounds(session.getEffectiveX(width, scale), session.getEffectiveY(height, scale), w, h);
        }
    }
}
