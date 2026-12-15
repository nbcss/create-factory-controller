package io.github.nbcss.createfactorycontroller.content.compat.gas;

import io.github.nbcss.createfactorycontroller.api.ResourceKeyProvider;
import io.github.nbcss.createfactorycontroller.api.ResourceType;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.VirtualGasItems;

import java.util.List;

/**
 * Create: Crafted Beginning's gas key, its virtual gas item. The only class touching CCB's types; instantiated by
 * {@code BuiltInResources} solely when CCB is loaded (it's {@code compileOnly}).
 */
public final class CcbGasKeys implements ResourceKeyProvider {

    @Override
    public ResourceType type() {
        return ResourceType.GAS;
    }

    @Override
    public boolean isKey(ItemStack stack) {
        return VirtualGasItems.isVirtualItem(stack);
    }

    /** Built by CCB itself so its components match the keys gas packagers report to the network. */
    @Override
    public ItemStack keyFromCarried(ItemStack carried) {
        if (isKey(carried)) return carried.copyWithCount(1);
        List<ItemStack> keys = VirtualGasItems.createVirtualItems(carried);
        return keys.size() == 1 ? keys.getFirst().copyWithCount(1) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack keyFromIngredient(Object ingredient) {
        return ingredient instanceof GasStack gas && !gas.isEmpty() ? VirtualGasItems.createVirtualItem(gas) : ItemStack.EMPTY;
    }

    @Override
    public Object ingredientFromKey(ItemStack key) {
        return VirtualGasItems.readGasSample(key);
    }
}
