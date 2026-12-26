package dev.rlcraftceaddons.ceqol.compat.drops;

import java.lang.reflect.Proxy;
import java.util.function.Function;
import mezz.jei.api.*;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import org.junit.*;
import static org.junit.Assert.*;

public class DropViewerTest {
    @BeforeClass public static void init() { Bootstrap.register(); }

    private static <T> T mock(Class<T> type,Function<String,Object> methods) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},
                (p,m,a)->methods.apply(m.getName())));
    }

    @Test public void searchFocusAndNonItemNeverFallThroughToAnInventorySlot() {
        ItemStack apple=new ItemStack(Items.APPLE);
        ItemStack gem=new ItemStack(Items.DIAMOND);
        Object[] inputs={false,gem,apple};
        IIngredientListOverlay overlay=mock(IIngredientListOverlay.class,
                name->name.equals("hasKeyboardFocus")?inputs[0]:inputs[1]);
        IBookmarkOverlay bookmarks=mock(IBookmarkOverlay.class,name->inputs[2]);
        IJeiRuntime runtime=mock(IJeiRuntime.class,
                name->name.equals("getIngredientListOverlay")?overlay:bookmarks);
        assertSame(gem,DropViewer.hovered(runtime,null));
        inputs[0]=true;
        assertSame(ItemStack.EMPTY,DropViewer.hovered(runtime,null));
        inputs[0]=false;
        inputs[1]="not an item";
        assertSame(ItemStack.EMPTY,DropViewer.hovered(runtime,null));
        inputs[1]=null;
        assertSame(apple,DropViewer.hovered(runtime,null));
        inputs[2]=null;
        assertNull(DropViewer.hovered(runtime,null));
        assertNull(DropViewer.hovered(null,null));
    }
}
