package dev.rlcraftceaddons.ceqol.client.tools;

import java.io.IOException;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** Category switches edit just their own flag, never the detail pages' lists or limits. */
public enum ToolSwitch {
    CONTAINER_GLOW(t -> t.containers, (t,on) -> t.containers=on, "containers.hint"),
    ANVIL_LEVEL(t -> t.anvil, (t,on) -> t.anvil=on, "anvil.hint"),
    MUTE_SOUNDS(t -> t.mute, (t,on) -> t.mute=on, "sounds.hint"),
    RARE(t -> t.mobs.rare, (t,on) -> t.mobs.rare=on, "mobs.tip40"),
    CHAMPION(t -> t.mobs.champion, (t,on) -> t.mobs.champion=on, "mobs.tip42"),
    BLIGHT(t -> t.mobs.blight, (t,on) -> t.mobs.blight=on, "mobs.tip45"),
    AUTO_ROLL(ToolSettings.Action.AUTO), PLAN_BOOKS(ToolSettings.Action.PLAN),
    ENCHANT_OFFERS(ToolSettings.Action.PREVIEW), CAMERA(ToolSettings.Action.CAMERA),
    QUICK_POINT(ToolSettings.Action.POINT),
    DROP_HIGHLIGHT(t->t.drops.on(DropOptions.Flag.ENABLED),(t,on)->t.drops.set(DropOptions.Flag.ENABLED,on),"drops.help"),
    ITEM_LOCK(t->t.locks.contains(ToolSettings.Lock.ENABLED),(t,on)->t.lock(ToolSettings.Lock.ENABLED,on),"lock.help");

    final Predicate<ToolSettings> get;
    final BiConsumer<ToolSettings,Boolean> set;
    public final String help;
    ToolSwitch(Predicate<ToolSettings> get, BiConsumer<ToolSettings,Boolean> set, String help) {
        this.get=get; this.set=set; this.help="ceqol.tools."+help;
    }
    ToolSwitch(ToolSettings.Action action) {
        this(t -> t.actions.contains(action), (t,on) -> {
            if (on) t.actions.add(action); else t.actions.remove(action);
        }, "help."+action.name());
    }
    public String source() {
        switch (this) {
            case CHAMPION: return ToolTips.name("champions");
            case BLIGHT: return ToolTips.name("scalinghealth");
            case AUTO_ROLL: return ToolTips.name("qualitytools");
            case QUICK_POINT: return "Xaero / Waystones";
            default: return "";
        }
    }
    public java.util.List<String> description(String title) {
        String hint=net.minecraft.client.resources.I18n.format(help);
        switch (this) {
            case PLAN_BOOKS: return ToolTips.action(ToolSettings.Action.PLAN,false);
            case ENCHANT_OFFERS: return ToolTips.action(ToolSettings.Action.PREVIEW,false);
            case AUTO_ROLL: return ToolTips.action(ToolSettings.Action.AUTO,false);
            case CAMERA: return ToolTips.action(ToolSettings.Action.CAMERA,false);
            case QUICK_POINT: return ToolTips.action(ToolSettings.Action.POINT,false);
            case CHAMPION: return ToolTips.content(title,hint,"champions");
            case BLIGHT: return ToolTips.content(title,hint,"scalinghealth");
            case ANVIL_LEVEL: return ToolTips.content(title,hint,"minecraft");
            default: return ToolTips.content(title,hint,"ceqol");
        }
    }
    public boolean enabled() { return get.test(ToolSettings.live); }
    public static void apply(Map<ToolSwitch,Boolean> edits) throws IOException {
        if (edits.isEmpty()) return;
        ToolSettings next=ToolSettings.live.copy();
        edits.forEach((key,on) -> key.set.accept(next,on));
        next.save();
    }
    // Additional matches are informational only: never change or suppress a third-party setting.
    private static final Map<String,ClientTools.Owner> PROBES=new java.util.HashMap<>();
    private static String[] matchingFields(String id) {
        String[] names;
        switch(id) {
            case "FULLSCREEN_IME": names=new String[]{"IMBlocker"}; break;
            case "ENCHANT_OFFERS": names=new String[]{"EnchantPreview"}; break;
            case "AUTO_ROLL": case "BAUBLE_REROLL": names=new String[]{"AutoReforging"}; break;
            case "BAUBLE_REFILL": names=new String[]{"RefillBaublesIgnoreNBT"}; break;
            case "XAERO_BIOMES": names=new String[]{"XaeroTranslateBiome"}; break;
            case "HIDE_NAUSEA": names=new String[]{"DisableNausea"}; break;
            case "HIDE_BLINDNESS": names=new String[]{"DisableBlindness"}; break;
            case "SHOW_INVISIBLE_MOBS": names=new String[]{"DisableInvisibility"}; break;
            case "MUTE_SOUNDS": names=new String[]{"MuteAegis","MuteAnvil"}; break;
            case "BLIGHT": names=new String[]{"BlightMobGlowing","AllEntitiesGlowing"}; break;
            case "SETTINGS_PINYIN": names=new String[]{"PinYinSearch"}; break;
            case "CHAMPION": names=new String[]{"AllEntitiesGlowing"}; break;
            case "RARE": names=new String[]{"AllEntitiesGlowing","LibrarianGlowing","GoldenWyrmGlowing","DragonGlowing","SeaSerpentGlowing",
                    "PixieGlowingFF","PixieGlowingIAF","StoneLingGlowing","SpectreGlowing","MimicGlowing"}; break;
            default: return new String[0];
        }
        return names;
    }

    public static String similar(String id) {
        for(String name:matchingFields(id)) if(Boolean.TRUE.equals(PROBES.computeIfAbsent(name,SearchSupport::owner).probe()))
            return "DebrisClient";
        return "";
    }

    public static String settingNames(String id) {
        switch (id) {
            case "CONTAINER_GLOW": return ClientTools.BLUE.setting();
            case "ANVIL_LEVEL": return ClientTools.DEBRIS.setting();
            case "QUICK_POINT": return QuickActions.POINT_OWNER.setting();
            case "EXTRA_TOOLTIPS": return ExtraTooltips.DEBRIS.setting();
            case "SETTINGS_COMMENTS": return SearchSupport.COMMENT.setting();
            case "SCROLL_TOOLTIPS": return LongTooltips.settingNames();
            case "WARN_WITHER": case "WARN_GORGON": case "WARN_ELDER":
                return SpawnerAlerts.blueSetting(id.substring(5));
            default:
                java.util.StringJoiner result=new java.util.StringJoiner(" / ");
                for (String name:matchingFields(id)) {
                    ClientTools.Owner option=PROBES.computeIfAbsent(name,SearchSupport::owner);
                    if (Boolean.TRUE.equals(option.probe())) result.add(option.setting());
                }
                return result.toString();
        }
    }

    public static String owner(String id) {
        switch(id) {
            case "CONTAINER_GLOW": return ClientTools.BLUE.active() ? "BluesClient" : "";
            case "ANVIL_LEVEL": return ClientTools.DEBRIS.active() ? "DebrisClient" : "";
            case "HEI_PINYIN": return net.minecraftforge.fml.common.Loader.isModLoaded("hecharacters") ? "HE Characters" : "";
            case "QUICK_POINT": return QuickActions.POINT_OWNER.active() ? "DebrisClient" : "";
            case "EXTRA_TOOLTIPS": return ExtraTooltips.DEBRIS.active() ? "DebrisClient" : "";
            case "SETTINGS_COMMENTS": return SearchSupport.COMMENT.active() ? "DebrisClient" : "";
            case "SCROLL_TOOLTIPS": return LongTooltips.otherOwner();
            case "WARN_WITHER": case "WARN_GORGON": case "WARN_ELDER":
                return SpawnerAlerts.blueActive(id.substring(5)) ? "BluesClient" : "";
            default: return similar(id);
        }
    }
    public String missing() {
        switch (this) {
            case CHAMPION: return MobTraits.champions() ? "" : source();
            case BLIGHT: return MobTraits.blights() ? "" : source();
            case QUICK_POINT: return net.minecraftforge.fml.common.Loader.isModLoaded("xaerominimap") ? "" : "Xaero";
            default: return "";
        }
    }
}
