package dev.rlcraftceaddons.ceqol.client;

import com.northwestwind.forgeautofish.AutoFishSettings;
import com.northwestwind.forgeautofish.keybind.KeyBinds;
import dev.rlcraftceaddons.ceqol.config.AutoFishConfig;
import dev.rlcraftceaddons.visualcontrols.client.VisualControlsScreen;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyModifier;
import org.lwjgl.input.Keyboard;

/** Working copy survives resizing and opening the binding editor. */
public final class AutoFishConfigScreen extends GuiScreen {
    static final int REEL_LIMIT_READOUT = 31;
    private static final int GUIDE = 12, START_TOP = 24, ROW_GAP = 3, GROUP_GAP = 6;
    private final GuiScreen parent;
    private final int searchTarget;
    private boolean status = AutoFishSettings.showStatus, protect = AutoFishSettings.protectRod, failed;
    private int reserve = AutoFishSettings.durabilityReserve, x = AutoFishSettings.hudX, bottom = AutoFishSettings.hudBottom;
    private int reelLimit = AutoFishSettings.confirmedReelLimit;
    private List<String> startLines = Collections.emptyList();
    private int panelWidth, panelLeft, footerY, lineHeight, stopTop, displayTop;
    private boolean compact, showSections, splitOffsets, advanced;
    private int top;

    public AutoFishConfigScreen(GuiScreen parent) { this(parent, -1); }
    AutoFishConfigScreen(GuiScreen parent, int searchTarget) {
        this.parent = parent;
        this.searchTarget = searchTarget;
        advanced=searchTarget==REEL_LIMIT_READOUT;
    }

    private static String tr(String key, Object... args) {
        return I18n.format("ceqol.fishing.config." + key, args);
    }

    private static String state(boolean value) {
        return I18n.format(value ? "options.on" : "options.off");
    }

    private static String startHint() {
        KeyBinding binding = KeyBinds.autofish;
        if (binding == null || binding.getKeyCode() == 0) return tr("unbound");
        String key = binding.getKeyCode() == Keyboard.KEY_BACKSLASH && binding.getKeyModifier() == KeyModifier.NONE
                ? tr("backslash") : binding.getDisplayName();
        return tr("start", key);
    }

    @Override public void initGui() {
        buttonList.clear();
        top = Math.max(0, (height - 246) / 2);
        panelWidth = Math.max(1, Math.min(344, width - 24));
        panelLeft = (width - panelWidth) / 2;
        lineHeight = fontRenderer.FONT_HEIGHT + 2;
        startLines = width >= 160 ? fontRenderer.listFormattedStringToWidth(startHint(), panelWidth) : Collections.emptyList();
        stopTop = top + START_TOP + startLines.size() * lineHeight + 5;
        int footerHeight = Math.max(1, Math.min(height, 20));
        footerY = Math.max(0, height - top - footerHeight - 4);
        int available = footerY - stopTop - 5;
        int minRows = 6 * 14 + 5 * ROW_GAP;
        compact = width < 160 || available < minRows;
        if (compact) {
            boolean guideFits = width >= 160 && height >= 112;
            int half = (panelWidth - 4) / 2;
            if (guideFits) addButton(new ConfigButton(GUIDE, panelLeft, footerY, half, footerHeight, tr("guide")));
            int cancelX = guideFits ? panelLeft + half + 4 : panelLeft;
            addButton(new ConfigButton(9, cancelX, footerY, panelLeft + panelWidth - cancelX,
                    footerHeight, I18n.format("gui.cancel")));
            return;
        }

        int groupHeight = lineHeight + 1;
        int sectionSpacing = 2 * groupHeight + GROUP_GAP + 4 * ROW_GAP;
        showSections = available >= 6 * 14 + sectionSpacing;
        int rowHeight = Math.min(20, (available - (showSections ? sectionSpacing : 5 * ROW_GAP)) / 6);
        int step = rowHeight + ROW_GAP;
        int stopRows = stopTop + (showSections ? groupHeight : 0);
        displayTop = stopRows + 3 * step + (showSections ? GROUP_GAP - ROW_GAP : 0);
        int displayRows = displayTop + (showSections ? groupHeight : 0);
        int right = panelLeft + panelWidth;
        int half = (panelWidth - 4) / 2;
        addButton(new ConfigButton(2, panelLeft, stopRows, panelWidth, rowHeight, tr("protect", state(protect))).toggle(protect));
        addNumberRow(3, 30, 4, stopRows + step, rowHeight, tr("reserve", reserve));
        if(!advanced) addButton(new ConfigButton(99,panelLeft,stopRows+2*step,panelWidth,rowHeight,I18n.format("ceqol.nav.advanced")));
        else addNumberRow(10, REEL_LIMIT_READOUT, 11, stopRows + 2 * step, rowHeight,
                tr("reel_limit", reelLimit == 0 ? tr("unlimited") : reelLimit));
        addButton(new ConfigButton(1, panelLeft, displayRows, panelWidth, rowHeight, tr("status", state(status))).toggle(status));
        splitOffsets = half >= 114;
        if(advanced) {
            addOffset(5, panelLeft, displayRows + step, half, rowHeight, tr("left", x));
            addOffset(6, right - half, displayRows + step, half, rowHeight, tr("up", bottom));
            addButton(new ConfigButton(99, panelLeft, displayRows + 2 * step, half, rowHeight, I18n.format("ceqol.nav.basic")));
            addButton(new ConfigButton(8, right - half, displayRows + 2 * step, half, rowHeight, tr("position_reset")));
        } else {
            addButton(new ConfigButton(7,panelLeft,displayRows+step,panelWidth,rowHeight,tr("keys")))
                    .packedFGColour=KeyBinds.autofish!=null && KeyBinds.autofish.getKeyCode()==0?0xffd073:0xdddddd;
        }

        int third = (panelWidth - 8) / 3;
        addButton(new ConfigButton(0, panelLeft, footerY, third, footerHeight, I18n.format("ceqol.config.save")).primary());
        addButton(new ConfigButton(GUIDE, panelLeft + third + 4, footerY, third, footerHeight, tr("guide")));
        int cancelX = panelLeft + 2 * (third + 4);
        addButton(new ConfigButton(9, cancelX, footerY, right - cancelX, footerHeight, I18n.format("gui.cancel")));
        ConfigButton.highlight(buttonList, searchTarget);
    }

    private void addOffset(int id, int left, int y, int width, int height, String label) {
        if (!splitOffsets) {
            addButton(new ConfigButton(id, left, y, width, height, label));
            return;
        }
        addButton(new ConfigButton(id + 8, left, y, 18, height, "-"));
        addButton(new ConfigButton(id + 27, left + 20, y, width - 40, height, label).readout());
        addButton(new ConfigButton(id, left + width - 18, y, 18, height, "+"));
    }

    private void addNumberRow(int minus, int value, int plus, int y, int height, String label) {
        addButton(new ConfigButton(minus, panelLeft, y, 24, height, "-"));
        addButton(new ConfigButton(value, panelLeft + 28, y, panelWidth - 56, height, label).readout());
        addButton(new ConfigButton(plus, panelLeft + panelWidth - 24, y, 24, height, "+"));
    }

    private void openGuide() {
        List<SettingsChangesScreen.Line> instructions = new ArrayList<>();
        instructions.add(new SettingsChangesScreen.Line(startHint(), 0xDDDDDD));
        for (String key : new String[] {"key_hint", "protect_hint", "reel_limit_hint", "status_hint", "position_hint", "save_hint"}) {
            String hint = splitOffsets && key.equals("position_hint") ? "step_hint" : key;
            instructions.add(new SettingsChangesScreen.Line(tr(hint), 0xDDDDDD));
        }
        mc.displayGuiScreen(SettingsChangesScreen.guide(this, instructions, tr("guide_title")));
    }
    @Override protected void actionPerformed(GuiButton button) {
        if(!button.enabled)return;
        switch(button.id) {
            case 0:
                boolean changed=status!=AutoFishSettings.showStatus || protect!=AutoFishSettings.protectRod
                        || reserve!=AutoFishSettings.durabilityReserve || x!=AutoFishSettings.hudX
                        || bottom!=AutoFishSettings.hudBottom || reelLimit!=AutoFishSettings.confirmedReelLimit;
                try {
                    AutoFishConfig.apply(status,protect,reserve,x,bottom,reelLimit);
                    if(changed) NavigationState.changed("FISH_PAGE");
                    mc.displayGuiScreen(parent);
                }
                catch(IOException failure) {failed=true;}
                return;
            case 9:mc.displayGuiScreen(parent);return;
            case 1:status=!status;break;
            case 2:protect=!protect;break;
            case 3:reserve=Math.max(1,reserve-1);break;
            case 4:reserve=Math.min(100,reserve+1);break;
            case 5: case 13: x=adjustOffset(x,button.id==13);break;
            case 6: case 14: bottom=adjustOffset(bottom,button.id==14);break;
            case 7:mc.displayGuiScreen(new VisualControlsScreen(this,I18n.format("key.categories.forgeautofish")));return;
            case 8:x=8;bottom=58;break;
            case 10:reelLimit=Math.max(0,reelLimit-(isShiftKeyDown()?10:1));break;
            case 11:reelLimit=Math.min(AutoFishSettings.MAX_CONFIRMED_REELS,reelLimit+(isShiftKeyDown()?10:1));break;
            case 99: advanced=!advanced;break;
            case GUIDE: openGuide(); return;
            default:return;
        }
        initGui();
    }
    private int adjustOffset(int value, boolean subtract) {
        return Math.max(0, Math.min(4096, value + (subtract || !splitOffsets && isShiftKeyDown() ? -8 : 8)));
    }
    @Override protected void keyTyped(char character,int key)throws IOException {
        if(key==Keyboard.KEY_ESCAPE)mc.displayGuiScreen(parent);else super.keyTyped(character,key);
    }
    @Override public void drawScreen(int mx,int my,float partial) {
        drawDefaultBackground();
        if (width >= 80 && height >= 30) {
            title(I18n.format(failed ? "ceqol.config.save_failed" : "ceqol.config.fishing"), top + 10, failed ? 0xFF7777 : 0xFFFFFF);
        }
        int hintY = top + START_TOP;
        for (String line : startLines) {
            if (hintY + lineHeight > footerY - 3) break;
            drawString(fontRenderer, line, panelLeft, hintY, 0xCCCCCC);
            hintY += lineHeight;
        }
        if (compact) {
            if (hintY + lineHeight + 4 <= footerY) title(I18n.format("ceqol.config.window_small"), hintY + 4, 0xCCCCCC);
        } else {
            if (showSections) {
                drawString(fontRenderer, ConfigButton.fit(fontRenderer, tr("stop_section"), panelWidth), panelLeft, stopTop, 0xCCCCCC);
                drawString(fontRenderer, ConfigButton.fit(fontRenderer, tr("display_section"), panelWidth), panelLeft, displayTop, 0xCCCCCC);
            }
        }
        super.drawScreen(mx, my, partial);
        if (!compact) for (GuiButton button : buttonList) {
            if (!button.isMouseOver()) continue;
            String key = tooltip(button.id);
            if (!key.isEmpty()) {
                drawHoveringText(fontRenderer.listFormattedStringToWidth(tr(key),
                        Math.max(1, Math.min(240, width - 20))), mx, my);
            }
            break;
        }
    }

    private void title(String text, int y, int color) {
        drawCenteredString(fontRenderer, ConfigButton.fit(fontRenderer, text, panelWidth), width / 2, y, color);
    }

    private String tooltip(int id) {
        switch (id) {
            case 99: return advanced?"position_hint":"reel_limit_hint";
            case 1: return "status_hint";
            case 2: case 3: case 4: case 30: return "protect_hint";
            case 5: case 6: case 13: case 14: case 32: case 33: return splitOffsets ? "step_hint" : "position_hint";
            case 7: return "key_hint";
            case 8: return "position_reset_hint";
            case 10: case 11: case REEL_LIMIT_READOUT: return "reel_limit_hint";
            case 0: case 9: return "save_hint";
            default: return "";
        }
    }
}
