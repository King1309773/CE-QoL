package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.config.FeatureConfig;
import dev.rlcraftceaddons.ceqol.client.FeatureAvailability.State;
import dev.rlcraftceaddons.ceqol.client.SettingsChangesScreen.Line;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.client.config.GuiUtils;
import net.minecraftforge.fml.common.Loader;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

final class FeatureConfigScreen extends GuiScreen {
    // Display related switches together. Button IDs and search targets keep their enum ordinals.
    private static final List<Feature> FEATURES = Arrays.asList(
            Feature.QUALITY_PANEL, Feature.QUALITY_PREVIEW, Feature.QUALITY_TARGET_NOTICE, Feature.QUALITY_TARGET_PROTECTION,
            Feature.MOB_DROP_LOOKUP_SHORTCUT, Feature.SCRIPTED_DROPS, Feature.LYCANITES_DROPS, Feature.LOOT_TABLE_DROPS,
            Feature.TEMPERATURE_WARNINGS_ONLY, Feature.FISHING_ROD_ONLY,
            Feature.FISHING_WATER_HINT, Feature.FISHING_SUMMARY, Feature.TEMPERATURE_ITEM_TOOLTIP,
            Feature.RS_QUALITY_TRANSFER, Feature.CHINESE_TRANSLATIONS, Feature.FULLSCREEN_IME,
            Feature.HEI_PINYIN, Feature.HEI_COMMENTS, Feature.SETTINGS_PINYIN, Feature.SETTINGS_COMMENTS,
            Feature.HIDE_NAUSEA, Feature.HIDE_BLINDNESS, Feature.SHOW_INVISIBLE_MOBS,
            Feature.XAERO_BIOMES, Feature.EXTRA_TOOLTIPS,
            Feature.BAUBLE_REFILL, Feature.BAUBLE_REROLL, Feature.SCROLL_TOOLTIPS,
            Feature.WARN_WITHER, Feature.WARN_GORGON, Feature.WARN_ELDER,
            Feature.RAIDS_CLEANUP, Feature.CARPET_CLEANUP, Feature.NETHER_CLEANUP, Feature.MINING_RESYNC,
            Feature.LYCANITES_CHAMPIONS, Feature.LYCANITES_INFERNAL, Feature.LYCANITES_PIERCE, Feature.RAGE_FIX, Feature.SENSES_FIX, Feature.LYCANITES_INCONTROL, Feature.STALE_PACKETS, Feature.RS_GEAR, Feature.RS_HOTBAR, Feature.RS_CONFIRM,
            Feature.PERF_HUD, Feature.PERF_LOG, Feature.TILE_SCAN, Feature.PARTICLE_CAP, Feature.FAR_EFFECTS, Feature.FAR_CREATURES, Feature.FILTER_CHECK);
    private static final int CANCEL = SwitchFooter.BACK, PREVIOUS = 2, NEXT = 3, FIRST_FEATURE = 10;
    private final GuiScreen parent;
    private final Feature searchTarget;
    private boolean revealSearchTarget;
    private final FeatureConfig config = FeatureConfig.get();
    private final EnumSet<Feature> draft = config.saved();
    private final EnumMap<Feature, State> states = new EnumMap<>(Feature.class);
    private final EnumMap<Feature, String> dependencies = new EnumMap<>(Feature.class);
    private EnumSet<Feature> saved;
    private int page, rows, left, panelWidth, listTop, rowHeight;
    private boolean compact;
    private String feedback = "";

    FeatureConfigScreen(GuiScreen parent) { this(parent, null); }
    FeatureConfigScreen(GuiScreen parent, Feature searchTarget) {
        this.parent = parent;
        this.searchTarget = searchTarget;
        revealSearchTarget = searchTarget != null;
    }

    private static String tr(String key, Object... arguments) {
        return I18n.format("ceqol.features." + key, arguments);
    }

    @Override public void initGui() {
        buttonList.clear();
        saved = config.saved();
        compact = width < 155 || height < 115;
        panelWidth = Math.max(1, Math.min(440, width - 20));
        left = (width - panelWidth) / 2;
        int footer = Math.max(0, height - 23);
        if (compact) {
            addButton(new ConfigButton(CANCEL, left, footer, panelWidth, 19, I18n.format("gui.cancel")));
            return;
        }
        listTop = height >= 155 ? 42 : 30;
        rowHeight = panelWidth >= 304 ? 26 : 30;
        rows = Math.min(8, Math.max(1, (height - 53 - listTop) / rowHeight));
        if (revealSearchTarget) {
            page = 0;
            while (page + 1 < pages() && start(page + 1) <= FEATURES.indexOf(searchTarget)) page++;
        }
        page = Math.min(page, pages() - 1);
        SwitchFooter.add(buttonList, left, footer, panelWidth, 19, !draft.equals(saved), I18n.format("gui.cancel"));
        if (pages() > 1) {
            addButton(new ConfigButton(PREVIOUS, left, height - 53, 26, 16, "<")).enabled = page > 0;
            addButton(new ConfigButton(NEXT, left + panelWidth - 26, height - 53, 26, 16, ">")).enabled = page + 1 < pages();
        }
        for (int row = 0; row < rowCount(); row++) {
            Feature feature = FEATURES.get(start(page) + row);
            boolean on = draft.contains(feature);
            addButton(new ConfigButton(FIRST_FEATURE + feature.ordinal(), left + panelWidth - 52,
                    listTop + row * rowHeight + (rowHeight - 20) / 2,
                    48, 19, switchLabel(on)).toggle(on));
        }
        if (searchTarget != null) ConfigButton.highlight(buttonList, FIRST_FEATURE + searchTarget.ordinal());
        boolean multiplayer = mc.world != null && !mc.isSingleplayer();
        boolean chinese = "zh_cn".equals(mc.getLanguageManager().getCurrentLanguage().getLanguageCode());
        boolean dropsHidden = Loader.isModLoaded("jeresources") && jeresources.config.Settings.hiddenCategories != null
                && Arrays.asList(jeresources.config.Settings.hiddenCategories).contains("mob");
        for (Feature feature : FEATURES) {
            String dependency = FeatureAvailability.requirement(feature);
            dependencies.put(feature, dependency);
            states.put(feature, FeatureAvailability.runtime(feature, feature.enabled(), saved.contains(feature),
                    !dependency.isEmpty(), multiplayer, chinese, dropsHidden));
        }
    }

    private static String switchLabel(boolean on) { return I18n.format(on ? "options.on" : "options.off"); }

    private int pages() { return (FEATURES.size() + rows - 1) / rows; }

    // Avoid a single switch on the last page in short windows.
    private int start(int index) {
        if (index == pages()-1 && rows >= 3 && FEATURES.size()%rows==1) return FEATURES.size()-3;
        return index * rows;
    }

    private int rowCount() {
        return (page + 1 == pages() ? FEATURES.size() : start(page + 1)) - start(page);
    }

    private void drawFeature(Feature feature, int y, boolean hovered) {
        State state = states.get(feature);
        boolean changed = draft.contains(feature) != saved.contains(feature);
        boolean stacked = panelWidth < 304;
        int available = panelWidth - 65;
        drawRect(left, y, left + panelWidth, y + rowHeight - 2, hovered ? 0x77555575 : 0x60000000);
        if (changed) drawRect(left, y, left + 2, y + rowHeight - 2, 0xFFF2CD8C);
        String status = changed ? tr("pending") : state == State.ENABLED || state == State.DISABLED
                ? "" : tr("state." + state.key);
        int centerY = y + (rowHeight - 2 - fontRenderer.FONT_HEIGHT) / 2;
        if (!status.isEmpty()) {
            status = ConfigButton.fit(fontRenderer, status, stacked ? available : available / 2);
            int size = fontRenderer.getStringWidth(status);
            drawString(fontRenderer, status, stacked ? left + 6 : left + 6 + available - size,
                    stacked ? y + 16 : centerY, changed ? 0xF2CD8C : state.color);
            if (!stacked) available -= size + 8;
        }
        drawString(fontRenderer, SettingLabel.fit(fontRenderer, available, tr(feature.key), SettingLabel.source(feature)), left + 6,
                stacked && !status.isEmpty() ? y + 4 : centerY, 0xF3F7F6);
    }

    @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer, ConfigButton.fit(fontRenderer, tr("title"), panelWidth),
                width / 2, 10, 0xF3F7F6);
        Feature hovered = null;
        if (!compact) {
            if (listTop > 30) {
                drawCenteredString(fontRenderer, ConfigButton.fit(fontRenderer, tr("first_use"), panelWidth),
                        width / 2, 26, 0xCCCCCC);
            }
            for (int row = 0; row < rowCount(); row++) {
                Feature feature = FEATURES.get(start(page) + row);
                int y = listTop + row * rowHeight;
                if (mouseX >= left && mouseX < left + panelWidth && mouseY >= y && mouseY < y + rowHeight - 2) hovered = feature;
                drawFeature(feature, y, hovered == feature);
            }
            if (pages() > 1) drawCenteredString(fontRenderer, tr("page", page + 1, pages()),
                    width / 2, height - 49, 0xDDDDDD);
            drawCenteredString(fontRenderer, ConfigButton.fit(fontRenderer, status(), panelWidth),
                    width / 2, height - 33, feedback.isEmpty() ? 0xDDDDDD : 0xFF9B8A);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (hovered != null) {
            List<String> tip=description(hovered,states.get(hovered),dependencies.get(hovered),
                    saved.contains(hovered),draft.contains(hovered)!=saved.contains(hovered));
            GuiUtils.drawHoveringText(ItemStack.EMPTY, tip,
                    mouseX, mouseY, width, height, Math.min(245, width - 12), fontRenderer);
        }
    }

    static List<String> description(Feature hovered,State state,String dependency,boolean stored,boolean changed) {
        List<String> tip = new ArrayList<>();
        tip.add(SettingLabel.full(tr(hovered.key), SettingLabel.source(hovered)));
        tip.add(tr(hovered.key + ".help"));
        if (hovered == Feature.SETTINGS_PINYIN
                || hovered == Feature.SETTINGS_COMMENTS
                || hovered == Feature.HIDE_NAUSEA
                || hovered == Feature.HIDE_BLINDNESS
                || hovered == Feature.SHOW_INVISIBLE_MOBS
                || hovered == Feature.XAERO_BIOMES
                || hovered == Feature.EXTRA_TOOLTIPS) tip.add(tr("debrisNote"));
        if (hovered==Feature.BAUBLE_REFILL || hovered==Feature.BAUBLE_REROLL) tip.add(tr("baubleNote"));
        if (hovered==Feature.SCROLL_TOOLTIPS) tip.add(tr("blueNote"));
        if (hovered==Feature.WARN_WITHER || hovered==Feature.WARN_GORGON || hovered==Feature.WARN_ELDER)
            tip.add(tr("spawnerNote",dev.rlcraftceaddons.ceqol.client.tools.ToolSettings.highlightRange()));
        tip.add(tr("defaults", switchLabel(hovered.defaultEnabled)));
        if (state != State.ENABLED && state != State.DISABLED) tip.add(tr("state." + state.key));
        tip.add(tr(timing(hovered)));
        if (state == State.MISSING || state == State.INCOMPATIBLE) tip.add(tr(FeatureAvailability.detail(state), dependency));
        if (state == State.JER_HIDDEN) tip.add(tr("state.jer_hidden_detail"));
        if (hovered.restart && hovered.enabled() != stored) {
            tip.add(tr("state.restart_detail", switchLabel(hovered.enabled()), switchLabel(stored)));
        }
        if (changed) {
            tip.add(tr("state.draft", switchLabel(stored)));
        }
        return tip;
    }

    private String status() {
        if (!feedback.isEmpty()) return feedback;
        if (!draft.equals(saved)) return tr("draft_hint");
        for (Feature feature : FEATURES) {
            if (feature.restart && saved.contains(feature) != feature.enabled()) return tr("restart_pending");
        }
        return listTop > 30 ? "" : tr("hint");
    }

    static String timing(Feature feature) {
        if (feature.restart) return "restart";
        return feature == Feature.RS_QUALITY_TRANSFER || feature == Feature.RS_GEAR || feature == Feature.RS_HOTBAR ? "rs_scope" : "live";
    }

    private void review() {
        EnumSet<Feature> before = saved.clone();
        EnumSet<Feature> after = draft.clone();
        List<Line> content = new ArrayList<>();
        int count = 0;
        for (Feature feature : FEATURES) {
            boolean wasOn = before.contains(feature), nowOn = after.contains(feature);
            if (wasOn == nowOn) continue;
            count++;
            content.add(new Line(tr("review.change", tr(feature.key), switchLabel(wasOn), switchLabel(nowOn)), 0xF3F7F6));
            boolean cancelsRestart = feature.restart && nowOn == feature.enabled();
            content.add(new Line(tr(cancelsRestart ? "review.cancel_restart" : timing(feature)),
                    feature.restart ? 0xF2CD8C : 0xBFD3D4));
            String dependency = dependencies.get(feature);
            if (dependency != null && !dependency.isEmpty()) {
                content.add(new Line(tr(FeatureAvailability.detail(states.get(feature)), dependency), 0xFFC3A0));
            }
        }
        if (count == 0) {
            initGui();
            return;
        }
        mc.displayGuiScreen(new SettingsChangesScreen(this, content, tr("review.title"),
                tr("review.count", count), I18n.format("ceqol.config.save"), tr("review.back"),
                "", () -> confirm(before, after)));
    }

    private void confirm(EnumSet<Feature> before, EnumSet<Feature> after) {
        try {
            if (config.saveIfUnchanged(before, after)) {
                java.util.List<SettingsSearch.Entry> updated=new java.util.ArrayList<>();
                for(SettingsSearch.Entry entry:SettingsSearch.Entry.values())
                    if(entry.feature!=null && before.contains(entry.feature)!=after.contains(entry.feature)) updated.add(entry);
                NavigationState.record(updated);
                mc.displayGuiScreen(parent);
                return;
            }
            feedback = tr("review.stale");
        } catch (IOException | RuntimeException failure) {
            feedback = I18n.format("ceqol.config.save_failed");
        }
        mc.displayGuiScreen(this);
    }

    @Override protected void actionPerformed(GuiButton button) {
        if (!button.enabled) return;
        switch (button.id) {
            case SwitchFooter.REVIEW: review(); break;
            case SwitchFooter.SAVE: confirm(saved.clone(), draft.clone()); break;
            case CANCEL: mc.displayGuiScreen(parent); break;
            case PREVIOUS: turn(-1); break;
            case NEXT: turn(1); break;
            default:
                Feature feature = Feature.values()[button.id - FIRST_FEATURE];
                if (!draft.remove(feature)) draft.add(feature);
                feedback = "";
                initGui();
                break;
        }
    }

    private void turn(int direction) {
        if (compact) return;
        int next = Math.max(0, Math.min(pages() - 1, page + direction));
        if (page != next) {
            revealSearchTarget = false;
            page = next;
            initGui();
        }
    }

    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) turn(wheel > 0 ? -1 : 1);
    }

    @Override protected void keyTyped(char character, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else if (key == Keyboard.KEY_NEXT) turn(1);
        else if (key == Keyboard.KEY_PRIOR) turn(-1);
        else super.keyTyped(character, key);
    }
}
