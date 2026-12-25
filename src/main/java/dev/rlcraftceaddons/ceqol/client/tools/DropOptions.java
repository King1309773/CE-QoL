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
    private final Set<ResourceLocation> registeredItems=new HashSet<>();
    private final Set<ResourceLocation> enchantments=new HashSet<>();

    private void index() {
        registeredItems.clear();
        enchantments.clear();
        for(String id:rules.get(Rule.ITEMS)) registeredItems.add(new ResourceLocation(id));
        for(String id:rules.get(Rule.BOOKS)) enchantments.add(new ResourceLocation(id));
    }

    List<String> missing() {
        List<String> result=new ArrayList<>();
        for(ResourceLocation id:registeredItems) if(!Item.REGISTRY.containsKey(id)) result.add(id.toString());
        for(ResourceLocation id:enchantments) if(!Enchantment.REGISTRY.containsKey(id)) result.add(id.toString());
        Collections.sort(result);
        return result;
    }
    int range=32;
    DropOptions() {
        for(Flag f:Flag.values()) set(f,f.initial);
        for(Rule r:Rule.values()) rules.put(r,new LinkedHashSet<>(Arrays.asList(r.defaults)));
        index();
    }
    boolean active() {
        return on(Flag.ENABLED) && (on(Flag.BOX) || on(Flag.LABEL) || on(Flag.GLOW)
                || on(Flag.ALERT) || on(Flag.SOUND));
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
        index();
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
        if(write) cfg.get("drops","range",32).set(range);
        else range=cfg.getInt("range","drops",32,4,128,"");
    }
    void copyFrom(DropOptions src) {
        flags.clear(); flags.addAll(src.flags); range=src.range;
        src.rules.forEach((r,v)->rules.put(r,new LinkedHashSet<>(v)));
        index();
    }
    boolean same(DropOptions o) { return flags.equals(o.flags) && rules.equals(o.rules) && range==o.range; }

    boolean matches(ItemStack stack) {
        if(stack.isEmpty()) return false;
        if(registeredItems.contains(stack.getItem().getRegistryName())) return true;
        String quality=ItemIdentity.quality(stack);
        if(!quality.isEmpty() && rules.get(Rule.QUALITY).contains(quality.toLowerCase(Locale.ROOT))) return true;
        if(stack.getItem()!=Items.ENCHANTED_BOOK || enchantments.isEmpty()) return false;
        for(Enchantment enchant:EnchantmentHelper.getEnchantments(stack).keySet())
            if(enchant!=null && enchantments.contains(enchant.getRegistryName())) return true;
        return false;
    }
}
