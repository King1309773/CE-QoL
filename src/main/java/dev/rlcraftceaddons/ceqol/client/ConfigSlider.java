package dev.rlcraftceaddons.ceqol.client;

import net.minecraftforge.fml.client.config.GuiSlider;

/** Uses Forge's slider skin and rounds decimal settings to increments of 0.05. */
public final class ConfigSlider extends GuiSlider {
    public ConfigSlider(int id, int x, int y, int width, double min, double max, double value, boolean decimal) {
        super(id, x, y, width, 20, "", "", min, max, value, decimal, true);
        precision = decimal ? 2 : 0;
        updateSlider();
    }

    @Override public void updateSlider() {
        if (showDecimal) setValue(Math.round(getValue() * 20) / 20.0);
        super.updateSlider();
    }

}
