package dev.rlcraftceaddons.ceqol.config;

import java.io.File;
import java.io.IOException;
import java.util.EnumSet;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;

public final class FeatureConfig {
    public static final String FILE_NAME = "ceqol-features.cfg";
    private static final String CATEGORY = "features";
    private static volatile FeatureConfig instance;

    private volatile PierceSettings pierce=new PierceSettings();
    public PierceSettings pierce() { return pierce; }
    private final File file;
    private EnumSet<Feature> saved = defaults();

    private static EnumSet<Feature> defaults() {
        EnumSet<Feature> enabled = EnumSet.allOf(Feature.class);
        enabled.removeIf(feature -> !feature.defaultEnabled);
        return enabled;
    }

    public static FeatureConfig forBackup(File directory) throws IOException {
        File target = new File(directory, FILE_NAME);
        FeatureConfig loaded = instance;
        FeatureConfig disk = new FeatureConfig(target, false);
        if (disk.unreadable) throw new IOException("Unreadable feature settings");
        if (loaded != null && loaded.file.getCanonicalFile().equals(target.getCanonicalFile())) {
            if (!disk.saved.equals(loaded.saved()) || !disk.pierce.equals(loaded.pierce)) throw new IOException("Feature settings changed on disk");
            return loaded;
        }
        return disk;
    }

    private boolean unreadable;
    private final boolean publish;
    FeatureConfig(File file) { this(file, true); }
    private FeatureConfig(File file, boolean publish) {
        this.publish = publish;
        this.file = file;
        try {
            if (file.isFile()) {
                Configuration config = ConfigFileStore.read(file);
                pierce=PierceSettings.read(config);
                for (Feature feature : Feature.values()) {
                    if (config.get(CATEGORY, feature.key, feature.defaultEnabled).getBoolean()) saved.add(feature);
                    else saved.remove(feature);
                }
            }
        } catch (IOException | RuntimeException failure) {
            unreadable = true;
            saved = defaults();
            pierce=new PierceSettings();
            LogManager.getLogger("CE QoL").warn("Could not read {}, using defaults", file, failure);
        }
        if (publish) for (Feature feature : Feature.values()) feature.activate(saved.contains(feature));
    }

    public static FeatureConfig get() {
        FeatureConfig loaded = instance;
        if (loaded != null) return loaded;
        synchronized (FeatureConfig.class) {
            if (instance == null) instance = new FeatureConfig(new File(Loader.instance().getConfigDir(), FILE_NAME));
            return instance;
        }
    }

    public synchronized EnumSet<Feature> saved() { return saved.clone(); }

    public synchronized boolean saveIfUnchanged(EnumSet<Feature> before, EnumSet<Feature> edited) throws IOException {
        if (!saved.equals(before)) return false;
        save(edited);
        return true;
    }

    public synchronized void save(EnumSet<Feature> edited) throws IOException {
        save(edited,pierce);
    }

    public synchronized boolean saveIfUnchanged(EnumSet<Feature> before, EnumSet<Feature> edited,
                                                 PierceSettings old, PierceSettings options) throws IOException {
        if (!saved.equals(before) || !pierce.equals(old)) return false;
        save(edited,options);
        return true;
    }

    public synchronized void save(EnumSet<Feature> edited, PierceSettings options) throws IOException {
        EnumSet<Feature> next = edited.clone();
        ConfigFileStore.write(file, config -> {
            options.write(config);
            for (Feature feature : Feature.values()) {
                Property value = config.get(CATEGORY, feature.key, feature.defaultEnabled);
                if (value.getBoolean() != next.contains(feature)) value.set(next.contains(feature));
            }
        }, config -> {
            for (Feature feature : Feature.values()) {
                if (!config.hasKey(CATEGORY, feature.key)
                        || config.get(CATEGORY, feature.key, true).getBoolean() != next.contains(feature)) return false;
            }
            return options.equals(PierceSettings.read(config));
        });
        pierce=options;
        saved = next;
        for (Feature feature : Feature.values()) {
            if (publish && !feature.restart) feature.activate(saved.contains(feature));
        }
    }
}
