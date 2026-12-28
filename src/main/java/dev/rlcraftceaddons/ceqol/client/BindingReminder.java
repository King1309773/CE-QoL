package dev.rlcraftceaddons.ceqol.client;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.resources.I18n;
import dev.rlcraftceaddons.ceqol.client.SettingsChangesScreen.Line;
import static dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen.nav;

/** Only shown after an explicit enable. Binding is always a separate, optional action. */
public final class BindingReminder {
    private BindingReminder() {}
    public static void afterSave(GuiScreen parent,KeyBinding key,boolean enabled) {
        if(!enabled || key==null || key.getKeyCode()!=0) Minecraft.getMinecraft().displayGuiScreen(parent);
        else show(parent,Collections.singletonList(key));
    }
    static void show(GuiScreen parent,List<KeyBinding> keys) {
        List<Line> lines=new ArrayList<>();
        for(KeyBinding key:keys) lines.add(new Line(I18n.format(key.getKeyDescription()),0xffd073));
        lines.add(new Line(nav("bindLater"),0xdddddd));
        Minecraft mc=Minecraft.getMinecraft();
        mc.displayGuiScreen(new SettingsChangesScreen(parent,lines,nav("unassigned"),nav("stored"),
                nav("assign"),nav("later"),"",()->mc.displayGuiScreen(new ShortcutScreen(parent,keys.get(0)))));
    }
}
