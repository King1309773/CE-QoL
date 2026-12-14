package dev.rlcraftceaddons.reforgingquality;

import com.tmtravlr.qualitytools.QualityToolsHelper;
import com.tmtravlr.qualitytools.config.ConfigLoader;
import com.tmtravlr.qualitytools.config.QualityEntry;
import com.tmtravlr.qualitytools.config.QualityType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

final class QualityCandidates {
    private static final QualityCandidates EMPTY = new QualityCandidates(null, null, Collections.emptyList(), null);
    final QualityType pool;
    final String poolId;
    final List<QualityInfo> entries;
    final Float recordedLuck;

    private QualityCandidates(QualityType pool, String poolId, List<QualityInfo> entries, Float recordedLuck) {
        this.pool = pool;
        this.poolId = poolId;
        this.entries = entries;
        this.recordedLuck = recordedLuck;
    }

    static QualityCandidates read(ItemStack stack) {
        ItemStack preview = stack.copy();
        Map.Entry<String, QualityType> pool = matchingPool(preview);
        return pool == null ? EMPTY : readType(preview, pool.getValue(), pool.getKey());
    }

    static Map.Entry<String, QualityType> matchingPool(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (stack.getItem().getItemStackLimit(stack) != 1 && !ConfigLoader.allowStackableItems) {
            return null;
        }
        // The station uses the first matching type in QualityTools' own iteration order.
        for (Map.Entry<String, QualityType> pool : ConfigLoader.qualityTypes.entrySet()) {
            QualityType type = pool.getValue();
            if (type != null && type.itemMatches(stack)) {
                return pool;
            }
        }
        return null;
    }

    private static QualityCandidates readType(ItemStack preview, QualityType type, String poolId) {
        NBTTagList slots = new NBTTagList();
        for (String slot : type.slots) {
            slots.appendTag(new NBTTagString(slot));
        }

        List<QualityEntry> eligible = new ArrayList<>();
        boolean validPool = true;
        for (QualityEntry entry : type.qualities) {
            if (entry == null || entry.name == null) {
                validPool = false;
            } else if (!"normal".equalsIgnoreCase(entry.name)) {
                eligible.add(entry);
            }
        }
        if (eligible.isEmpty()) return new QualityCandidates(type, poolId, Collections.emptyList(), null);

        ReforgeLuck luck = ReforgeLuck.forStack(preview);
        int[] weights = new int[eligible.size()];
        long total = 0;
        if (validPool && luck != null) {
            for (int i = 0; i < eligible.size(); i++) {
                weights[i] = luck.weight(eligible.get(i));
                if (weights[i] < 0) {
                    total = 0;
                    break;
                }
                total += weights[i];
            }
        }
        // QualityTools sums weights in an int and uses one bounded random draw.
        boolean knownOdds = total > 0 && total <= Integer.MAX_VALUE;
        List<QualityInfo> candidates = new ArrayList<>(eligible.size());
        for (int i = 0; i < eligible.size(); i++) {
            QualityEntry entry = eligible.get(i);
            if ((knownOdds ? weights[i] : entry.weight) <= 0) continue;
            preview.setTagInfo(QualityToolsHelper.TAG_NAME_QUALITY, makeTag(entry, slots));
            candidates.add(QualityInfo.read(preview, knownOdds ? weights[i] / (double) total : Double.NaN, entry));
        }
        Float recordedLuck = knownOdds && luck.modified() ? luck.value() : null;
        return new QualityCandidates(type, poolId, Collections.unmodifiableList(candidates), recordedLuck);
    }

    private static NBTTagCompound makeTag(QualityEntry entry, NBTTagList slots) {
        NBTTagList modifiers = new NBTTagList();
        for (Map.Entry<String, AttributeModifier> attribute : entry.attributeMap.entries()) {
            NBTTagCompound modifier = SharedMonsterAttributes.writeAttributeModifierToNBT(attribute.getValue());
            modifier.setString(QualityToolsHelper.TAG_NAME_ATTRIBUTE_NAME, attribute.getKey());
            modifiers.appendTag(modifier);
        }

        NBTTagCompound tag = new NBTTagCompound();
        tag.setString(QualityToolsHelper.TAG_NAME_NAME, entry.name);
        tag.setString(QualityToolsHelper.TAG_NAME_COLOR, entry.color.getFriendlyName());
        tag.setTag(QualityToolsHelper.TAG_NAME_SLOTS, slots);
        tag.setTag(QualityToolsHelper.TAG_NAME_ATTRIBUTE_MODIFIERS, modifiers);
        return tag;
    }
}
