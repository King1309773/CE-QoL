package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;
import net.minecraftforge.common.config.Configuration;

final class MobOptions {
    enum Rare {
        GOLD, MIMIC("artifacts:mimic"), PIXIE("familiarfauna:familiarfauna.pixie", "iceandfire:if_pixie"),
        STONELING("quark:stoneling"), SPECTRE("charm:spectre"), LIBRARIAN,
        DRAGON("iceandfire:firedragon", "iceandfire:icedragon", "iceandfire:lightningdragon"),
        SERPENT("iceandfire:seaserpent");

        final List<String> ids;
        Rare(String... ids) { this.ids = Arrays.asList(ids); }
    }

    enum Layer {
        RARE("rare",0x55ffff), CHAMPION("champion",0xffc23a), BLIGHT("blight",0xd36aff);
        final String key;
        final int defaultColor;
        Layer(String key,int color) { this.key=key; defaultColor=color; }
    }
    enum Priority { DISTANCE, RARE, STARS }
    Priority priority = Priority.DISTANCE;
    static final class Display {
        int color;
        boolean box = true, label = true, glow = true;
        Display(int color) { this.color=color; }
        void copyFrom(Display other) {
            color=other.color; box=other.box; label=other.label; glow=other.glow;
        }
        boolean same(Display other) {
            return color==other.color && box==other.box && label==other.label && glow==other.glow;
        }
    }
    final EnumMap<Layer,Display> display = new EnumMap<>(Layer.class);
    MobOptions() {
        for (Layer layer : Layer.values()) display.put(layer,new Display(layer.defaultColor));
    }

    boolean rare, champion, blight, notify = true, labels = true;
    boolean boxes = true, glow;
    int stars = 3, range = 64;
    boolean avoidOverlap = true;
    int glowRange = 256, glowLimit; // zero count keeps existing unlimited profiles

    enum Style {
        LIGHT(false, false, 32, 12), BALANCED(true, true, 32, 12), FULL(true, true, 256, 0);

        final boolean labels, glow;
        final int range, limit;
        Style(boolean labels, boolean glow, int range, int limit) {
            this.labels = labels;
            this.glow = glow;
            this.range = range;
            this.limit = limit;
        }
        void apply(MobOptions o) {
            o.boxes = o.avoidOverlap = true;
            o.labels = labels;
            o.glow = glow;
            o.glowRange = range;
            o.glowLimit = limit;
        }
        boolean matches(MobOptions o) {
            return o.boxes && o.avoidOverlap && o.labels == labels && o.glow == glow
                    && o.glowRange == range && o.glowLimit == limit;
        }
    }
    static final int MAX_STARS = 11;
    final EnumSet<Rare> selected = EnumSet.range(Rare.GOLD, Rare.SPECTRE);
    final Set<String> extra = new LinkedHashSet<>();

    boolean active() { return rare || champion || blight; }
    boolean matchesTier(int tier) { return champion && tier >= stars; }

    Set<String> ids() {
        Set<String> result = new HashSet<>(extra);
        for (Rare entry : selected) result.addAll(entry.ids);
        return result;
    }

    void read(Configuration c) {
        try { priority = Priority.valueOf(c.get("mobs","labelPriority","DISTANCE").getString()); }
        catch (IllegalArgumentException ex) { priority=Priority.DISTANCE; }
        for (Layer layer : Layer.values()) {
            Display d = display.get(layer);
            d.color=c.getInt(layer.key+"Color","mobs",layer.defaultColor,0,0xffffff,"");
            d.box=c.get("mobs",layer.key+"Box",true).getBoolean();
            d.label=c.get("mobs",layer.key+"Label",true).getBoolean();
            d.glow=c.get("mobs",layer.key+"Glow",true).getBoolean();
        }
        rare = c.get("mobs", "rare", false).getBoolean();
        champion = c.get("mobs", "champion", false).getBoolean();
        blight = c.get("mobs", "blight", false).getBoolean();
        notify = c.get("mobs", "notify", true).getBoolean();
        labels = c.get("mobs", "labels", true).getBoolean();
        boxes = c.get("mobs", "boxes", true).getBoolean();
        glow = c.get("mobs", "glow", false).getBoolean();
        avoidOverlap = c.get("mobs", "avoidOverlap", true).getBoolean();
        glowRange = c.getInt("glowRange", "mobs", 256, 1, 256, "");
        glowLimit = c.getInt("glowLimit", "mobs", 0, 0, 256, "");
        stars = c.getInt("stars", "mobs", 3, 1, MAX_STARS, "");
        range = c.getInt("range", "mobs", 64, 1, 256, "");
        for (Rare entry : Rare.values()) {
            if (c.get("mobs", entry.name(), selected.contains(entry)).getBoolean()) selected.add(entry);
            else selected.remove(entry);
        }
        ToolSettings.parseIds(extra, true, String.join(",", c.get("mobs", "extra", new String[0]).getStringList()));
    }

    void write(Configuration c) {
        c.get("mobs","labelPriority","DISTANCE").set(priority.name());
        for (Layer layer : Layer.values()) {
            Display d = display.get(layer);
            c.get("mobs",layer.key+"Color",layer.defaultColor).set(d.color);
            c.get("mobs",layer.key+"Box",true).set(d.box);
            c.get("mobs",layer.key+"Label",true).set(d.label);
            c.get("mobs",layer.key+"Glow",true).set(d.glow);
        }
        c.get("mobs", "rare", false).set(rare);
        c.get("mobs", "champion", false).set(champion);
        c.get("mobs", "blight", false).set(blight);
        c.get("mobs", "notify", true).set(notify);
        c.get("mobs", "labels", true).set(labels);
        c.get("mobs", "boxes", true).set(boxes);
        c.get("mobs", "glow", false).set(glow);
        c.get("mobs", "avoidOverlap", true).set(avoidOverlap);
        c.get("mobs", "glowRange", 256).set(glowRange);
        c.get("mobs", "glowLimit", 0).set(glowLimit);
        c.get("mobs", "stars", 3).set(stars);
        c.get("mobs", "range", 64).set(range);
        for (Rare entry : Rare.values()) c.get("mobs", entry.name(), false).set(selected.contains(entry));
        c.get("mobs", "extra", new String[0]).set(extra.toArray(new String[0]));
    }

    void copyFrom(MobOptions src) {
        priority=src.priority;
        for (Layer layer : Layer.values()) display.get(layer).copyFrom(src.display.get(layer));
        rare = src.rare; champion = src.champion; blight = src.blight;
        notify = src.notify; labels = src.labels; stars = src.stars; range = src.range;
        boxes = src.boxes; glow = src.glow;
        avoidOverlap = src.avoidOverlap;
        glowRange = src.glowRange; glowLimit = src.glowLimit;
        selected.clear(); selected.addAll(src.selected);
        extra.clear(); extra.addAll(src.extra);
    }

    boolean same(MobOptions o) {
        if (priority!=o.priority) return false;
        for (Layer layer : Layer.values()) if (!display.get(layer).same(o.display.get(layer))) return false;
        return rare == o.rare && champion == o.champion && blight == o.blight && notify == o.notify
                && labels == o.labels && stars == o.stars && range == o.range
                && boxes == o.boxes && glow == o.glow
                && avoidOverlap == o.avoidOverlap && glowRange == o.glowRange && glowLimit == o.glowLimit
                && selected.equals(o.selected) && extra.equals(o.extra);
    }
}
