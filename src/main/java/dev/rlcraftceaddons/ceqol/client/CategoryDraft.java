package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.client.SettingsSearch.Entry;
import dev.rlcraftceaddons.ceqol.client.tools.ToolSwitch;
import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.config.FeatureConfig;
import java.io.IOException;
import java.util.*;

/** Keep the two existing stores independent. Only the displayed switches can be reset. */
final class CategoryDraft {
    private static final Map<Entry,ToolSwitch> TOOLS = new EnumMap<>(Entry.class);
    static {
        for (ToolSwitch t:ToolSwitch.values()) TOOLS.put(Entry.valueOf(t.name()),t);
    }
    static ToolSwitch tool(Entry e) { return TOOLS.get(e); }
    static boolean toggle(Entry e) { return e.feature!=null || tool(e)!=null; }
    static boolean initial(Entry e) { return e.feature!=null && e.feature.defaultEnabled; }
    final EnumMap<Entry,Boolean> edits = new EnumMap<>(Entry.class);
    private EnumSet<Feature> saved;
    CategoryDraft(EnumSet<Feature> saved) { this.saved=saved.clone(); }
    void refresh(EnumSet<Feature> current) {
        saved=current.clone();
        edits.entrySet().removeIf(it -> it.getValue()==saved(it.getKey()));
    }
    boolean saved(Entry e) { return e.feature!=null ? saved.contains(e.feature) : tool(e)!=null && tool(e).enabled(); }
    boolean on(Entry e) { return edits.containsKey(e) ? edits.get(e) : saved(e); }
    void set(Entry e,boolean on) {
        if (!toggle(e)) throw new IllegalArgumentException(e.name());
        if (saved(e)==on) edits.remove(e); else edits.put(e,on);
    }
    void defaults(Category category) {
        for (Entry e:category.entries) if (toggle(e)) set(e,initial(e));
    }

    boolean save(FeatureConfig config) throws IOException {
        EnumSet<Feature> after=saved.clone();
        Map<ToolSwitch,Boolean> tools=new EnumMap<>(ToolSwitch.class);
        for (Map.Entry<Entry,Boolean> change:edits.entrySet()) {
            Entry e=change.getKey();
            if (e.feature==null) tools.put(tool(e),change.getValue());
            else if (change.getValue()) after.add(e.feature);
            else after.remove(e.feature);
        }
        synchronized (config) {
            if (!config.saved().equals(saved)) return false;
            boolean changed=!after.equals(saved);
            if (changed && !config.saveIfUnchanged(saved,after)) return false;
            try { ToolSwitch.apply(tools); }
            catch (IOException | RuntimeException failure) {
                if (changed) config.save(saved);
                throw failure;
            }
        }
        NavigationState.record(edits.keySet());
        saved=after;
        edits.clear();
        return true;
    }
}
