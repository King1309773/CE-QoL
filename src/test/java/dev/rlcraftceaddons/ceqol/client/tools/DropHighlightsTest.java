package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.*;
import static org.junit.Assert.*;

public class DropHighlightsTest {
    @BeforeClass public static void loadRegistry() { Bootstrap.register(); }

    @Test public void matchesAnyFilterWithoutEditingTags() {
        DropOptions options=new DropOptions();
        assertTrue(options.matches(new ItemStack(Items.DIAMOND)));
        ItemStack tool=new ItemStack(Items.IRON_PICKAXE);
        assertFalse(options.matches(tool));
        assertFalse(tool.hasTagCompound());
        NBTTagCompound quality=new NBTTagCompound(),tag=new NBTTagCompound();
        quality.setString("Name","quality.legendary.name");
        tag.setTag("Quality",quality);
        tool.setTagCompound(tag);
        NBTTagCompound before=tag.copy();
        assertTrue(options.matches(tool));
        assertEquals(before,tag);
        options.set(DropOptions.Rule.QUALITY,"");
        assertFalse(options.matches(tool));
        assertTrue(options.matches(ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(Enchantments.MENDING,1))));
        assertFalse(options.matches(ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(Enchantments.POWER,1))));
        tool.addEnchantment(Enchantments.MENDING,1);
        assertFalse(options.matches(tool));
    }

    @Test public void indexesFollowChangesAndWarnAboutUnavailableContent() {
        DropOptions options=new DropOptions();
        assertTrue(options.missing().isEmpty());
        options.set(DropOptions.Rule.ITEMS,"foreign:gem,apple");
        options.set(DropOptions.Rule.BOOKS,"foreign:power");
        DropOptions copy=new DropOptions();
        copy.copyFrom(options);
        assertTrue(copy.matches(new ItemStack(Items.APPLE)));
        assertFalse(copy.matches(new ItemStack(Items.DIAMOND)));
        assertEquals(Arrays.asList("foreign:gem","foreign:power"),copy.missing());
        copy.set(DropOptions.Rule.ITEMS,"");
        assertFalse(copy.matches(new ItemStack(Items.APPLE)));
        assertTrue(options.matches(new ItemStack(Items.APPLE)));
    }

    @Test public void worldResetRemovesPendingTargetsAndGlows() throws Exception {
        java.lang.reflect.Field field=MobGlow.class.getDeclaredField("items");
        field.setAccessible(true);
        Set<?> glowing=(Set<?>)field.get(null);
        DropHighlights scan=new DropHighlights();
        DropOptions options=new DropOptions();
        options.set(DropOptions.Flag.ALERT,false);
        options.set(DropOptions.Flag.GLOW,true);
        List<MobHighlights.Mark> marks=new ArrayList<>();
        try {
            for(int pass=0;pass<12;pass++) {
                scan.begin(1,options);
                for(int i=32;i>=1;i--) {
                    EntityItem drop=new EntityItem(null,0,0,0,new ItemStack(Items.DIAMOND));
                    scan.visit(drop,i*i);
                }
                scan.finish(null,marks);
                assertEquals(24,marks.size());
                assertEquals(6,glowing.size());
                assertEquals(1,marks.get(0).distance,0);
                assertEquals(24,marks.get(23).distance,0);
                marks.clear();
                scan.begin(6,options);
                EntityItem next=new EntityItem(null,0,0,0,new ItemStack(Items.DIAMOND));
                scan.visit(next,32*32);
                scan.reset(true);
                MobGlow.reset(null);
                scan.finish(null,marks);
                assertTrue(marks.isEmpty());
                assertTrue(glowing.isEmpty());
                scan.begin(1,options);
                scan.visit(next,33*33);
                scan.finish(null,marks);
                assertTrue(marks.isEmpty());
            }
        } finally { MobGlow.reset(null); }
    }
}
