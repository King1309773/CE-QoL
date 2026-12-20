package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.client.SettingsSearch.Entry;
import dev.rlcraftceaddons.ceqol.config.ConfigFileStore;
import java.io.File;
import java.io.IOException;
import java.util.*;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.common.Loader;

/** Persist explicit choices, keep transient page positions in memory, never touch gameplay profiles. */
final class NavigationState {
    private static final EnumSet<Entry> NEW = EnumSet.of(Entry.BAUBLE_REFILL, Entry.BAUBLE_REROLL,
            Entry.SCROLL_TOOLTIPS, Entry.WARN_WITHER, Entry.WARN_GORGON, Entry.WARN_ELDER,
            Entry.RAIDS_CLEANUP, Entry.CARPET_CLEANUP, Entry.NETHER_CLEANUP);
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
    private boolean unreadable;

    NavigationState(File file) {
        this.file=file;
        if (!file.isFile()) return;
        try {
            Configuration c=ConfigFileStore.read(file);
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
        ConfigFileStore.write(file,c -> {
            c.get("menu","favorites",new String[0]).set(a);
            c.get("menu","seen",new String[0]).set(b);
        },c -> Arrays.equals(a,c.get("menu","favorites",new String[0]).getStringList())
                && Arrays.equals(b,c.get("menu","seen",new String[0]).getStringList()));
    }
}
