package io.github.nbcss.createfactorycontroller.content.compat.viewer;

import io.github.nbcss.createfactorycontroller.content.compat.ResourceKeys;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Screen-side access to the installed recipe viewer's recipe pages
 */
public final class RecipeViewer {

    /** Takes non-empty gauge filters; {@link ResourceKeys#ingredientOf} gives what they stand for. */
    public interface Handler {
        /** Called every frame while the filter is hovered. */
        boolean hasRecipes(ItemStack filter);
        void showRecipes(ItemStack filter);
    }

    /** Volatile: EMI sets it from its reload thread. */
    @Nullable private static volatile Handler handler;

    private RecipeViewer() {}

    public static void setHandler(@Nullable Handler h) {
        handler = h;
    }

    /** Whether the viewer has a recipe page producing the gauge filter's item or resource. */
    public static boolean hasRecipes(ItemStack filter) {
        Handler h = handler;
        return h != null && !filter.isEmpty() && h.hasRecipes(filter);
    }

    /** Opens the viewer's recipe pages producing the gauge filter; false when there are none. */
    public static boolean showRecipes(ItemStack filter) {
        Handler h = handler;
        if (h == null || filter.isEmpty() || !h.hasRecipes(filter)) return false;
        h.showRecipes(filter);
        return true;
    }
}
