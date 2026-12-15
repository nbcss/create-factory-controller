package io.github.nbcss.createfactorycontroller.api;

import net.minecraft.world.item.ItemStack;

/**
 * A mod's resource keys: virtual items carrying a resource that its packagers report to Create's item logistics,
 * counted in {@link #type()}'s base unit (1 item count = 1 base unit). Register with
 * {@link RegisterControllerResourcesEvent#registerKeys} so such keys measure as that type, and pass to
 * {@link GaugeConfiguration.Builder#keys} to add a gauge that builds them. Fluids use {@link FluidKeyProvider}.
 */
public interface ResourceKeyProvider {

    /** The type of these keys; must be registered first. */
    ResourceType type();

    /** Whether {@code stack} is one of these keys. */
    boolean isKey(ItemStack stack);

    /**
     * The key for a held item: the key itself, or a container holding exactly one resource; else
     * {@link ItemStack#EMPTY}. Count 1, equal (components included) to the key this mod's packagers report.
     */
    ItemStack keyFromCarried(ItemStack carried);

    /**
     * The key for a recipe-viewer ingredient, else {@link ItemStack#EMPTY}. It is JEI's ingredient, or an
     * {@code EmiStack} for a resource only EMI lists.
     */
    default ItemStack keyFromIngredient(Object ingredient) {
        return ItemStack.EMPTY;
    }

    /** The reverse of {@link #keyFromIngredient}: what {@code key} is looked up as in a recipe viewer. */
    default Object ingredientFromKey(ItemStack key) {
        return key;
    }
}
