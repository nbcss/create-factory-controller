package io.github.nbcss.createfactorycontroller.api;

import io.github.nbcss.createfactorycontroller.content.compat.fluids.FluidCompat;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Keys of {@link ResourceType#FLUID}: a virtual item carrying a fluid type, counted in mB. Beyond the generic keys,
 * fluid keys show as their fluid and are built from fluid containers and JEI fluids.
 */
public interface FluidKeyProvider extends ResourceKeyProvider {

    /** The fluid carried by {@code key}, or {@link FluidStack#EMPTY} if it isn't one of these keys. */
    FluidStack fluidOf(ItemStack key);

    /**
     * The key for {@code fluid} (never empty; its amount is ignored). It must equal, components included, the key
     * this mod's packagers report to the network, or stock and requests won't match.
     */
    ItemStack keyOf(FluidStack fluid);

    @Override
    default ResourceType type() {
        return ResourceType.FLUID;
    }

    @Override
    default ItemStack keyFromCarried(ItemStack carried) {
        FluidStack fluid = FluidCompat.fluidInContainer(carried);
        return fluid.isEmpty() ? ItemStack.EMPTY : keyOf(fluid);
    }

    @Override
    default ItemStack keyFromIngredient(Object ingredient) {
        return ingredient instanceof FluidStack fluid && !fluid.isEmpty() ? keyOf(fluid) : ItemStack.EMPTY;
    }

    @Override
    default Object ingredientFromKey(ItemStack key) {
        return fluidOf(key);
    }
}
