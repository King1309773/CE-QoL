package dev.rlcraftceaddons.ceqol.client.tools;

import com.google.gson.*;
import dev.rlcraftceaddons.ceqol.config.ConfigFileStore;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.regex.Pattern;
import net.minecraftforge.common.config.Configuration;
import org.apache.logging.log4j.LogManager;

/** One validated snapshot is published after a successful save. Screens edit a private copy. */
public final class ToolSettings {
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern PART = Pattern.compile("[a-z0-9_./-]+");
    private static File file;
    private static final String[] DEFAULT_ROLLS = {"hearty","menacing","violent"};
    static volatile ToolSettings live = new ToolSettings();
    final DropOptions drops=new DropOptions();
    final MobOptions mobs = new MobOptions();
    enum Action { PLAN, PREVIEW, AUTO, CAMERA, POINT }
    final EnumSet<Action> actions = EnumSet.noneOf(Action.class);
    int attempts = 16;
    final Set<String> rollTargets = new LinkedHashSet<>(Arrays.asList(DEFAULT_ROLLS));
    int rollLimit = 16;
    /** Resolve optional content only when opening the diagnostics page. */
    public static List<String> dropWarnings() {
        List<String> lines=new ArrayList<>();
        DropOptions o=live.drops;
        if(!o.on(DropOptions.Flag.ENABLED)) return lines;
        DropHealth.warnings(lines,o);
        if(o.on(DropOptions.Flag.LOCKED) && !live.locks.contains(Lock.ENABLED))
            lines.add(DropScreen.tr("noLocks"));
        List<String> missing=o.missing();
        for(String id:missing) lines.add(DropScreen.tr("missing",id));
        return lines;
    }

    public static int highlightRange() { return live.range; }

    public static int autoLimit() { return live.actions.contains(Action.AUTO) ? live.attempts : 0; }
    boolean returnOnDamage = true, returnOnAbsorption = true, blockLowHealth = true, guardMessages = true;
    int healthThreshold = 30;
    int wearLimit=10;
    enum Lock {
        ENABLED(false), DROP(true), STACK(true), OUTSIDE(true), TRASH(true), MATERIAL(true),
        QUICK(false), NETWORK(false), ICON(true), NOTIFY(true), SMART(false), FOLLOW(false), WARN(false), PREVENT(false);
        final boolean initial;
        Lock(boolean initial) { this.initial=initial; }
    }
    final EnumSet<Lock> locks=EnumSet.noneOf(Lock.class);
    { for (Lock key:Lock.values()) if (key.initial) locks.add(key); }
    void lock(Lock key,boolean enabled) { if(enabled) locks.add(key); else locks.remove(key); }
    int soundVolume;
    boolean containers, skipOpened = true, anvil, mute, muteAnvil, muteAegis;
    int range = 64, opacity = 30, color = 0xffe48a;
    final Set<String> blocks = new LinkedHashSet<>(Collections.singleton("minecraft:chest"));
    final Set<String> sounds = new LinkedHashSet<>();
    final EnumSet<SoundPreset> presets = EnumSet.noneOf(SoundPreset.class);

    public static void load(File directory) {
        file = new File(directory, "ceqol-tools.cfg");
        try {
            live = file.isFile() ? read(ConfigFileStore.read(file)) : new ToolSettings();
        } catch (IOException | RuntimeException ex) {
            LogManager.getLogger("CE QoL").warn("Cannot read client tools. Keeping original file.", ex);
        }
    }

    public static ToolSettings read(Configuration c) {
        ToolSettings t = new ToolSettings();
        t.containers = c.get("containers", "enabled", false).getBoolean();
        t.skipOpened = c.get("containers", "skipOpened", true).getBoolean();
        t.range = c.getInt("range", "containers", 64, 1, 256, "");
        t.opacity = c.getInt("opacity", "containers", 30, 0, 100, "");
        t.color = c.getInt("color", "containers", 0xffe48a, 0, 0xffffff, "");
        t.anvil = c.get("anvil", "showCost", false).getBoolean();
        t.mobs.read(c);
        t.drops.config(c,false);
        for (Action a : Action.values()) if (c.get("actions",a.name(),false).getBoolean()) t.actions.add(a);
        t.rollLimit = c.getInt("limit","baubleReforge",16,1,64,"");
        t.rollTargets.clear();
        t.rollTargets.addAll(Arrays.asList(c.get("baubleReforge","targets",DEFAULT_ROLLS).getStringList()));
        t.attempts = c.getInt("attempts","actions",16,1,64,"");
        t.returnOnDamage = c.get("camera", "returnOnDamage", true).getBoolean();
        t.returnOnAbsorption = c.get("camera", "returnOnAbsorption", true).getBoolean();
        t.blockLowHealth = c.get("camera", "blockLowHealth", true).getBoolean();
        t.guardMessages = c.get("camera", "guardMessages", true).getBoolean();
        t.healthThreshold = c.getInt("healthThreshold", "camera", 30, 1, 99, "Minimum health percent to detach (must exceed).");
        t.wearLimit=c.getInt("limit","itemlock",10,1,100,"Remaining durability points");
        for (Lock key:Lock.values()) t.lock(key,c.get("itemlock",key.name(),key.initial).getBoolean());
        t.soundVolume = c.getInt("volume", "sounds", 0, 0, 100, "Matched volume in percent. Zero mutes.");
        t.mute = c.get("sounds", "enabled", false).getBoolean();
        t.muteAnvil = c.get("sounds", "anvil", false).getBoolean();
        t.muteAegis = c.get("sounds", "aegis", false).getBoolean();
        for (String name : c.get("sounds", "presets", new String[0]).getStringList()) {
            try { t.presets.add(SoundPreset.valueOf(name)); }
            catch (IllegalArgumentException unknown) { /* Ignore entries from a different version. */ }
        }
        t.setList(true, String.join(",", c.get("containers", "blocks", new String[]{"minecraft:chest"}).getStringList()));
        t.setList(false, String.join(",", c.get("sounds", "rules", new String[0]).getStringList()));
        return t;
    }

    ToolSettings copy() {
        ToolSettings t = new ToolSettings();
        t.containers = containers; t.skipOpened = skipOpened; t.range = range;
        t.opacity = opacity; t.color = color; t.anvil = anvil;
        t.returnOnDamage = returnOnDamage;
        t.returnOnAbsorption = returnOnAbsorption;
        t.blockLowHealth = blockLowHealth;
        t.guardMessages = guardMessages;
        t.healthThreshold = healthThreshold;
        t.wearLimit=wearLimit;
        t.locks.clear();
        t.locks.addAll(locks);
        t.soundVolume = soundVolume;
        t.mute = mute; t.muteAnvil = muteAnvil; t.muteAegis = muteAegis;
        t.blocks.clear(); t.blocks.addAll(blocks); t.sounds.addAll(sounds);
        t.presets.addAll(presets);
        t.mobs.copyFrom(mobs);
        t.drops.copyFrom(drops);
        t.actions.addAll(actions);
        t.attempts = attempts;
        t.rollLimit = rollLimit;
        t.rollTargets.clear();
        t.rollTargets.addAll(rollTargets);
        return t;
    }

    void setList(boolean container, String value) {
        parseIds(container ? blocks : sounds, container, value);
    }

    static void parseIds(Set<String> dest, boolean container, String value) {
        Set<String> parsed = new LinkedHashSet<>();
        for (String rule : value.trim().toLowerCase(Locale.ROOT).split("[,，\\s]+")) {
            if (rule.isEmpty()) continue;
            if (container && rule.indexOf(':') < 0) rule = "minecraft:" + rule;
            if (!(ID.matcher(rule).matches() || !container && PART.matcher(rule).matches()))
                throw new IllegalArgumentException(rule);
            parsed.add(rule);
        }
        dest.clear();
        dest.addAll(parsed);
    }

    boolean muted(String full, String path) {
        if (!mute) return false;
        if (muteAnvil && full.equals("minecraft:block.anvil.use") || muteAegis && path.contains("aegis")) return true;
        if (sounds.contains(full)) return true;
        if (!presets.isEmpty() && presets.contains(SoundPreset.forId(full))) return true;
        for (String part : sounds) if (part.indexOf(':') < 0 && path.contains(part)) return true;
        return false;
    }

    private boolean same(ToolSettings other) {
        return rollLimit == other.rollLimit && rollTargets.equals(other.rollTargets) && actions.equals(other.actions) && attempts == other.attempts
                && drops.same(other.drops) && mobs.same(other.mobs) && containers == other.containers && skipOpened == other.skipOpened && range == other.range
                && opacity == other.opacity && color == other.color && blocks.equals(other.blocks)
                && returnOnDamage == other.returnOnDamage
                && returnOnAbsorption == other.returnOnAbsorption
                && blockLowHealth == other.blockLowHealth
                && guardMessages == other.guardMessages
                && wearLimit==other.wearLimit && healthThreshold == other.healthThreshold
                && anvil == other.anvil && locks.equals(other.locks) && soundVolume == other.soundVolume && mute == other.mute && muteAegis == other.muteAegis
                && muteAnvil == other.muteAnvil && sounds.equals(other.sounds) && presets.equals(other.presets);
    }

    // Validate the snapshot read by the atomic writer, not an earlier, independent file read.
    static void saveDrops(ToolSettings before,DropOptions after) throws IOException {
        if(live!=before) throw new IOException("Tools changed during shortcut input");
        ToolSettings draft=before.copy();
        draft.drops.copyFrom(after);
        ConfigFileStore.write(file,cfg->{
            if(!before.same(read(cfg))) throw new IllegalStateException("Tool configuration changed on disk");
            draft.write(cfg);
        },cfg->draft.same(read(cfg)));
        live=draft;
    }

    void saveFromMenu(ToolSwitch focus) throws IOException {
        boolean changed=!same(live);
        save();
        if(changed) dev.rlcraftceaddons.ceqol.client.NavigationState.changed(focus.name());
    }

    void save() throws IOException {
        saveTo(file, true);
    }

    private static boolean current(File target) throws IOException {
        return file != null && file.getCanonicalFile().equals(target.getCanonicalFile());
    }
    public static ToolSettings forBackup(File dir) throws IOException {
        File target = new File(dir, "ceqol-tools.cfg");
        ToolSettings disk = target.exists() ? read(ConfigFileStore.read(target)) : new ToolSettings();
        if (current(target) && !live.same(disk)) throw new IOException("Tools changed on disk");
        return disk;
    }
    public void restore(File dir) throws IOException {
        File target = new File(dir,"ceqol-tools.cfg");
        saveTo(target, current(target));
    }
    private void saveTo(File target, boolean publish) throws IOException {
        if (containers && blocks.isEmpty()) throw new IllegalArgumentException("blocks");
        ConfigFileStore.write(target, this::write, c -> same(read(c)));
        if (publish) live = copy();
    }
    public void write(Configuration c) {
        mobs.write(c);
        drops.config(c,true);
        c.get("baubleReforge","limit",16).set(rollLimit);
        c.get("baubleReforge","targets",DEFAULT_ROLLS).set(rollTargets.toArray(new String[0]));
        for (Action a : Action.values()) c.get("actions",a.name(),false).set(actions.contains(a));
        c.get("actions","attempts",16).set(attempts);
        c.get("containers", "enabled", false).set(containers);
        c.get("containers", "skipOpened", true).set(skipOpened);
        c.get("containers", "range", 64).set(range);
        c.get("containers", "opacity", 30).set(opacity);
        c.get("containers", "color", 0xffe48a).set(color);
        c.get("containers", "blocks", new String[0]).set(blocks.toArray(new String[0]));
        c.get("anvil", "showCost", false).set(anvil);
        c.get("camera", "returnOnDamage", true).set(returnOnDamage);
        c.get("camera", "returnOnAbsorption", true).set(returnOnAbsorption);
        c.get("camera", "blockLowHealth", true).set(blockLowHealth);
        c.get("camera", "guardMessages", true).set(guardMessages);
        c.get("camera", "healthThreshold", 30).set(healthThreshold);
        c.get("itemlock","limit",10).set(wearLimit);
        for (Lock key:Lock.values()) c.get("itemlock",key.name(),key.initial).set(locks.contains(key));
        c.get("sounds", "volume", 0).set(soundVolume);
        c.get("sounds", "enabled", false).set(mute);
        c.get("sounds", "anvil", false).set(muteAnvil);
        c.get("sounds", "aegis", false).set(muteAegis);
        c.get("sounds", "presets", new String[0]).set(presets.stream().map(Enum::name).toArray(String[]::new));
        c.get("sounds", "rules", new String[0]).set(sounds.toArray(new String[0]));
    }

    // Reads only the fields on the current tab. Never edits the other mod's files.
    ToolSettings imported(int tab) throws IOException {
        File source = new File(file.getParentFile(), tab == 0 ? "bluesclient.json" : "debrisclient.json");
        try (Reader reader = Files.newBufferedReader(source.toPath(), StandardCharsets.UTF_8)) {
            return imported(tab, new JsonParser().parse(reader).getAsJsonObject());
        }
    }

    ToolSettings imported(int tab, JsonObject root) {
        ToolSettings t = copy();
        if (tab == 0) {
            JsonObject g = root.getAsJsonObject("功能开关");
            t.containers = g.get("容器高亮").getAsBoolean();
            t.range = g.get("容器高亮距离").getAsInt();
            t.opacity = g.get("容器高亮透明度").getAsInt();
            t.skipOpened = g.get("容器高亮取消已打开").getAsBoolean();
            if (t.range < 1 || t.range > 256 || t.opacity < 0 || t.opacity > 100)
                throw new IllegalArgumentException("range");
        } else if (tab == 1) {
            t.anvil = root.getAsJsonObject("值").get("铁砧等级显示").getAsBoolean();
            return t;
        } else {
            JsonObject g = root.getAsJsonObject("禁用");
            t.muteAnvil = g.get("铁砧静音").getAsBoolean();
            t.muteAegis = g.get("宙斯盾静音").getAsBoolean();
        }
        JsonArray array = root.getAsJsonObject("列表").getAsJsonArray(tab == 0 ? "高亮容器列表" : "静音音效列表");
        List<String> values = new ArrayList<>();
        for (JsonElement entry : array) values.add(entry.getAsString());
        t.setList(tab == 0, String.join(",", values));
        if (tab == 2) t.mute = t.muteAnvil || t.muteAegis || !t.sounds.isEmpty() || (mute && !presets.isEmpty());
        return t;
    }
}
