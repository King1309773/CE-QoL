package dev.rlcraftceaddons.ceqol.client.tools;

import java.nio.FloatBuffer;
import java.util.*;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.*;
import net.minecraft.item.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.config.Configuration;
import org.junit.*;
import static org.junit.Assert.*;
import static dev.rlcraftceaddons.ceqol.client.tools.DropOptions.Rule.*;
import static dev.rlcraftceaddons.ceqol.client.tools.DropDetail.Group.*;

public class DropRulesTest {
    private final DropOptions o=new DropOptions();
    @BeforeClass public static void init() { Bootstrap.register(); }
    @After public void clear() { DropTosses.clear(); }

    private static ItemStack book(int level) {
        return ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(Enchantments.SHARPNESS,level));
    }
    private static ItemStack legendary(Item item) {
        ItemStack s=new ItemStack(item);
        s.getOrCreateSubCompound("Quality").setString("Name","quality.legendary.name");
        return s;
    }
    private void apply(DropOptions.Rule rule,String id,DropDetail detail) {
        o.apply(rule,Collections.singleton(id),Collections.singletonMap(id,detail));
    }

    @Test public void minimumLevelAndBookGroupOnlyAffectStoredEnchantments() {
        apply(BOOKS,"minecraft:sharpness",new DropDetail(BOOK,0xc078ff,5,"",""));
        assertFalse(o.matches(book(4)));
        assertEquals(0xc078ff,o.color(book(5)));
        assertTrue(o.matches(book(6)));
        ItemStack sword=new ItemStack(Items.IRON_SWORD);
        sword.addEnchantment(Enchantments.SHARPNESS,5);
        assertFalse(o.matches(sword));
        o.groups.remove(BOOK);
        assertFalse(o.matches(book(5)));
        assertTrue(o.matches(new ItemStack(Items.DIAMOND)));
        o.groups.add(BOOK);
        assertTrue(o.matches(book(5)));
    }

    @Test public void narrowingLegendaryDoesNotMatchAnyOtherLegendaryEquipment() {
        apply(ITEMS,"minecraft:iron_sword",new DropDetail(GEAR,0x123456,1,"quality.legendary.name",""));
        assertEquals(0x123456,o.color(legendary(Items.IRON_SWORD)));
        assertFalse(o.matches(new ItemStack(Items.IRON_SWORD)));
        assertFalse(o.matches(legendary(Items.IRON_PICKAXE)));
        o.groups.remove(GEAR);
        assertFalse(o.matches(legendary(Items.IRON_SWORD)));
    }

    @Test public void exactMatchesDamageAndNestedTagsButIgnoresCountAndKeyOrder() {
        ItemStack a=new ItemStack(Items.DYE,4,2);
        a.getOrCreateSubCompound("data").setInteger("Aa",1);
        a.getOrCreateSubCompound("data").setInteger("BB",2);
        apply(ITEMS,"minecraft:dye",new DropDetail(ORE,0,1,"",DropDetail.fingerprint(a)));
        ItemStack b=new ItemStack(Items.DYE,1,2);
        b.getOrCreateSubCompound("data").setInteger("BB",2);
        b.getOrCreateSubCompound("data").setInteger("Aa",1);
        assertEquals(0,o.color(b));
        b.setItemDamage(1);
        assertFalse(o.matches(b));
        b.setItemDamage(2);
        b.getOrCreateSubCompound("data").setByte("BB",(byte)2);
        assertFalse(o.matches(b));
        assertTrue(o.matches(a));
    }

    @Test public void settingsRoundTripAndShortcutRemovalDiscardOnlyTargetDetails() {
        apply(BOOKS,"minecraft:sharpness",new DropDetail(ACCESSORY,45,4,"",""));
        o.extras.addAll(EnumSet.allOf(DropOptions.Extra.class));
        o.groups.remove(ORE);
        Configuration cfg=new Configuration();
        o.config(cfg,true);
        DropOptions copy=new DropOptions();
        copy.config(cfg,false);
        assertTrue(o.same(copy));
        assertEquals(45,copy.color(book(5)));
        assertTrue(DropShortcut.edit(copy,book(5),true));
        assertFalse(DropShortcut.edit(copy,book(5),true));
        assertFalse(copy.matches(book(5)));
        assertTrue(DropShortcut.add(copy,book(2)));
        assertTrue(copy.matches(book(2)));
        assertTrue(DropShortcut.edit(copy,new ItemStack(Items.DIAMOND),true));
        assertTrue(copy.matches(new ItemStack(Items.NETHER_STAR)));
        assertFalse(o.matches(book(2)));
    }

    @Test(expected=IllegalArgumentException.class) public void rejectsDetailWithUnknownId() {
        Configuration cfg=new Configuration();
        cfg.get("drops","details",new String[0]).set(new String[]{"ITEMS|minecraft:apple|ORE|ffffff|1||"});
        o.config(cfg,false);
    }

    @Test public void selfSuppressionRequiresFreshNearbyIdenticalStackAndConsumesOneAction() {
        ItemStack a=new ItemStack(Items.DIAMOND);
        DropTosses.remember(a,"me",100,0,0,0);
        EntityItem drop=new EntityItem(null,0,0,0,a);
        drop.setThrower("other");
        assertFalse(DropTosses.consume(drop,101));
        drop.setThrower(null);
        assertFalse(DropTosses.consume(new EntityItem(null,0,0,0,a.copy().setStackDisplayName("other")),103));
        assertFalse(DropTosses.consume(new EntityItem(null,6,0,0,a),104));
        assertTrue(DropTosses.consume(drop,105));
        assertFalse(DropTosses.consume(drop,106));
        DropTosses.remember(a,"me",100,0,0,0);
        assertFalse(DropTosses.consume(drop,2101));
    }

    @Test public void arrowsSkipVisibleCombineNeighborsAndKeepBehindDirection() {
        LabelLayout layout=new LabelLayout(1);
        FloatBuffer identity=FloatBuffer.wrap(new float[]{1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1});
        layout.begin(identity,identity,0,0);
        DropArrows arrows=new DropArrows();
        arrows.offer(layout,0,0,0,0);
        assertEquals(0,arrows.size);
        arrows.offer(layout,3,0,0,0);
        arrows.offer(layout,2,.1,0,1);
        arrows.offer(layout,0,3,0,2);
        assertEquals(2,arrows.size);
        assertEquals(1,arrows.horizontal(0),0);
        assertEquals(-1,arrows.vertical(1),0);
        arrows.clear();
        FloatBuffer behind=identity.duplicate();
        behind.put(15,-1);
        FloatBuffer model=FloatBuffer.wrap(new float[]{1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1});
        layout.begin(model,behind,0,0);
        arrows.offer(layout,0,0,0,0);
        arrows.offer(layout,-2,0,0,0);
        assertEquals(1,arrows.vertical(0),0);
        assertEquals(-1,arrows.horizontal(1),0);
    }

    @Test public void starFollowsRulesAndDoesNotChangeTheOriginalNameOrTooltipTwice() {
        ItemStack stack=new ItemStack(Items.DIAMOND);
        List<String> lines=new ArrayList<>(Arrays.asList("Diamond","desc"));
        DropShortcut.mark(o,stack,lines);
        assertEquals("Diamond",lines.get(0));
        o.flags.add(DropOptions.Flag.ENABLED);
        DropShortcut.mark(o,stack,lines);
        DropShortcut.mark(o,stack,lines);
        assertEquals(Arrays.asList("Diamond §6★§r","desc"),lines);
        assertFalse(stack.hasDisplayName());
        o.extras.remove(DropOptions.Extra.STAR);
        lines.set(0,"Diamond");
        DropShortcut.mark(o,stack,lines);
        assertEquals("Diamond",lines.get(0));
    }

    @Test public void removalProtectsOtherVariantsAndHigherBookThresholds() {
        ItemStack sample=new ItemStack(Items.DYE,1,5);
        apply(ITEMS,"minecraft:dye",new DropDetail(ORE,56,1,"",DropDetail.fingerprint(sample)));
        assertFalse(DropShortcut.edit(o,new ItemStack(Items.DYE,1,3),true));
        assertTrue(o.matches(sample));
        assertTrue(DropShortcut.edit(o,sample,true));
        apply(BOOKS,"minecraft:sharpness",new DropDetail(BOOK,43,5,"",""));
        assertFalse(DropShortcut.edit(o,book(4),true));
        assertTrue(o.matches(book(5)));
        assertTrue(DropShortcut.edit(o,book(5),true));
    }

    @Test public void arrowOnlyKeepsCandidateColorWithoutEnablingBoxesOrLabels() {
        o.flags.clear();
        o.flags.add(DropOptions.Flag.ENABLED);
        o.extras.add(DropOptions.Extra.ARROWS);
        assertTrue(o.active());
        apply(ITEMS,"minecraft:diamond",new DropDetail(ORE,0x4287ff,1,"",""));
        DropHighlights scan=new DropHighlights();
        scan.begin(1,o);
        scan.visit(new EntityItem(null,0,0,0,new ItemStack(Items.DIAMOND)),1);
        List<MobHighlights.Mark> marks=new ArrayList<>();
        scan.finish(null,marks);
        assertEquals(1,marks.size());
        assertEquals(-1,marks.get(0).color);
        assertEquals(0x4287ff,marks.get(0).ink);
        assertFalse(marks.get(0).showLabel);
    }
}
