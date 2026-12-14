package dev.rlcraftceaddons.ceqol.client;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiYesNo;
import net.minecraft.client.gui.GuiYesNoCallback;

/** Fits translated button labels to the standard confirmation dialog. */
public final class ConfigConfirmScreen extends GuiYesNo {
    public ConfigConfirmScreen(GuiYesNoCallback parent, String title, String detail, int actionId) {
        super(parent, title, detail, actionId);
    }

    @Override public void initGui() {
        super.initGui();
        for (int i = 0; i < buttonList.size(); i++) {
            GuiButton original = buttonList.get(i);
            if (original.id != 0 && original.id != 1) continue;
            ConfigButton styled = new ConfigButton(original.id, original.x, original.y,
                original.width, original.height, original.displayString);
            if (original.id == 0) styled.primary();
            styled.enabled = original.enabled;
            styled.visible = original.visible;
            buttonList.set(i, styled);
        }
    }
}
