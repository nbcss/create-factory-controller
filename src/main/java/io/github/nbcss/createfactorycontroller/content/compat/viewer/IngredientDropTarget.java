package io.github.nbcss.createfactorycontroller.content.compat.viewer;

import net.minecraft.client.renderer.Rect2i;

import java.util.List;

/** A screen taking ingredients dragged from a recipe viewer's item list. */
public interface IngredientDropTarget {

    /** A drop area in screen coords; the screen may move it in place while the drag lasts. */
    record Target(Rect2i area, Runnable onDrop) {}

    /** The areas accepting {@code ingredient}, an {@code ItemStack}, {@code FluidStack} or another mod's resource stack. */
    List<Target> dropTargets(Object ingredient);
}
