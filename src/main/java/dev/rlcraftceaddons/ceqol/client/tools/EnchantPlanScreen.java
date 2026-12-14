package dev.rlcraftceaddons.ceqol.client.tools;

import java.io.IOException;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.enchantment.*;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import org.lwjgl.input.Mouse;
import static dev.rlcraftceaddons.ceqol.client.tools.QuickActions.tr;

/** Read-only plan. Each input is identified by hotbar/main inventory slot, then by step number. */
public final class EnchantPlanScreen extends GuiScreen {
    private final List<String> lines=new ArrayList<>();
    private final List<Book> books=new ArrayList<>();
    private int scroll,rows,steps;
    private static final class Book {
        int slot,penalty,weight,applied;
        String text;
        Map<Enchantment,Integer> entries;
    }

    @Override public void initGui() {
        buttonList.clear();
        buttonList.add(new GuiButton(0,width/2-50,height-26,100,20,tr("done")));
        lines.clear(); books.clear(); steps=0;
        rows=Math.max(1,(height-67)/12);
        if(mc.player==null) return;
        ItemStack tool=mc.player.getHeldItemMainhand();
        if(tool.isEmpty() || tool.getItem()==Items.ENCHANTED_BOOK || tool.getItem()==Items.BOOK) {
            add(tr("needTool")); return;
        }
        add("§e"+tool.getDisplayName());
        Map<Enchantment,Integer> known=EnchantmentHelper.getEnchantments(tool);
        List<Book> candidates=new ArrayList<>();
        for(int i=0;i<mc.player.inventory.mainInventory.size();i++) {
            ItemStack stack=mc.player.inventory.mainInventory.get(i);
            if(stack.getItem()!=Items.ENCHANTED_BOOK) continue;
            Book b=new Book();
            b.slot=i+1;
            b.penalty=stack.getRepairCost();
            b.entries=EnchantmentHelper.getEnchantments(stack);
            if(b.entries.isEmpty()) continue;
            List<String> names=new ArrayList<>();
            for(Map.Entry<Enchantment,Integer> e:b.entries.entrySet()) {
                Enchantment ench=e.getKey();
                int lv=e.getValue(),before=known.getOrDefault(ench,0);
                names.add(ench.getTranslatedName(lv));
                int price=ench.getRarity()==Enchantment.Rarity.VERY_RARE?4:ench.getRarity()==Enchantment.Rarity.RARE?2:1;
                b.weight+=price*lv;
                b.applied+=price*Math.min(ench.getMaxLevel(),before==lv ? lv+1 : lv);
            }
            b.text=String.join(", ",names);
            candidates.add(b);
        }
        candidates.sort(Comparator.comparingInt((Book b)->b.applied).reversed());
        Set<Enchantment> accepted=new HashSet<>();
        List<String> skipped=new ArrayList<>();
        for(Book b:candidates) {
            String reason=null;
            Set<Enchantment> test=new HashSet<>(accepted);
            test.addAll(known.keySet());
            for(Map.Entry<Enchantment,Integer> e:b.entries.entrySet()) {
                Enchantment ench=e.getKey();
                int level=known.getOrDefault(ench,0);
                if(!ench.canApply(tool) || !tool.getItem().isBookEnchantable(tool,mc.player.inventory.mainInventory.get(b.slot-1)))
                    reason=tr("notApplicable");
                else if(level>=ench.getMaxLevel() || level>e.getValue()) reason=tr("noUpgrade");
                else if(accepted.contains(ench)) reason=tr("repeatBook");
                for(Enchantment other:test) if(other!=ench && !ench.isCompatibleWith(other)) {
                    reason=tr("conflict",other.getTranslatedName(1)); break;
                }
                if(reason!=null) break;
                test.add(ench);
            }
            if(reason==null) { books.add(b); accepted.addAll(b.entries.keySet()); }
            else skipped.add("§7#"+b.slot+" "+b.text+" §c"+reason);
        }
        if(books.isEmpty()) add(tr("noBooks"));
        else {
            int size=books.size()+1;
            int[] penalties=new int[size],weights=new int[size],applied=new int[size];
            penalties[0]=tool.getRepairCost();
            for(int i=1;i<size;i++) {
                Book b=books.get(i-1);
                penalties[i]=b.penalty; weights[i]=b.weight; applied[i]=b.applied;
                add("§b#"+b.slot+" §f"+b.text);
            }
            AnvilRoute path=AnvilRoute.solve(penalties,weights,applied);
            add("§e"+tr("estimate",path.total));
            describe(path);
        }
        if(!skipped.isEmpty()) {add("§e"+tr("unused"));for(String s:skipped)add(s);}
        add("§7"+tr("planNote"));
        move(0);
    }

    private void add(String line) { lines.addAll(fontRenderer.listFormattedStringToWidth(line,Math.max(40,width-36))); }
    private String describe(AnvilRoute r) {
        if(r.left==null) return r.first==0 ? tr("held") : "#"+books.get(r.first-1).slot;
        String a=describe(r.left), b=describe(r.right);
        int step=++steps;
        add((r.cost>=40?"§c":"§f")+tr("step",step,a,b,r.cost));
        return tr("result",step);
    }

    private void move(int delta) { scroll=Math.max(0,Math.min(lines.size()-rows,scroll+delta)); }
    @Override public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        move(-Integer.signum(Mouse.getEventDWheel())*3);
    }
    @Override protected void keyTyped(char c,int k) throws IOException {
        if(k==200 || k==208) move(k==200?-1:1);
        else super.keyTyped(c,k);
    }
    @Override public void drawScreen(int x,int y,float f) {
        drawDefaultBackground();
        String range=lines.size()>rows ? "  "+(scroll+1)+"–"+(scroll+rows)+" / "+lines.size() : "";
        drawCenteredString(fontRenderer,tr("PLAN")+range,width/2,9,0xffffff);
        for(int i=0;i<rows && i+scroll<lines.size();i++) drawString(fontRenderer,lines.get(i+scroll),18,27+i*12,0xffffff);
        super.drawScreen(x,y,f);
    }
    @Override protected void actionPerformed(GuiButton b) {mc.displayGuiScreen(null);}
}
