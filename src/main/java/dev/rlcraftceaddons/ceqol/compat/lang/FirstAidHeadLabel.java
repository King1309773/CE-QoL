package dev.rlcraftceaddons.ceqol.compat.lang;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Corrects the known gui.head collision in First Aid's health screen. */
public final class FirstAidHeadLabel {
    private static final String HEALTH_SCREEN = "ichttt.mods.firstaid.client.gui.GuiHealthScreen";
    private static final String HOLD_BUTTON = "ichttt.mods.firstaid.client.gui.GuiHoldButton";
    private static final int HEAD_BUTTON_ID = 1;

    private FirstAidHeadLabel() {}

    public static void register() {
        if (Loader.isModLoaded("firstaid")) {
            MinecraftForge.EVENT_BUS.register(new FirstAidHeadLabel());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onGuiInitialized(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!HEALTH_SCREEN.equals(event.getGui().getClass().getName())
                || !"zh_cn".equals(Minecraft.getMinecraft().getLanguageManager()
                        .getCurrentLanguage().getLanguageCode())) {
            return;
        }

        for (GuiButton button : event.getButtonList()) {
            if (button.id == HEAD_BUTTON_ID && "头颅编辑".equals(button.displayString)
                    && HOLD_BUTTON.equals(button.getClass().getName())) {
                button.displayString = I18n.format("ceqol.compat.firstaid.head");
                return;
            }
        }
    }
}
