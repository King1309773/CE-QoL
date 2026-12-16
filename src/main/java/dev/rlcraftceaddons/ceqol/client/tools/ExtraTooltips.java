package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class ExtraTooltips {
    static final ClientTools.Owner DEBRIS = SearchSupport.owner("ExtraTooltip");
    private static final Map<Enchantment,List<Enchantment>> conflicts = new IdentityHashMap<>();

    @SubscribeEvent
    public void tooltip(ItemTooltipEvent event) {
        if (!Feature.EXTRA_TOOLTIPS.enabled() || event.getItemStack().isEmpty()) return;
        Minecraft mc=Minecraft.getMinecraft();
        if (mc.player==null || !GameSettings.isKeyDown(mc.gameSettings.keyBindSneak)) return;
        append(event.getItemStack(),event.getToolTip());
    }

    static int bookPrice(Enchantment.Rarity rarity) {
        return rarity == Enchantment.Rarity.VERY_RARE ? 4 : rarity == Enchantment.Rarity.RARE ? 2 : 1;
    }

    static void append(ItemStack stack,List<String> lines) {
        if (!Feature.EXTRA_TOOLTIPS.enabled() || stack.isEmpty() || DEBRIS.active()) return;
        if (stack.getItem()==Items.ENCHANTED_BOOK) {
            Map<Enchantment,Integer> books=EnchantmentHelper.getEnchantments(stack);
            long cost=0;
            for (Map.Entry<Enchantment,Integer> entry:books.entrySet())
                cost+=(long)bookPrice(entry.getKey().getRarity())*entry.getValue();
            if (cost>0) lines.add(line("cost",cost));
            if (books.size()==1) addConflicts(lines,books.keySet().iterator().next());
        }
        int work=stack.getRepairCost();
        if (work>0 && !Loader.isModLoaded("enchantmentcontrol"))
            lines.add(line("work",work,32-Integer.numberOfLeadingZeros(work)));
        ResourceLocation id=stack.getItem().getRegistryName();
        if (id==null || !"xpbook".equals(id.getNamespace())) return;
        int xp=-1;
        if ("xp_book".equals(id.getPath())) xp=Math.max(0,1395-stack.getItemDamage());
        if ("xp_tome".equals(id.getPath()) && stack.hasTagCompound() && stack.getTagCompound().hasKey("xp",99))
            xp=stack.getTagCompound().getInteger("xp");
        if (xp>=0) lines.add(line("xp",xp,level(xp)));
    }

    private static void addConflicts(List<String> lines,Enchantment enchantment) {
        // Cache registry comparisons only. Translate at display time so language changes take effect.
        List<Enchantment> matches=conflicts.computeIfAbsent(enchantment,book->{
            List<Enchantment> result=new ArrayList<>();
            for (Enchantment candidate:Enchantment.REGISTRY) {
                if (candidate!=book && !book.isCompatibleWith(candidate)) result.add(candidate);
            }
            return result;
        });
        if (matches.isEmpty()) return;
        Minecraft mc=Minecraft.getMinecraft();
        int width=Math.min(260,Math.max(100,new net.minecraft.client.gui.ScaledResolution(mc).getScaledWidth()-36));
        String prefix=line("conflict","");
        StringBuilder text=new StringBuilder(prefix);
        boolean first=true;
        for (Enchantment e:matches) {
            String name=TextFormatting.getTextWithoutFormattingCodes(I18n.format(e.getName())).replace("§","");
            if (!first && mc.fontRenderer.getStringWidth(text+", "+name)>width) {
                lines.add(text.toString());
                text=new StringBuilder(TextFormatting.GRAY+"  ");
                first=true;
            }
            if (!first) text.append(", ");
            text.append(name);
            first=false;
        }
        lines.add(text.toString());
    }

    private static String line(String key,Object... values) {
        return TextFormatting.GRAY + I18n.format("ceqol.extra."+key,values);
    }

    // Invert vanilla total XP using integer thresholds. Even the largest legal tome takes 15 steps.
    static int level(int xp) {
        int lo=0, hi=32768;
        while (hi-lo>1) {
            int n=(lo+hi)>>>1;
            long total=n<=16 ? (long)n*(n+6) : n<=31 ? (5L*n*n-81L*n+720)/2 : (9L*n*n-325L*n+4440)/2;
            if (total<=xp) lo=n;
            else hi=n;
        }
        return lo;
    }
}
