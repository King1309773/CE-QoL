package dev.rlcraftceaddons.ceqol.compat.drops;

import dev.rlcraftceaddons.ceqol.client.tools.DropShortcut;
import java.lang.ref.WeakReference;
import java.util.Collections;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.ingredients.IIngredientRegistry;
import mezz.jei.api.ingredients.VanillaTypes;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.item.ItemStack;

/** Installed by the optional viewer plugin. Do not keep a previous recipe registry alive. */
final class DropViewer {
    static void ingredients(IIngredientRegistry registry) {
        WeakReference<IIngredientRegistry> ref=new WeakReference<>(registry);
        DropShortcut.ingredients(() -> {
            IIngredientRegistry live=ref.get();
            return live==null ? Collections.emptyList() : live.getAllIngredients(VanillaTypes.ITEM);
        });
    }

    static void attach(IJeiRuntime runtime) {
        WeakReference<IJeiRuntime> ref=new WeakReference<>(runtime);
        DropShortcut.viewer(screen -> hovered(ref.get(),screen));
    }

    // null permits a container fallback. EMPTY consumes no input while typing or over a non-item.
    static ItemStack hovered(IJeiRuntime live,GuiScreen screen) {
        if(live==null) return null;
        if(live.getIngredientListOverlay().hasKeyboardFocus()) return ItemStack.EMPTY;
        Object object=live.getIngredientListOverlay().getIngredientUnderMouse();
        if(object==null) {
            try {
                mezz.jei.api.IBookmarkOverlay bookmarks=live.getBookmarkOverlay();
                if(bookmarks!=null) object=bookmarks.getIngredientUnderMouse();
            }
            catch(NoSuchMethodError absent) { /* Earlier JEI releases have no bookmark overlay. */ }
        }
        if(object==null && screen!=null && live.getRecipesGui()==screen) object=live.getRecipesGui().getIngredientUnderMouse();
        if(object==null) return null;
        return object instanceof ItemStack?(ItemStack)object:ItemStack.EMPTY;
    }
}
