package dev.rlcraftceaddons.ceqol.compat.client;

import java.util.*;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.inventory.ContainerEnchantment;
import net.minecraft.item.ItemStack;

/** Per-container snapshots. Neither an entry nor its value references a player or a world. */
public final class OfferLedger {
    private static final Map<ContainerEnchantment,OfferLedger> tables=new WeakHashMap<>();
    private final List<List<EnchantmentData>> rows=new ArrayList<>(Collections.nCopies(3,Collections.emptyList()));
    private final int[] costs=new int[3];
    private final ItemStack input;
    private final int seed;
    private boolean unreliable;

    private OfferLedger(ContainerEnchantment table) {
        input=table.getSlot(0).getStack().copy();
        seed=table.xpSeed;
    }

    private static volatile java.util.function.BooleanSupplier enabled=()->false;

    public static void observeWhen(java.util.function.BooleanSupplier setting) {
        enabled=setting;
    }

    public static synchronized void record(List<EnchantmentData> data,ContainerEnchantment table,int row,int cost) {
        if(!enabled.getAsBoolean() || row<0 || row>=3 || cost<=0 || data==null || table.inventorySlots.isEmpty()) return;
        OfferLedger ledger=tables.get(table);
        if(ledger!=null && ledger.unreliable) return;
        if(ledger==null || ledger.seed!=table.xpSeed
                || !ItemStack.areItemStacksEqual(ledger.input,table.getSlot(0).getStack())) {
            ledger=new OfferLedger(table);
            tables.put(table,ledger);
        } else if(ledger.costs[row]==cost && !same(ledger.rows.get(row),data)) {
            ledger.unreliable=true;
            org.apache.logging.log4j.LogManager.getLogger("CE QoL").warn("Enchantment offer changed. Using clues for this table session.");
            return;
        }
        List<EnchantmentData> copy=new ArrayList<>();
        for(EnchantmentData d:data) {
            if(d==null || d.enchantment==null) return;
            copy.add(new EnchantmentData(d.enchantment,d.enchantmentLevel));
        }
        ledger.costs[row]=cost;
        ledger.rows.set(row,Collections.unmodifiableList(copy));
    }

    static boolean same(List<EnchantmentData> a,List<EnchantmentData> b) {
        if(b==null || a.size()!=b.size()) return false;
        for(int i=0;i<a.size();i++) {
            EnchantmentData x=a.get(i),y=b.get(i);
            if(y==null || x.enchantment!=y.enchantment || x.enchantmentLevel!=y.enchantmentLevel) return false;
        }
        return true;
    }

    public static synchronized List<List<EnchantmentData>> read(ContainerEnchantment table) {
        OfferLedger ledger=tables.get(table);
        if(ledger==null || ledger.unreliable || table.xpSeed!=ledger.seed
                || !ItemStack.areItemStacksEqual(ledger.input,table.getSlot(0).getStack())) return null;
        List<List<EnchantmentData>> result=new ArrayList<>(3);
        for(int i=0;i<3;i++) result.add(ledger.costs[i]==table.enchantLevels[i]?ledger.rows.get(i):Collections.emptyList());
        return result;
    }
}
