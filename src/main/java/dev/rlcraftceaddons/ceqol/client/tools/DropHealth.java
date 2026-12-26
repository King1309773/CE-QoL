package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;
import net.minecraftforge.fml.common.Loader;
import static dev.rlcraftceaddons.ceqol.client.tools.DropScreen.tr;

/** Check optional providers independently. An unreadable pool is not evidence of a missing key. */
final class DropHealth {
    static boolean hoverFailed, variantsFailed, viewerReady, qualityFailed;

    static Map<String,String> qualityKeys() {
        qualityFailed=false;
        if(!Loader.isModLoaded("qualitytools")) return Collections.emptyMap();
        try { return Pools.read(); }
        catch(RuntimeException | LinkageError incompatible) {
            qualityFailed=true;
            return Collections.emptyMap();
        }
    }

    static List<String> unknown(Set<String> selected,Map<String,String> available) {
        List<String> missing=new ArrayList<>(selected);
        missing.removeAll(available.keySet());
        return missing;
    }

    static void warnings(List<String> lines,DropOptions o) {
        if(Loader.isModLoaded("jei")) {
            if(!viewerReady || hoverFailed) lines.add(tr("viewerFailed"));
            if(variantsFailed) lines.add(tr("variantsFailed"));
        }
        Set<String> selected=new LinkedHashSet<>(o.rules.get(DropOptions.Rule.QUALITY));
        for(DropDetail d:o.details.get(DropOptions.Rule.ITEMS).values()) if(!d.quality.isEmpty()) selected.add(d.quality);
        if(selected.isEmpty()) return;
        if(!Loader.isModLoaded("qualitytools")) {
            lines.add(tr("noQuality"));
            return;
        }
        Map<String,String> available=qualityKeys();
        if(qualityFailed || available.isEmpty()) lines.add(tr("qualityFailed"));
        else for(String id:unknown(selected,available)) lines.add(tr("missingQuality",id));
    }

    private static final class Pools {
        static Map<String,String> read() {
            Map<String,String> keys=new LinkedHashMap<>();
            for(com.tmtravlr.qualitytools.config.QualityType pool:
                    com.tmtravlr.qualitytools.config.ConfigLoader.qualityTypes.values()) {
                if(pool==null || pool.qualities==null) continue;
                for(com.tmtravlr.qualitytools.config.QualityEntry entry:pool.qualities) {
                    if(entry==null || entry.name==null || entry.name.equalsIgnoreCase("normal")) continue;
                    String id=entry.name.toLowerCase(Locale.ROOT);
                    if(id.matches("[a-z0-9_./-]{1,256}")) keys.putIfAbsent(id,entry.name);
                }
            }
            return keys;
        }
    }
}
