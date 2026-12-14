package net.minecraft.item;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;
public class ItemStack {
    public static final ItemStack field_190927_a=new ItemStack(null);
    public static final ItemStack EMPTY=field_190927_a;
    public final Item item;
    public int maxDamage=1000, damage=0;
    public boolean unbreakable;
    public String tag;
    public boolean func_77984_f(){return item!=null && maxDamage>0 && !unbreakable;}
    public int func_77958_k(){return maxDamage;}
    public int func_77952_i(){return damage;}
    public int func_190916_E(){return item==null ? 0 : 1;}
    public final AtomicInteger rightClicks=new AtomicInteger();
    public ItemStack(Item item){this.item=item;}
    public Item func_77973_b(){return item;}
    public boolean func_190926_b(){return item==null;}
    public static boolean func_77970_a(ItemStack left,ItemStack right){
        return Objects.equals(left.tag,right.tag) && left.unbreakable==right.unbreakable;
    }
    public ActionResult<ItemStack> func_77957_a(World world,EntityPlayer player,EnumHand hand){
        rightClicks.incrementAndGet();return new ActionResult<ItemStack>(this);
    }
}
