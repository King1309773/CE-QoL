package dev.rlcraftceaddons.ceqol.compat.drops;

import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import dev.rlcraftceaddons.ceqol.client.ConfigConfirmScreen;
import dev.rlcraftceaddons.ceqol.compat.drops.MobDropLookupShortcut.LookupResult;
import dev.rlcraftceaddons.ceqol.compat.drops.RecentDropHistory.Entry;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

/** Reopens successful crosshair queries or local favorites in the active viewer. */
final class RecentMobDropScreen extends GuiScreen {
    private static final String TEXT = "ceqol.mob_recent.";
    private static final int BACK = 0;
    private static final int PREVIOUS = 1;
    private static final int NEXT = 2;
    private static final int RECENT = 3;
    private static final int FAVORITES = 4;
    private static final int FIRST_ROW = 10;
    private static final int FIRST_STAR = 100;
    private static final int ROW_HEIGHT = 22;
    private static final int LIST_TOP = 53;

    private final List<Entry> entries;
    private final MobDropFavoritesStore store;
    private List<Entry> favorites;
    private boolean favoritesTab;
    private boolean readFailed;
    private int page;
    private int perPage;
    private String feedback = "";

    RecentMobDropScreen(List<Entry> entries, MobDropFavoritesStore store) {
        this.entries = entries;
        this.store = store;
        try {
            favorites = store.load();
        } catch (IOException failure) {
            favorites = Collections.emptyList();
            readFailed = true;
        }
    }

    @Override
    public void initGui() {
        buttonList.clear();
        int contentWidth = Math.min(300, Math.max(1, width - 20));
        int left = (width - contentWidth) / 2;
        int footer = Math.max(0, height - 24);
        int navigationWidth = Math.min(38, contentWidth / 4);
        int backWidth = contentWidth - 2 * navigationWidth;
        addButton(new ConfigButton(BACK, left + navigationWidth, footer, backWidth, 20, I18n.format("gui.done")));

        perPage = 0;
        if (height < LIST_TOP + ROW_HEIGHT + 46 || contentWidth < 60) return;
        int tabWidth = (contentWidth - 4) / 2;
        addButton(new ConfigButton(RECENT, left, 28, tabWidth, 20, I18n.format(TEXT + "recent"))
                .selected(!favoritesTab)).enabled = favoritesTab;
        addButton(new ConfigButton(FAVORITES, left + tabWidth + 4, 28, tabWidth, 20,
                I18n.format(TEXT + "favorites")).selected(favoritesTab)).enabled = !favoritesTab;

        List<Entry> visible = visibleEntries();
        perPage = (height - LIST_TOP - 46) / ROW_HEIGHT;
        if (visible.isEmpty()) return;
        page = Math.max(0, Math.min(page, (visible.size() - 1) / perPage));
        int first = page * perPage;
        int end = Math.min(visible.size(), first + perPage);
        if (visible.size() > perPage) {
            addButton(new ConfigButton(PREVIOUS, left, footer, navigationWidth - 2, 20, "<")).enabled = first > 0;
            addButton(new ConfigButton(NEXT, left + contentWidth - navigationWidth + 2, footer,
                    navigationWidth - 2, 20, ">")).enabled = end < visible.size();
        }
        int starWidth = Math.min(24, contentWidth / 3);
        for (int i = first; i < end; i++) {
            Entry entry = visible.get(i);
            int y = LIST_TOP + (i - first) * ROW_HEIGHT;
            addButton(new ConfigButton(FIRST_ROW + i, left, y, contentWidth - starWidth - 4, 20,
                    MobDropLookupShortcut.recentName(entry)));
            addButton(new ConfigButton(FIRST_STAR + i, left + contentWidth - starWidth, y, starWidth, 20,
                    favorites.contains(entry) ? "\u2605" : "\u2606"));
        }
    }

    private List<Entry> visibleEntries() {
        return favoritesTab ? favorites : entries;
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (!button.enabled) return;
        if (button.id == BACK) {
            mc.displayGuiScreen(null);
        } else if (button.id == RECENT || button.id == FAVORITES) {
            favoritesTab = button.id == FAVORITES;
            page = 0;
            feedback = "";
            initGui();
        } else if (button.id == PREVIOUS || button.id == NEXT) {
            page += button.id == NEXT ? 1 : -1;
            feedback = "";
            initGui();
        } else if (button.id >= FIRST_STAR) {
            Entry entry = visibleEntries().get(button.id - FIRST_STAR);
            if (favorites.contains(entry)) {
                mc.displayGuiScreen(new ConfigConfirmScreen((confirmed, ignored) -> {
                    if (confirmed) updateFavorite(entry, false);
                    mc.displayGuiScreen(this);
                }, I18n.format(TEXT + "confirm_remove"), MobDropLookupShortcut.recentName(entry), 0));
            } else {
                updateFavorite(entry, true);
                initGui();
            }
        } else if (button.id >= FIRST_ROW) {
            LookupResult result = MobDropLookupShortcut.openRecent(visibleEntries().get(button.id - FIRST_ROW));
            if (result == LookupResult.OPENED) {
                feedback = "";
            } else {
                feedback = I18n.format(TEXT + (result == LookupResult.NO_PAGE ? "no_page" : "unavailable"));
            }
        }
    }

    private void updateFavorite(Entry entry, boolean save) {
        try {
            favorites = store.update(entry, save);
            readFailed = false;
            feedback = "";
        } catch (MobDropFavoritesStore.FullException full) {
            feedback = I18n.format(TEXT + "favorites_full");
        } catch (IOException failure) {
            feedback = I18n.format(TEXT + "favorites_error");
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        if (height > 40) drawCenteredString(fontRenderer, I18n.format(TEXT + "title"), width / 2, 13, 0xFFFFFF);
        if (visibleEntries().isEmpty() && perPage > 0) {
            String message = favoritesTab ? "favorites_empty" : "empty";
            drawCenteredString(fontRenderer, I18n.format(TEXT + message), width / 2, LIST_TOP + 8, 0xA0A0A0);
        }
        if ((!feedback.isEmpty() || readFailed) && perPage > 0) {
            String message = feedback.isEmpty() ? I18n.format(TEXT + "favorites_error") : feedback;
            drawCenteredString(fontRenderer, fontRenderer.trimStringToWidth(message, width - 20),
                    width / 2, height - 40, 0xFFD27F);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        for (GuiButton button : buttonList) {
            if (!button.isMouseOver()) continue;
            if (button.id >= FIRST_STAR) {
                Entry entry = visibleEntries().get(button.id - FIRST_STAR);
                String key = favorites.contains(entry) ? "remove_favorite" : "save_favorite";
                drawHoveringText(Collections.singletonList(I18n.format(TEXT + key)), mouseX, mouseY);
                break;
            }
            if (button.id >= FIRST_ROW
                    && fontRenderer.getStringWidth(button.displayString) > button.width - 8) {
                drawHoveringText(Collections.singletonList(button.displayString), mouseX, mouseY);
                break;
            }
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
