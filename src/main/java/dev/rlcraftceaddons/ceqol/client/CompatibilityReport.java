package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.client.FeatureAvailability.State;
import dev.rlcraftceaddons.ceqol.client.SettingsChangesScreen.Line;
import dev.rlcraftceaddons.ceqol.client.SettingsSearch.Entry;
import dev.rlcraftceaddons.ceqol.client.tools.ToolSwitch;
import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.config.FeatureConfig;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.common.Loader;
import static dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen.nav;

/** Snapshot on open. "Delegated" is reserved for guards that bypass the entire CE QoL path. */
final class CompatibilityReport {
    static boolean delegated(Entry entry) {
        switch(entry) {
            case CONTAINER_GLOW: case ANVIL_LEVEL: case HEI_PINYIN: case EXTRA_TOOLTIPS: case SCROLL_TOOLTIPS:
                return true;
            default: return false;
        }
    }

    static String note(Entry e,String owner) {
        if(delegated(e))return nav("delegateNote",owner);
        switch(e) {
            case FULLSCREEN_IME: return nav("imeNote",owner);
            case QUICK_POINT: return nav("waypointNote",owner);
            case WARN_WITHER: case WARN_GORGON: case WARN_ELDER: return nav("spawnerNote",owner);
            case SETTINGS_COMMENTS: return nav("commentNote",owner);
            default: return nav("owner",owner);
        }
    }

    private static String details(Entry e,String owner,boolean enabled) {
        String options=ToolSwitch.settingNames(e.name());
        String text=enabled ? note(e,owner) : nav("otherOnly",owner);
        if (!options.isEmpty()) text+=" "+nav("settingNames",options);
        if (!enabled) return text;
        if (delegated(e) && e!=Entry.HEI_PINYIN) return text+" "+nav("howReclaim");
        switch (e) {
            case BLIGHT: case RARE: case CHAMPION: return text+" "+nav("glowPolicy");
            case AUTO_ROLL: case BAUBLE_REROLL: return text+" "+nav("oneReroll");
            case MUTE_SOUNDS: return text+" "+nav("bothMute");
            case ENCHANT_OFFERS: return text+" "+nav("onePreview");
            default: return text;
        }
    }

    static GuiScreen open(GuiScreen parent,Minecraft mc) {
        List<Line> issues=new ArrayList<>(), others=new ArrayList<>(), on=new ArrayList<>(), off=new ArrayList<>();
        boolean remote=mc.world!=null && !mc.isSingleplayer();
        boolean chinese="zh_cn".equals(mc.getLanguageManager().getCurrentLanguage().getLanguageCode());
        boolean hidden=Loader.isModLoaded("jeresources") && jeresources.config.Settings.hiddenCategories!=null
                && Arrays.asList(jeresources.config.Settings.hiddenCategories).contains("mob");
        EnumSet<Feature> saved=FeatureConfig.get().saved();
        for(Category category:Category.values()) for(Entry e:category.entries) {
            if(!CategoryDraft.toggle(e))continue;
            ToolSwitch tool=CategoryDraft.tool(e);
            boolean enabled=tool==null?saved.contains(e.feature):tool.enabled();
            String missing=tool==null?FeatureAvailability.requirement(e.feature):tool.missing();
            State state=tool==null ? FeatureAvailability.runtime(e.feature,e.feature.enabled(),enabled,
                    !missing.isEmpty(),remote,chinese,hidden)
                    : !missing.isEmpty()?State.MISSING:remote && e==Entry.AUTO_ROLL?State.SINGLEPLAYER
                    : enabled?State.ENABLED:State.DISABLED;
            String owner=ToolSwitch.owner(e.name());
            boolean pending=tool==null && e.feature.restart && enabled!=e.feature.enabled();
            String info=I18n.format(e.titleKey)+"  ·  "+I18n.format(enabled?"options.on":"options.off");
            if(pending)info+="  ·  "+I18n.format("ceqol.features.state.restart_pending");
            if(!missing.isEmpty()) info+="  ·  "+I18n.format("ceqol.features."+FeatureAvailability.detail(state),missing);
            else if(enabled && state!=State.ENABLED && state!=State.RESTART_PENDING)
                info+="  ·  "+I18n.format("ceqol.features.state."+state.key);
            if(!owner.isEmpty()) info+="  ·  "+details(e,owner,enabled);
            if(pending || enabled && (state!=State.ENABLED || !owner.isEmpty() && e!=Entry.FULLSCREEN_IME))
                issues.add(new Line(info,missing.isEmpty()?0xFFD073:0xFF9999));
            else if(!owner.isEmpty())others.add(new Line(info,0x9FCCE9));
            else if(enabled)on.add(new Line(info,0xA5E7AF));
            else off.add(new Line(info,0xAAAAAA));
        }
        for(String warning:dev.rlcraftceaddons.ceqol.client.tools.ToolSettings.dropWarnings())
            issues.add(new Line(warning,0xFFD073));
        List<Line> lines=new ArrayList<>(issues);
        lines.addAll(others);lines.addAll(on);lines.addAll(off);
        return new SettingsChangesScreen(parent,lines,I18n.format("ceqol.config.home.entry.21"),
                nav("summary",lines.size(),issues.size(),others.size()),nav("copyReport"),I18n.format("gui.back"),"",()->{
                    StringBuilder text=new StringBuilder("CE QoL ").append(Loader.instance().getIndexedModList().get("ceqol").getVersion());
                    for(Line line:lines)text.append('\n').append(line.text);
                    GuiScreen.setClipboardString(text.toString());
                    if(mc.currentScreen instanceof SettingsChangesScreen)
                        ((SettingsChangesScreen)mc.currentScreen).actionFeedback(nav("copied"));
                });
    }
}
