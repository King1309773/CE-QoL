package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.client.SettingsSearch.Entry;
import dev.rlcraftceaddons.ceqol.config.ConfigFileStore;
import java.io.File;
import java.io.IOException;
import java.util.*;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.common.Loader;

/** Persist explicit choices, keep transient page positions in memory, never touch gameplay profiles. */
public final class NavigationState {
    private static final EnumSet<Entry> NEW = EnumSet.of(Entry.BAUBLE_REFILL, Entry.BAUBLE_REROLL,
            Entry.SCROLL_TOOLTIPS, Entry.WARN_WITHER, Entry.WARN_GORGON, Entry.WARN_ELDER,
            Entry.RAIDS_CLEANUP, Entry.CARPET_CLEANUP, Entry.NETHER_CLEANUP, Entry.MINING_RESYNC,
            Entry.LYCANITES_CHAMPIONS, Entry.LYCANITES_INFERNAL, Entry.LYCANITES_PIERCE, Entry.RAGE_FIX, Entry.SENSES_FIX, Entry.LYCANITES_INCONTROL, Entry.STALE_PACKETS, Entry.RS_GEAR, Entry.RS_HOTBAR, Entry.RS_CONFIRM,
            Entry.PERF_HUD, Entry.PERF_LOG, Entry.TILE_SCAN, Entry.PARTICLE_CAP, Entry.FAR_EFFECTS, Entry.FAR_CREATURES, Entry.FILTER_CHECK);
    private static NavigationState instance;
    static NavigationState get() {
        if (instance==null) instance=new NavigationState(new File(Loader.instance().getConfigDir(),"ceqol-navigation.cfg"));
        return instance;
    }

    static NavigationState forBackup(File dir) throws IOException {
        NavigationState disk=new NavigationState(new File(dir,"ceqol-navigation.cfg"));
        if (disk.unreadable) throw new IOException("Unreadable menu settings");
        if (instance!=null && instance.file.getCanonicalFile().equals(disk.file.getCanonicalFile())) {
            if (!instance.pinList().equals(disk.pinList()) || !instance.seen.equals(disk.seen))
                throw new IOException("Menu changed on disk");
            return instance;
        }
        return disk;
    }
    String pinList() { return String.join(",",pins); }
    void restorePins(Set<String> next) throws IOException {
        write(next,seen);
        pins.clear(); pins.addAll(next);
    }
    final Map<Category,Entry> positions = new EnumMap<>(Category.class);
    Category last;
    private final File file;
    private final Set<String> pins = new LinkedHashSet<>(), seen = new LinkedHashSet<>();
    private boolean unreadable, introduced;
    private final List<Entry> recent=new ArrayList<>();
    static final int HISTORY_LIMIT=12;
    boolean firstVisit() { return !unreadable && !introduced; }
    List<Entry> recent() { return new ArrayList<>(recent); }
    List<Entry> quick() {
        List<Entry> entries=favorites();
        if(entries.isEmpty()) return Arrays.asList(Entry.FISH_PAGE,Entry.ITEM_LOCK,Entry.HUD_LAYOUT);
        return entries.subList(0,Math.min(3,entries.size()));
    }
    private static void warn(Exception ex) {
        org.apache.logging.log4j.LogManager.getLogger("CE QoL").warn("Could not update menu history",ex);
    }
    void dismiss() {
        introduced=true;
        try { write(pins,seen); } catch(IOException | RuntimeException ex) { warn(ex); }
    }
    // Changes come from successful saves only. Menu storage is independent of gameplay saves.
    public static void changed(String name) {
        if(instance==null) return;
        try { record(Collections.singleton(Entry.valueOf(name))); }
        catch(IllegalArgumentException ex) { warn(ex); }
    }
    static void record(Collection<Entry> entries) {
        if(instance!=null) instance.remember(entries);
    }
    void remember(Collection<Entry> entries) {
        List<Entry> next=new ArrayList<>(recent);
        for(Entry e:entries) {
            if(Category.of(e)==null || !Category.of(e).entries.contains(e)) continue;
            next.remove(e);
            next.add(0,e);
        }
        while(next.size()>HISTORY_LIMIT) next.remove(next.size()-1);
        if(next.equals(recent)) return;
        recent.clear(); recent.addAll(next);
        try { write(pins,seen); } catch(IOException | RuntimeException ex) { warn(ex); }
    }

    NavigationState(File file) {
        this.file=file;
        if (!file.isFile()) return;
        try {
            Configuration c=ConfigFileStore.read(file);
            // Files from earlier versions belong to returning players.
            introduced=c.get("menu","introduced",true).getBoolean();
            for(String value:c.get("menu","recent",new String[0]).getStringList()) {
                if(recent.size()>=HISTORY_LIMIT) break;
                try {
                    Entry entry=Entry.valueOf(value);
                    if(Category.of(entry)!=null && Category.of(entry).entries.contains(entry) && !recent.contains(entry)) recent.add(entry);
                } catch(IllegalArgumentException unknown) { /* Removed setting. */ }
            }
            pins.addAll(Arrays.asList(c.get("menu","favorites",new String[0]).getStringList()));
            seen.addAll(Arrays.asList(c.get("menu","seen",new String[0]).getStringList()));
        } catch (IOException | RuntimeException e) {
            unreadable=true;
            org.apache.logging.log4j.LogManager.getLogger("CE QoL").warn("Could not read menu preferences",e);
        }
    }
    List<Entry> favorites() {
        List<Entry> entries=new ArrayList<>();
        for (String name:pins) try { entries.add(Entry.valueOf(name)); }
        catch (IllegalArgumentException unknown) { /* Keep newer entries on disk when downgrading. */ }
        return entries;
    }
    boolean pinned(Entry e) { return pins.contains(e.name()); }
    boolean isNew(Entry e) { return NEW.contains(e) && !seen.contains(e.name()); }
    void pin(Entry e) throws IOException {
        Set<String> next=new LinkedHashSet<>(pins);
        if (!next.remove(e.name())) next.add(e.name());
        restorePins(next);
    }
    void visited(Collection<Entry> visible) throws IOException {
        Set<String> next=new LinkedHashSet<>(seen);
        for (Entry e:visible) if (isNew(e)) next.add(e.name());
        if (seen.equals(next)) return;
        write(pins,next);
        seen.addAll(next);
    }
    private void write(Set<String> favorites,Set<String> read) throws IOException {
        if (unreadable) throw new IOException("Invalid menu preferences");
        String[] a=favorites.toArray(new String[0]), b=read.toArray(new String[0]);
        String[] history=recent.stream().map(Enum::name).toArray(String[]::new);
        ConfigFileStore.write(file,c -> {
            c.get("menu","introduced",true).set(introduced);
            c.get("menu","recent",new String[0]).set(history);
            c.get("menu","favorites",new String[0]).set(a);
            c.get("menu","seen",new String[0]).set(b);
        },c -> c.get("menu","introduced",true).getBoolean()==introduced
                && Arrays.equals(history,c.get("menu","recent",new String[0]).getStringList())
                && Arrays.equals(a,c.get("menu","favorites",new String[0]).getStringList())
                && Arrays.equals(b,c.get("menu","seen",new String[0]).getStringList()));
    }
}
