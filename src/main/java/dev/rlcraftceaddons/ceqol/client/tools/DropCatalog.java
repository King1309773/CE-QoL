package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;
import net.minecraft.client.resources.I18n;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import static dev.rlcraftceaddons.ceqol.client.tools.DropOptions.Rule;

/** One completed item index can be shared by successive pickers. Resolve mod names, translations and aliases once, on the client thread. */
final class DropCatalog {
    static final class Row {
        final String id, name, mod, origin;
        final ItemStack icon;
        private final String keywords;
        private List<Row> variants;
        private Set<String> names;

        Row(String id,String name,String source,String mod,ItemStack icon) {
            this.id=id;
            this.name=clean(name);
            this.icon=icon;
            this.mod=mod;
            origin=lower(source+" "+mod);
            String terms=lower(this.name);
            if("quality.legendary.name".equals(id)) terms+=" 传奇 传世 chuanqi chuanshi cq cs";
            keywords=lower(id)+" "+String.join(" ",SearchSupport.withReadings(Collections.singletonList(terms)));
        }

        private boolean named(String value) {
            return name.equals(value) || names!=null && names.contains(value);
        }

        void variant(Row row) {
            if(variants==null) {
                variants=new ArrayList<>();
                names=new HashSet<>();
            }
            names.add(row.name);
            variants.add(row);
        }

        Row match(String[] words) {
            if(accept(words)) return this;
            if(variants!=null) for(Row row:variants) if(row.accept(words)) return row;
            return null;
        }

        private boolean accept(String[] words) {
            for(String word:words) {
                if(word.startsWith("@")) {
                    if(!origin.contains(word.substring(1))) return false;
                } else if(!keywords.contains(word)) return false;
            }
            return true;
        }
    }

    private static String lower(String s) { return s.toLowerCase(Locale.ROOT); }
    private static String clean(String s) {
        return TextFormatting.getTextWithoutFormattingCodes(s).replace('\n',' ').replace('\r',' ').trim();
    }
    static String[] query(String input) {
        return lower(input.replace('＠','@')).trim().split("\\s+");
    }

    // A query belongs to one picker. Never cache search words or selections across screens.
    static final class Matches {
        final List<Row> hits=new ArrayList<>();
        private final Set<String> found=new HashSet<>();
        private final Set<String> filter;
        private final String[] words;
        Matches(String input,Set<String> filter) {
            this.filter=filter;
            words=query(input);
        }
        void offer(Row row) {
            if(filter!=null && !filter.contains(row.id) || found.contains(row.id)) return;
            Row hit=row.match(words);
            if(hit!=null) {
                found.add(row.id);
                hits.add(hit);
            }
        }
    }

    private Matches incremental;
    private final Rule rule;
    private final Map<String,Row> rows=new LinkedHashMap<>();
    private final Map<String,String> sources=new HashMap<>();
    private Iterator<Item> items;
    private Iterator<ItemStack> variants;
    private final java.util.function.Function<String,String> modName;

    DropCatalog(Rule rule,Set<String> selected) {
        this(rule,selected,ToolTips::name);
    }

    DropCatalog(Rule rule,Set<String> selected,java.util.function.Function<String,String> modName) {
        this.modName=modName;
        this.rule=rule;
        switch(rule) {
            case ITEMS:
                for(String id:selected) {
                    ResourceLocation key=new ResourceLocation(id);
                    if(Item.REGISTRY.containsKey(key)) item(Item.REGISTRY.getObject(key));
                }
                items=Item.REGISTRY.iterator();
                break;
            case BOOKS:
                for(Enchantment ench:Enchantment.REGISTRY) {
                    if(ench.getRegistryName()==null) continue;
                    ResourceLocation id=ench.getRegistryName();
                    try {
                        put(id.toString(),I18n.format(ench.getName()),id.getNamespace(),
                                ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(ench,1)));
                    } catch(RuntimeException | LinkageError invalid) {
                        put(id.toString(),id.toString(),id.getNamespace(),new ItemStack(Items.ENCHANTED_BOOK));
                    }
                }
                break;
            case QUALITY:
                for(Map.Entry<String,String> entry:DropHealth.qualityKeys().entrySet())
                    put(entry.getKey(),I18n.format(entry.getValue()),"qualitytools",new ItemStack(Items.IRON_PICKAXE));
                break;
        }
    }

    // Missing IDs belong to the user's selection, not to the reusable catalog.
    Matches search(String input,Set<String> selected,boolean only) {
        Matches result=new Matches(input,only?selected:null);
        for(String id:selected) {
            Row known=rows.get(id);
            if(known!=null) {
                if(only) result.offer(known);
            } else {
                String source=rule==Rule.QUALITY?"qualitytools":new ResourceLocation(id).getNamespace();
                result.offer(new Row(id,rule==Rule.QUALITY?I18n.format(id):id,source,
                        sources.computeIfAbsent(source,modName),ItemStack.EMPTY));
            }
        }
        if(!only) for(Row row:rows.values()) result.offer(row);
        return result;
    }

    private void put(String id,String name,String source,ItemStack icon) {
        String mod=sources.computeIfAbsent(source,modName);
        Row row=new Row(id,name,source,mod,icon);
        rows.put(id,row);
        if(incremental!=null) incremental.offer(row);
    }

    private void item(Item item) {
        if(item==null || item==Items.AIR || item.getRegistryName()==null) return;
        ResourceLocation key=item.getRegistryName();
        String id=key.toString();
        if(rows.containsKey(id)) return;
        try {
            ItemStack stack=new ItemStack(item);
            put(id,stack.getDisplayName(),key.getNamespace(),stack);
        } catch(RuntimeException | LinkageError invalid) {
            put(id,id,key.getNamespace(),ItemStack.EMPTY);
        }
    }

    private void variant(ItemStack stack) {
        String id=ItemIdentity.id(stack);
        if(id==null || stack.getItem()==Items.ENCHANTED_BOOK) return;
        Row base=rows.get(id);
        if(base!=null && stack.getMetadata()==0 && !stack.hasTagCompound() && !base.icon.isEmpty()) return;
        String name=clean(stack.getDisplayName());
        if(base!=null && base.named(name)) return;
        String source=stack.getItem().getRegistryName().getNamespace();
        if(base==null || base.icon.isEmpty()) put(id,name,source,stack.copy());
        else {
            Row extra=new Row(id,name,source,base.mod,stack.copy());
            base.variant(extra);
            if(incremental!=null) incremental.offer(extra);
        }
    }

    boolean cacheable() { return rule==Rule.ITEMS && !loading() && !DropHealth.variantsFailed; }
    boolean loading() { return items!=null || variants!=null; }

    // Keep slow mod callbacks out of the render loop. Snapshot the HEI list before iterating its variants across ticks.
    void advance(Matches matches) {
        incremental=matches;
        try { advance(); }
        finally { incremental=null; }
    }

    void advance() {
        long start=System.nanoTime();
        do {
            if(items!=null) {
                if(items.hasNext()) item(items.next());
                else {
                    items=null;
                    variants=DropShortcut.variants().iterator();
                }
            } else if(variants!=null && variants.hasNext()) {
                try { variant(variants.next()); }
                catch(RuntimeException | LinkageError brokenStack) { /* Registry entry remains searchable. */ }
            } else { variants=null; return; }
        } while(System.nanoTime()-start<2000000);
    }

    List<Row> find(String input,Set<String> selected,boolean selectedOnly) {
        return search(input,selected,selectedOnly).hits;
    }
}
