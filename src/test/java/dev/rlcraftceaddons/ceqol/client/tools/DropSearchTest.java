package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;
import net.minecraft.init.*;
import net.minecraft.item.*;
import net.minecraft.enchantment.EnchantmentData;
import org.junit.*;
import static org.junit.Assert.*;
import static dev.rlcraftceaddons.ceqol.client.tools.DropOptions.Rule;

public class DropSearchTest {
    @BeforeClass public static void bootstrap() { Bootstrap.register(); }
    private static DropCatalog.Row row(String id,String name) {
        return new DropCatalog.Row(id,name,id.split(":")[0],"Ice and Fire",ItemStack.EMPTY);
    }
    private static boolean match(DropCatalog.Row row,String query) {
        return row.match(DropCatalog.query(query))!=null;
    }
    @Test public void incrementalSearchKeepsLateAliasesAndDropsStaleSelections() {
        Set<String> ids=new LinkedHashSet<>(Arrays.asList("minecraft:apple","other:gone"));
        DropCatalogCache cache=new DropCatalogCache();
        DropShortcut.ingredients(()->Arrays.asList(new ItemStack(Items.APPLE).setStackDisplayName("TestVariant"),
                new ItemStack(Items.APPLE).setStackDisplayName("TestVariant II")));
        try {
            DropCatalog index=new DropCatalog(Rule.ITEMS,ids,id->id);
            DropCatalog.Matches partial=index.search("testvariant",ids,false);
            while(index.loading()) index.advance(partial);
            assertEquals(1,partial.hits.size());
            assertSame(index.find("testvariant",ids,false).get(0),partial.hits.get(0));
            int generation=cache.version();
            cache.remember(index,generation);
            Set<String> next=Collections.singleton("minecraft:diamond");
            assertSame(index,cache.open(Rule.ITEMS,next));
            assertTrue(index.find("other:gone",next,false).isEmpty());
            assertEquals(1,index.find("other:gone",ids,true).size());
            cache.invalidate();
            cache.remember(index,generation);
            assertNotSame(index,cache.open(Rule.ITEMS,Collections.emptySet()));
        } finally { DropShortcut.ingredients(Collections::emptyList); }
    }

    @Test public void variantSnapshotFailureFallsBackToRegistryAndRetries() {
        DropShortcut.unavailableIngredients();
        assertTrue(DropShortcut.variants().isEmpty());
        assertTrue(DropHealth.variantsFailed);
        DropShortcut.ingredients(()->new AbstractList<ItemStack>() {
            @Override public int size() { return 1; }
            @Override public ItemStack get(int i) {throw new ConcurrentModificationException();}
        });
        try {
            assertTrue(DropShortcut.variants().isEmpty());
            assertTrue(DropHealth.variantsFailed);
            DropCatalog index=new DropCatalog(Rule.ITEMS,Collections.emptySet(),id->id);
            while(index.loading()) index.advance();
            assertFalse(index.cacheable());
            assertFalse(index.find("minecraft:diamond",Collections.emptySet(),false).isEmpty());
        } finally { DropShortcut.ingredients(Collections::emptyList); }
        assertFalse(DropHealth.variantsFailed);
    }

    @Test public void brokenViewerAndUnknownQualityAreIndependent() {
        DropShortcut.ingredients(()->{throw new NoSuchMethodError("missing");});
        try {
            assertTrue(DropShortcut.variants().isEmpty());
            assertTrue(DropHealth.variantsFailed);
            Set<String> ids=new LinkedHashSet<>(Arrays.asList("quality.legacy.name","quality.legendary.name"));
            assertEquals(Collections.singletonList("quality.legacy.name"),
                    DropHealth.unknown(ids,Collections.singletonMap("quality.legendary.name","quality.legendary.name")));
            assertEquals(2,ids.size());
        } finally { DropShortcut.ingredients(Collections::emptyList); }
        assertFalse(DropHealth.variantsFailed);
    }

    @Test public void chineseModAndVariantQueries() {
        DropCatalog.Row base=row("iceandfire:dragon","§b冰龙");
        DropCatalog.Row red=row("iceandfire:dragon","红龙");
        base.variant(red);
        assertTrue(match(base,"@ICEANDFIRE   冰龙"));
        assertTrue(match(base,"＠ice  dragon"));
        assertTrue(match(base,"iceandfire:dragon"));
        assertFalse(match(base,"@minecraft 冰龙"));
        assertFalse(match(base,"红龙 冰龙"));
        assertSame(red,base.match(DropCatalog.query("红龙 @fire")));
        DropCatalog.Row legendary=row("quality.legendary.name","传世");
        assertTrue(match(legendary,"传奇"));
        assertTrue(match(legendary,"传世"));
        assertTrue(match(legendary,"chuanqi"));
    }
    @Test public void dictionaryFromPack() {
        DropCatalog.Row diamond=row("minecraft:diamond","钻石");
        assertTrue(match(diamond,"钻石"));
        if(Boolean.getBoolean("ceqol.testPinyin")) {
            assertTrue(match(diamond,"ZuAnShi"));
            assertTrue(match(diamond,"zs"));
            assertTrue(match(row("minecraft:mending","经验修补"),"jingyanxiubu"));
            assertTrue(match(row("minecraft:mending","经验修补"),"jyxb"));
            assertTrue(match(diamond,"@minecraft zs"));
        }
    }
    @Test public void selectionSurvivesFilteringAndMissingIdsCanBeRemoved() {
        Set<String> ids=new LinkedHashSet<>(Arrays.asList("minecraft:diamond","foreign:lost"));
        DropCatalog index=new DropCatalog(Rule.ITEMS,ids,id->id);
        while(index.loading()) index.advance();
        assertEquals(2,index.find("",ids,true).size());
        assertEquals(1,index.find("@foreign",ids,true).size());
        assertTrue(index.find("minecraft:apple",ids,true).isEmpty());
        assertFalse(index.find("minecraft:apple",ids,false).isEmpty());
        ids.remove("foreign:lost");
        assertEquals("minecraft:diamond",index.find("",ids,true).get(0).id);
        assertTrue(index.find("@foreign",ids,true).isEmpty());
    }
    @Test public void shortcutOnlyAddsAndDoesNotEnableOrReplaceOtherRules() {
        DropOptions o=new DropOptions();
        assertTrue(DropShortcut.add(o,new ItemStack(Items.APPLE)));
        assertFalse(DropShortcut.add(o,new ItemStack(Items.APPLE,8)));
        assertTrue(o.matches(new ItemStack(Items.APPLE)));
        assertTrue(o.matches(new ItemStack(Items.DIAMOND)));
        assertFalse(o.on(DropOptions.Flag.ENABLED));
        ItemStack book=ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(Enchantments.POWER,4));
        ItemEnchantedBook.addEnchantment(book,new EnchantmentData(Enchantments.UNBREAKING,2));
        ItemStack original=book.copy();
        assertTrue(DropShortcut.add(o,book));
        assertFalse(DropShortcut.add(o,book));
        assertFalse(o.rules.get(Rule.ITEMS).contains("minecraft:enchanted_book"));
        assertTrue(o.rules.get(Rule.BOOKS).containsAll(Arrays.asList("minecraft:mending","minecraft:unbreaking","minecraft:power")));
        assertTrue(ItemStack.areItemStacksEqual(original,book));
        assertTrue(o.matches(ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(Enchantments.POWER,1))));
    }
    @Test public void batchIsAtomicWhenLimitExceeded() {
        DropOptions o=new DropOptions();
        Set<String> many=new LinkedHashSet<>();
        for(int i=0;i<255;i++) many.add("a:e"+i);
        o.set(Rule.BOOKS,String.join(",",many));
        try { o.add(Rule.BOOKS,Arrays.asList("minecraft:power","minecraft:unbreaking")); fail(); }
        catch(IllegalArgumentException expected) { assertEquals(many,o.rules.get(Rule.BOOKS)); }
    }
}
