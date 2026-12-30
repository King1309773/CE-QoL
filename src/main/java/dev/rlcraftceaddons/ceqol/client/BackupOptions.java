package dev.rlcraftceaddons.ceqol.client;

import com.google.gson.*;
import dev.rlcraftceaddons.ceqol.client.tools.ToolSettings;
import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.config.PierceSettings;
import dev.rlcraftceaddons.ceqol.config.FeatureConfig;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.Group;
import dev.rlcraftceaddons.ceqol.presets.PersonalBackupService.StaleBackupException;
import java.io.*;
import java.util.*;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

/** Only fields emitted by the current writers are portable. No filenames or Forge fragments from JSON. */
public final class BackupOptions {
    private static final String MENU="menu.favorites";
    private final Map<String,String> fields;

    private BackupOptions(Map<String,String> fields) {
        this.fields=Collections.unmodifiableMap(fields);
    }

    private static Configuration schema(ToolSettings tools) {
        Configuration config=new Configuration();
        tools.write(config);
        return config;
    }

    private static Map<String,String> encodeTools(ToolSettings tools) {
        Configuration cfg=schema(tools);
        Map<String,String> result=new LinkedHashMap<>();
        for(String category:cfg.getCategoryNames()) cfg.getCategory(category).forEach((name,prop)->
                result.put(category+"."+name,prop.isList()?String.join(",",prop.getStringList()):prop.getString()));
        return result;
    }

    public static BackupOptions capture(File dir) throws IOException {
        Map<String,String> values=new LinkedHashMap<>();
        FeatureConfig flags=FeatureConfig.forBackup(dir);
        EnumSet<Feature> enabled;
        synchronized(flags) {
            enabled=flags.saved();
            flags.pierce().encode(values);
        }
        for(Feature f:Feature.values()) values.put("features."+f.key,Boolean.toString(enabled.contains(f)));
        values.putAll(encodeTools(ToolSettings.forBackup(dir)));
        values.put(MENU,NavigationState.forBackup(dir).pinList());
        return new BackupOptions(values);
    }

    public JsonObject encode() {
        JsonObject out=new JsonObject();
        fields.forEach(out::addProperty);
        return out;
    }

    private static String[] list(String s) throws IOException {
        if(s.isEmpty()) return new String[0];
        String[] values=s.split(",",-1);
        if(values.length>2048) throw new IOException("Too many entries");
        for(String value:values) if(value.length()>256 || !value.matches("[a-zA-Z0-9_.:/-]+"))
            throw new IOException("Invalid option identifier");
        if(new HashSet<>(Arrays.asList(values)).size()!=values.length) throw new IOException("Duplicate option");
        return values;
    }

    private Set<String> pins() throws IOException {
        Set<String> result=new LinkedHashSet<>();
        for(String name:list(fields.get(MENU))) {
            SettingsSearch.Entry e=SettingsSearch.Entry.valueOf(name);
            Category category=Category.of(e);
            if(category==null || !category.entries.contains(e)) throw new IOException("Unknown menu item");
            result.add(name);
        }
        return result;
    }

    private EnumSet<Feature> features() throws IOException {
        EnumSet<Feature> enabled=EnumSet.noneOf(Feature.class);
        for(Feature f:Feature.values()) {
            String s=fields.get("features."+f.key);
            if("true".equals(s)) enabled.add(f);
            else if(!"false".equals(s)) throw new IOException("Invalid feature "+f.key);
        }
        PierceSettings.decode(fields);
        return enabled;
    }

    private ToolSettings tools() throws IOException {
        Configuration cfg=schema(new ToolSettings());
        for(String category:cfg.getCategoryNames()) for(Property prop:cfg.getCategory(category).values()) {
            String key=category+"."+prop.getName();
            String s=fields.get(key);
            if(s==null) throw new IOException("Missing "+key);
            if("drops.details".equals(key)) prop.set(s.isEmpty()?new String[0]:s.split(",",-1));
            else if(prop.isList()) prop.set(list(s)); else prop.set(s);
        }
        if("true".equals(fields.get("containers.enabled")) && fields.get("containers.blocks").isEmpty())
            throw new IOException("Empty container list");
        ToolSettings tools=ToolSettings.read(cfg);
        Map<String,String> canonical=encodeTools(tools);
        if(fields.size()!=canonical.size()+Feature.values().length+PierceSettings.Option.values().length+1
                || !fields.entrySet().containsAll(canonical.entrySet())) throw new IOException("Invalid tool values");
        return tools;
    }

    public static BackupOptions decode(JsonObject document) throws IOException {
        return decode(document, PersonalBackupService.VERSION);
    }

    // Validate each legacy schema but leave settings added later out of the restore plan.
    public static BackupOptions decode(JsonObject document, int version) throws IOException {
        try {
            Map<String,String> values=new LinkedHashMap<>();
            for(Map.Entry<String,JsonElement> entry:document.entrySet()) {
                JsonPrimitive value=entry.getValue().getAsJsonPrimitive();
                if(!value.isString() || value.getAsString().length()>65536) throw new IOException("Invalid option");
                values.put(entry.getKey(),value.getAsString());
            }
            if (version < 22) {
                Map<String,String> migrated = new LinkedHashMap<>(values);
                Map<String,String> defaults = encodeTools(new ToolSettings());
                List<Feature> addedFeatures = new ArrayList<>();
                if (version < 7) Collections.addAll(addedFeatures, Feature.RAIDS_CLEANUP, Feature.CARPET_CLEANUP);
                if (version < 8) addedFeatures.add(Feature.NETHER_CLEANUP);
                if (version < 15) addedFeatures.add(Feature.MINING_RESYNC);
                addedFeatures.add(Feature.LYCANITES_PIERCE);
                for (PierceSettings.Option o:PierceSettings.Option.values())
                    if (values.containsKey(o.field())) throw new IOException("Unexpected legacy option "+o.key);
                new PierceSettings().encode(migrated);
                if (version < 21) addedFeatures.add(Feature.LYCANITES_INFERNAL);
                if (version < 20) Collections.addAll(addedFeatures, Feature.PERF_HUD, Feature.PERF_LOG, Feature.TILE_SCAN, Feature.PARTICLE_CAP, Feature.FAR_EFFECTS, Feature.FAR_CREATURES, Feature.FILTER_CHECK);
                if (version < 19) Collections.addAll(addedFeatures, Feature.SENSES_FIX, Feature.LYCANITES_INCONTROL);
                if (version < 18) addedFeatures.add(Feature.RAGE_FIX);
                if (version < 17) addedFeatures.add(Feature.LYCANITES_CHAMPIONS);
                if (version < 16) Collections.addAll(addedFeatures, Feature.STALE_PACKETS, Feature.RS_GEAR, Feature.RS_HOTBAR, Feature.RS_CONFIRM);
                for (Feature feature : addedFeatures) {
                    String key = "features." + feature.key;
                    if (values.containsKey(key)) throw new IOException("Unexpected legacy option "+key);
                    migrated.put(key, Boolean.toString(feature.defaultEnabled));
                }
                List<String> added = new ArrayList<>();
                if(version==11) Collections.addAll(added,"itemlock.SMART","itemlock.FOLLOW",
                        "itemlock.WARN","itemlock.PREVENT","itemlock.limit");
                for(String key:defaults.keySet()) {
                    if(version<13 && key.startsWith("drops.") || version<14 && Arrays.asList("drops.SELF","drops.ARROWS",
                            "drops.STAR","drops.details","drops.disabledGroups").contains(key) || version<11 && key.startsWith("itemlock.") || version<10 && key.startsWith("camera.")) added.add(key);
                }
                if (version < 9) added.add("sounds.volume");
                if (version == 4) Collections.addAll(added,"mobs.glowRange","mobs.glowLimit","mobs.avoidOverlap");
                if (version < 6) {
                    added.add("mobs.labelPriority");
                    for (String prefix : Arrays.asList("mobs.rare","mobs.champion","mobs.blight"))
                        for (String suffix : Arrays.asList("Box","Label","Glow","Color")) added.add(prefix+suffix);
                }
                for (String key : added) {
                    if (values.containsKey(key)) throw new IOException("Unexpected legacy option "+key);
                    migrated.put(key,defaults.get(key));
                }
                BackupOptions check = new BackupOptions(migrated);
                check.features(); check.tools(); check.pins();
                return new BackupOptions(values);
            }
            BackupOptions result=new BackupOptions(values);
            result.features(); result.tools(); result.pins();
            return result;
        } catch(RuntimeException ex) { throw new IOException("Invalid client settings",ex); }
    }

    public static Group group(String key) {
        if(key.startsWith("features.")) return Group.FEATURES;
        if(key.startsWith("mobs.")) return Group.MOBS;
        if(key.startsWith("sounds.")) return Group.SOUNDS;
        if(key.equals(MENU)) return Group.PINS;
        return Group.TOOLS;
    }

    public static final class Plan {
        public final BackupOptions before,after;
        public final List<String> changes;
        public String oldValue(String key) {return before.fields.get(key);}
        public String newValue(String key) {return after.fields.get(key);}
        private Plan(BackupOptions before, BackupOptions after) {
            this.before=before;this.after=after;
            List<String> keys=new ArrayList<>();
            before.fields.forEach((k,v)->{if(!v.equals(after.fields.get(k))) keys.add(k);});
            changes=Collections.unmodifiableList(keys);
        }

        public void apply(File dir, boolean reverse) throws IOException {
            if(changes.isEmpty()) return;
            BackupOptions expected=reverse?after:before, desired=reverse?before:after;
            BackupOptions live=capture(dir);
            Map<String,String> values=new LinkedHashMap<>(live.fields);
            EnumSet<Group> groups=EnumSet.noneOf(Group.class);
            for(String k:changes) {
                if(!live.fields.get(k).equals(expected.fields.get(k))) throw new StaleBackupException();
                values.put(k,desired.fields.get(k));groups.add(group(k));
            }
            BackupOptions merged=new BackupOptions(values);
            ToolSettings next=merged.tools();
            boolean toolsWritten=false,featuresWritten=false;
            FeatureConfig flags=FeatureConfig.forBackup(dir);
            try {
                if(groups.contains(Group.TOOLS)||groups.contains(Group.MOBS)||groups.contains(Group.SOUNDS)) {
                    next.restore(dir);toolsWritten=true;
                }
                if(groups.contains(Group.FEATURES)) {
                    if(!flags.saveIfUnchanged(live.features(),merged.features(),
                            PierceSettings.decode(live.fields),PierceSettings.decode(merged.fields)))throw new StaleBackupException();
                    featuresWritten=true;
                }
                if(groups.contains(Group.PINS)) NavigationState.forBackup(dir).restorePins(merged.pins());
            } catch(IOException|RuntimeException failure) {
                if(featuresWritten) try { flags.save(live.features(),PierceSettings.decode(live.fields)); }
                catch(IOException|RuntimeException ex){ failure.addSuppressed(ex); }
                if(toolsWritten) try { live.tools().restore(dir); }
                catch(IOException|RuntimeException ex){ failure.addSuppressed(ex); }
                throw failure;
            }
        }
    }

    // Legacy imports and partial undo can replace one list without replacing its filters.
    private static void retainDropFilters(Map<String,String> values) {
        String details=values.get("drops.details");
        if(details==null || details.isEmpty()) return;
        Map<String,String> rows=new HashMap<>();
        for(String row:details.split(",")) {
            int end=row.indexOf('|',row.indexOf('|')+1);
            rows.put(row.substring(0,end),row);
        }
        List<String> retained=new ArrayList<>();
        for(String kind:Arrays.asList("ITEMS","QUALITY","BOOKS")) {
            for(String id:values.get("drops."+kind).split(",")) {
                String row=rows.get(kind+"|"+id);
                if(row!=null) retained.add(row);
            }
        }
        values.put("drops.details",String.join(",",retained));
    }

    public static Plan select(File dir,BackupOptions imported,Set<Group> selected) throws IOException {
        if(imported==null || Collections.disjoint(selected,EnumSet.range(Group.FEATURES,Group.PINS)))return null;
        BackupOptions before=capture(dir);
        Map<String,String> values=new LinkedHashMap<>(before.fields);
        imported.fields.forEach((k,v)->{if(selected.contains(group(k))) values.put(k,v);});
        retainDropFilters(values);
        return new Plan(before,new BackupOptions(values));
    }

    public static Plan recorded(JsonObject before,JsonObject after,int version) throws IOException {
        return new Plan(decode(before,version),decode(after,version));
    }

    public static Plan undo(File dir,Plan saved) throws IOException {
        if(saved==null)return null;
        BackupOptions live=capture(dir);
        Map<String,String> values=new LinkedHashMap<>(live.fields);
        for(String k:saved.changes) if(live.fields.get(k).equals(saved.newValue(k)))values.put(k,saved.oldValue(k));
        if("true".equals(values.get("containers.enabled")) && values.get("containers.blocks").isEmpty()) {
            for(String key:Arrays.asList("containers.enabled","containers.blocks"))values.put(key,live.fields.get(key));
        }
        retainDropFilters(values);
        return new Plan(live,new BackupOptions(values));
    }
}
