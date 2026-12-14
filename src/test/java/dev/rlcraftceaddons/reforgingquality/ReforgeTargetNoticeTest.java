package dev.rlcraftceaddons.reforgingquality;

import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.*;

public class ReforgeTargetNoticeTest {
    @BeforeClass public static void bootstrap() { Bootstrap.register(); }

    @Test public void needsConfirmedSlotChangeAndAcceptsSameQualityWhenMaterialWasSpent() {
        ReforgeTargetNotice notice = new ReforgeTargetNotice();
        ItemStack tool = pickaxe("legendary");
        ItemStack ingots = new ItemStack(Items.IRON_INGOT, 2);
        notice.request(tool, ingots);
        assertNull(notice.poll(tool, ingots));
        assertEquals("legendary", notice.poll(tool, new ItemStack(Items.IRON_INGOT)));
        assertNull(notice.poll(tool, new ItemStack(Items.IRON_INGOT)));
    }

    @Test public void canceledRequestAndDifferentToolNeverReportAHIt() {
        ReforgeTargetNotice notice = new ReforgeTargetNotice();
        ItemStack tool = pickaxe("old");
        ItemStack ingots = new ItemStack(Items.IRON_INGOT, 2);
        notice.request(tool, ingots);
        notice.cancel();
        assertNull(notice.poll(pickaxe("legendary"), ingots));
        notice.request(tool, ingots);
        ItemStack other = pickaxe("legendary");
        other.setStackDisplayName("A different pickaxe");
        assertNull(notice.poll(other, ingots));
        assertNull(notice.poll(pickaxe("legendary"), ingots));
    }

    @Test public void acceptsFirstQualityOnAnItemWithAnEmptyCompound() {
        ReforgeTargetNotice notice = new ReforgeTargetNotice();
        ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
        tool.setTagCompound(new NBTTagCompound());
        ItemStack ingots = new ItemStack(Items.IRON_INGOT, 2);
        notice.request(tool, ingots);
        assertEquals("legendary", notice.poll(pickaxe("legendary"), ingots));
    }

    private static ItemStack pickaxe(String quality) {
        ItemStack stack = new ItemStack(Items.IRON_PICKAXE);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("Name", quality);
        stack.setTagInfo("Quality", tag);
        return stack;
    }
}
