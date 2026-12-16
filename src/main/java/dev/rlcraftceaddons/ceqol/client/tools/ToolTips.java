package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

/** Content origins refer to the sounds, mobs or mechanics, not required dependencies. */
final class ToolTips {
    private ToolTips() {}

    private static String tr(String key, Object... args) {
        return I18n.format("ceqol.tools." + key, args);
    }

    // Keep catalog entries identifiable even in packs without the optional mod.
    static String name(String namespace) {
        switch (namespace) {
            case "minecraft": return tr("vanilla");
            case "ceqol": return "CE QoL";
            case "lycanitesmobs": return "Lycanites Mobs";
            case "dsurround": return "Dynamic Surroundings";
            case "quark": return "Quark";
            case "trumpetskeleton": return "Trumpet Skeleton";
            case "iceandfire": return "Ice and Fire";
            case "firstaid": return "First Aid";
            case "enhancedvisuals": return "Enhanced Visuals";
            case "moremod": return "Jason's more rf bauble";
            case "defiledlands": return "Defiled Lands";
            case "artifacts": return "RLArtifacts";
            case "familiarfauna": return "Familiar Fauna";
            case "charm": return "Charm";
            case "champions": return "Champions";
            case "scalinghealth": return "Scaling Health";
            case "qualitytools": return "Quality Tools";
            case "xaerominimap": return "Xaero's Minimap";
            default:
                ModContainer mod = Loader.instance().getIndexedModList().get(namespace);
                return mod == null ? namespace : mod.getName();
        }
    }

    private static void append(List<String> lines, String text) {
        for (String line : text.replace("\\n", "\n").split("\n")) {
            if (!line.isEmpty()) lines.add("§7" + line);
        }
    }

    static List<String> content(String title, String description, String... resources) {
        List<String> lines = new ArrayList<>();
        lines.add(title);
        append(lines, description);
        Set<String> namespaces = new LinkedHashSet<>();
        for (String id : resources) {
            int colon = id.indexOf(':');
            namespaces.add(colon < 0 ? id : id.substring(0, colon));
        }
        if (namespaces.size() == 1) {
            lines.add("§b" + tr("origin", name(namespaces.iterator().next())));
        } else if (!namespaces.isEmpty()) {
            lines.add("§b" + tr("origin", "").trim());
            for (String namespace : namespaces) lines.add("§b  · " + name(namespace));
        }
        return lines;
    }

    static List<String> sound(SoundPreset p) {
        String key = "tip." + p.name();
        String text = I18n.hasKey("ceqol.tools." + key) ? tr(key) + "\n" : "";
        return content(tr("sound." + p.name()), text + tr("events", p.ids.length), p.ids);
    }

    static String singleSource(String... ids) {
        if (ids.length == 0) return "";
        String prefix = ids[0].substring(0, ids[0].indexOf(':') + 1);
        if (prefix.isEmpty() || prefix.equals("minecraft:")) return "";
        for (String id : ids) if (!id.startsWith(prefix)) return "";
        return name(prefix.substring(0, prefix.length() - 1));
    }

    static String rareSource(MobOptions.Rare mob) {
        if (mob == MobOptions.Rare.GOLD) return name("defiledlands");
        return singleSource(mob.ids.toArray(new String[0]));
    }

    static List<String> rare(MobOptions.Rare mob) {
        String title = tr("mobs." + mob.name());
        if (mob == MobOptions.Rare.GOLD) return content(title, tr("mobs.tip50"), "defiledlands");
        if (mob == MobOptions.Rare.LIBRARIAN) return content(title, tr("mobs.tip55"), "minecraft");
        return content(title, String.join("\n", mob.ids), mob.ids.toArray(new String[0]));
    }

    static List<String> action(ToolSettings.Action action, boolean binding) {
        String origin;
        switch (action) {
            case PLAN: case PREVIEW: origin = "minecraft"; break;
            case AUTO: origin = "qualitytools"; break;
            case POINT: origin = "xaerominimap"; break;
            default: origin = "ceqol";
        }
        return content(tr(action.name()), tr(binding ? "bindHint" : "help." + action.name()), origin);
    }
}
