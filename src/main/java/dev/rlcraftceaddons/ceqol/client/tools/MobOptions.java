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

    boolean rare, champion, blight, notify = true, labels = true;
    boolean boxes = true, glow;
    int stars = 3, range = 64;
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
        rare = c.get("mobs", "rare", false).getBoolean();
        champion = c.get("mobs", "champion", false).getBoolean();
        blight = c.get("mobs", "blight", false).getBoolean();
        notify = c.get("mobs", "notify", true).getBoolean();
        labels = c.get("mobs", "labels", true).getBoolean();
        boxes = c.get("mobs", "boxes", true).getBoolean();
        glow = c.get("mobs", "glow", false).getBoolean();
        stars = c.getInt("stars", "mobs", 3, 1, MAX_STARS, "");
        range = c.getInt("range", "mobs", 64, 1, 256, "");
        for (Rare entry : Rare.values()) {
            if (c.get("mobs", entry.name(), selected.contains(entry)).getBoolean()) selected.add(entry);
            else selected.remove(entry);
        }
        ToolSettings.parseIds(extra, true, String.join(",", c.get("mobs", "extra", new String[0]).getStringList()));
    }

    void write(Configuration c) {
        c.get("mobs", "rare", false).set(rare);
        c.get("mobs", "champion", false).set(champion);
        c.get("mobs", "blight", false).set(blight);
        c.get("mobs", "notify", true).set(notify);
        c.get("mobs", "labels", true).set(labels);
        c.get("mobs", "boxes", true).set(boxes);
        c.get("mobs", "glow", false).set(glow);
        c.get("mobs", "stars", 3).set(stars);
        c.get("mobs", "range", 64).set(range);
        for (Rare entry : Rare.values()) c.get("mobs", entry.name(), false).set(selected.contains(entry));
        c.get("mobs", "extra", new String[0]).set(extra.toArray(new String[0]));
    }

    void copyFrom(MobOptions src) {
        rare = src.rare; champion = src.champion; blight = src.blight;
        notify = src.notify; labels = src.labels; stars = src.stars; range = src.range;
        boxes = src.boxes; glow = src.glow;
        selected.clear(); selected.addAll(src.selected);
        extra.clear(); extra.addAll(src.extra);
    }

    boolean same(MobOptions o) {
        return rare == o.rare && champion == o.champion && blight == o.blight && notify == o.notify
                && labels == o.labels && stars == o.stars && range == o.range
                && boxes == o.boxes && glow == o.glow
                && selected.equals(o.selected) && extra.equals(o.extra);
    }
}
