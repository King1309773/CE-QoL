package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.config.Configuration;

final class DropOptions {
    static final String PREFIX="ceqol.tools.drops.";
    enum Flag {
        ENABLED(false), LOCKED(true), BOX(true), GLOW(false), LABEL(true), ALERT(true), SOUND(false);
        final boolean initial;
        Flag(boolean initial) { this.initial=initial; }
    }
    enum Rule {
        ITEMS("minecraft:diamond","minecraft:nether_star"),
        QUALITY("quality.legendary.name"), BOOKS("minecraft:mending");
        final String[] defaults;
        Rule(String... defaults) { this.defaults=defaults; }
    }
    final EnumSet<Flag> flags=EnumSet.noneOf(Flag.class);
    final EnumMap<Rule,Set<String>> rules=new EnumMap<>(Rule.class);
    private final Map<ResourceLocation,DropDetail> registeredItems=new HashMap<>();
    private final Map<ResourceLocation,DropDetail> enchantments=new HashMap<>();

    final EnumSet<DropDetail.Group> groups=EnumSet.allOf(DropDetail.Group.class);
    enum Extra { SELF, ARROWS, STAR }
    final EnumSet<Extra> extras=EnumSet.of(Extra.STAR);
    final EnumMap<Rule,Map<String,DropDetail>> details=new EnumMap<>(Rule.class);
    DropDetail detail(Rule r,String id) { return details.get(r).getOrDefault(id,DropDetail.initial(r)); }

    private String[] encoded() {
        List<String> rows=new ArrayList<>();
        for(Rule r:Rule.values()) for(String id:rules.get(r)) {
            DropDetail d=details.get(r).get(id);
            if(d!=null && !d.encode().equals(DropDetail.initial(r).encode()))
                rows.add(r+"|"+id+"|"+d.encode());
        }
        if(String.join(",",rows).length()>65536) throw new IllegalArgumentException("Drop filters too long");
        return rows.toArray(new String[0]);
    }

    private void decode(String[] rows) {
        for(Map<String,DropDetail> map:details.values()) map.clear();
        for(String row:rows) {
            String[] parts=row.split("\\|",-1);
            if(parts.length!=7) throw new IllegalArgumentException("Invalid drop filter");
            Rule r=Rule.valueOf(parts[0]);
            if(!rules.get(r).contains(parts[1]) || details.get(r).put(parts[1],DropDetail.parse(r,parts))!=null)
                throw new IllegalArgumentException("Unrecognized or repeated drop filter");
        }
        encoded();
    }

    private void index() {
        registeredItems.clear();
        enchantments.clear();
        for(String id:rules.get(Rule.ITEMS)) registeredItems.put(new ResourceLocation(id),detail(Rule.ITEMS,id));
        for(String id:rules.get(Rule.BOOKS)) enchantments.put(new ResourceLocation(id),detail(Rule.BOOKS,id));
    }

    List<String> missing() {
        List<String> result=new ArrayList<>();
        for(ResourceLocation id:registeredItems.keySet()) if(!Item.REGISTRY.containsKey(id)) result.add(id.toString());
        for(ResourceLocation id:enchantments.keySet()) if(!Enchantment.REGISTRY.containsKey(id)) result.add(id.toString());
        Collections.sort(result);
        return result;
    }
    int range=32;
    DropOptions() {
        for(Rule r:Rule.values()) details.put(r,new LinkedHashMap<>());
        for(Flag f:Flag.values()) set(f,f.initial);
        for(Rule r:Rule.values()) rules.put(r,new LinkedHashSet<>(Arrays.asList(r.defaults)));
        index();
    }
    boolean active() {
        return on(Flag.ENABLED) && (on(Flag.BOX) || on(Flag.LABEL) || on(Flag.GLOW)
                || on(Flag.ALERT) || on(Flag.SOUND) || extras.contains(Extra.ARROWS));
    }
    boolean on(Flag f) { return flags.contains(f); }
    void set(Flag f,boolean value) { if(value) flags.add(f); else flags.remove(f); }
    void set(Rule r,String raw) {
        Set<String> values=new LinkedHashSet<>();
        ToolSettings.parseIds(values,r!=Rule.QUALITY,raw);
        if(values.size()>256 || raw.length()>4096 || String.join(",",values).length()>4096) throw new IllegalArgumentException("Too many drop rules");
        for(String id:values) if(id.length()>256 || r==Rule.QUALITY && id.contains(":"))
            throw new IllegalArgumentException(id);
        rules.put(r,values);
        details.get(r).keySet().retainAll(values);
        index();
    }
    /** Validate the whole edit before changing the published filter, including multi-enchantment books. */
    boolean add(Rule rule,Collection<String> ids) {
        Set<String> before=rules.get(rule);
        if(before.containsAll(ids)) return false;
        Set<String> next=new LinkedHashSet<>(before);
        next.addAll(ids);
        set(rule,String.join(",",next));
        return !before.equals(rules.get(rule));
    }

    void apply(Rule r,Set<String> selected,Map<String,DropDetail> edits) {
        DropOptions next=new DropOptions();
        next.copyFrom(this);
        next.set(r,String.join(",",selected));
        for(String id:selected) {
            DropDetail d=edits.get(id);
            if(d==null) continue;
            next.details.get(r).put(id,d);
            // The editor warns before narrowing a global quality to the selected item(s).
            if(!d.quality.isEmpty()) {
                next.rules.get(Rule.QUALITY).remove(d.quality);
                next.details.get(Rule.QUALITY).remove(d.quality);
            }
        }
        next.encoded();
        copyFrom(next);
    }

    void config(Configuration cfg,boolean write) {
        for(Flag f:Flag.values()) {
            net.minecraftforge.common.config.Property p=cfg.get("drops",f.name(),f.initial);
            if(write) p.set(on(f)); else set(f,p.getBoolean());
        }
        for(Rule r:Rule.values()) {
            net.minecraftforge.common.config.Property p=cfg.get("drops",r.name(),r.defaults);
            if(write) p.set(rules.get(r).toArray(new String[0]));
            else set(r,String.join(",",p.getStringList()));
        }
        for(Extra f:Extra.values()) {
            net.minecraftforge.common.config.Property prop=cfg.get("drops",f.name(),f==Extra.STAR);
            if(write) prop.set(extras.contains(f));
            else if(prop.getBoolean()) extras.add(f); else extras.remove(f);
        }
        net.minecraftforge.common.config.Property disabled=cfg.get("drops","disabledGroups",new String[0]);
        net.minecraftforge.common.config.Property filters=cfg.get("drops","details",new String[0]);
        if(write) {
            disabled.set(EnumSet.complementOf(groups).stream().map(Enum::name).toArray(String[]::new));
            filters.set(encoded());
        } else {
            groups.addAll(EnumSet.allOf(DropDetail.Group.class));
            for(String g:disabled.getStringList()) groups.remove(DropDetail.Group.valueOf(g));
            decode(filters.getStringList());
            index();
        }
        if(write) cfg.get("drops","range",32).set(range);
        else range=cfg.getInt("range","drops",32,4,128,"");
    }
    void copyFrom(DropOptions src) {
        extras.clear(); extras.addAll(src.extras);
        groups.clear(); groups.addAll(src.groups);
        src.details.forEach((r,v)->details.put(r,new LinkedHashMap<>(v)));
        flags.clear(); flags.addAll(src.flags); range=src.range;
        src.rules.forEach((r,v)->rules.put(r,new LinkedHashSet<>(v)));
        index();
    }
    boolean same(DropOptions o) { return flags.equals(o.flags) && rules.equals(o.rules) && range==o.range
            && groups.equals(o.groups) && extras.equals(o.extras) && Arrays.equals(encoded(),o.encoded()); }

    boolean matches(ItemStack stack) { return color(stack)>=0; }

    int color(ItemStack stack) {
        if(stack.isEmpty()) return -1;
        ResourceLocation id=stack.getItem().getRegistryName();
        DropDetail item=registeredItems.get(id);
        if(item!=null && groups.contains(item.group) && item.accepts(stack)) return item.color;
        String quality=ItemIdentity.quality(stack).toLowerCase(Locale.ROOT);
        if(!quality.isEmpty() && rules.get(Rule.QUALITY).contains(quality)) {
            DropDetail d=detail(Rule.QUALITY,quality);
            if(groups.contains(d.group)) return d.color;
        }
        if(stack.getItem()==Items.ENCHANTED_BOOK && !enchantments.isEmpty()) {
            for(Map.Entry<Enchantment,Integer> entry:EnchantmentHelper.getEnchantments(stack).entrySet()) {
                if(entry.getKey()==null) continue;
                ResourceLocation key=entry.getKey().getRegistryName();
                DropDetail d=enchantments.get(key);
                if(d==null) continue;
                if(groups.contains(d.group) && entry.getValue()>=d.level) return d.color;
            }
        }
        return -1;
    }
}
