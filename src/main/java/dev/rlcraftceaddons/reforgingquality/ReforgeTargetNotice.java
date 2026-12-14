package dev.rlcraftceaddons.reforgingquality;

import com.tmtravlr.qualitytools.QualityToolsHelper;
import java.util.Objects;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.Constants.NBT;

/** Matches a manual reforge request to the integrated server's slot update. */
final class ReforgeTargetNotice {
    private static final int RESPONSE_TICKS = 60;
    private ItemStack equipment = ItemStack.EMPTY, material = ItemStack.EMPTY;
    private int remaining;

    void request(ItemStack equipment, ItemStack material) {
        if (equipment.isEmpty()) return;
        this.equipment = equipment.copy();
        this.material = material.copy();
        remaining = RESPONSE_TICKS;
    }

    String poll(ItemStack current, ItemStack currentMaterial) {
        if (remaining == 0) return null;
        if (!sameEquipment(equipment, current)) {
            cancel();
            return null;
        }
        NBTTagCompound result = quality(current);
        if (result.equals(quality(equipment)) && ItemStack.areItemStacksEqual(material, currentMaterial)) {
            if (--remaining == 0) cancel();
            return null;
        }
        cancel();
        String id = result.getString(QualityToolsHelper.TAG_NAME_NAME);
        return id.isEmpty() ? null : id;
    }

    void cancel() {
        remaining = 0;
        equipment = material = ItemStack.EMPTY;
    }

    static String qualityId(ItemStack stack) {
        return quality(stack).getString(QualityToolsHelper.TAG_NAME_NAME);
    }

    private static NBTTagCompound quality(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag == null ? new NBTTagCompound() : tag.getCompoundTag(QualityToolsHelper.TAG_NAME_QUALITY);
    }

    static boolean sameEquipment(ItemStack before, ItemStack current) {
        return !current.isEmpty() && before.isItemEqual(current) && before.getCount() == current.getCount()
                && Objects.equals(baseTag(before), baseTag(current));
    }

    private static NBTTagCompound baseTag(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || tag.isEmpty()) return null;
        if (!tag.hasKey(QualityToolsHelper.TAG_NAME_QUALITY, NBT.TAG_COMPOUND)) return tag;
        NBTTagCompound base = tag.copy();
        base.removeTag(QualityToolsHelper.TAG_NAME_QUALITY);
        return base.isEmpty() ? null : base;
    }
}
