package io.github.nbcss.createfactorycontroller.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.content.logistics.stockTicker.StockTickerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.compat.fluids.FluidCompat;
import io.github.nbcss.createfactorycontroller.content.item.ProductionPatternItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StockTickerBlockEntity.class)
public class StockTickerBlockEntityMixin {

    @WrapOperation(method = "receiveStockPacket",
        at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/logistics/filter/FilterItemStack;test(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean cfc$categorizeByTarget(FilterItemStack filter, Level level, ItemStack stack,
                                           Operation<Boolean> original) {
        if (!ProductionPatternItem.isPattern(stack)) return original.call(filter, level, stack);
        ItemStack target = ProductionPatternItem.displayOf(stack);
        if (target.isEmpty()) return original.call(filter, level, stack);
        FluidStack fluid = FluidCompat.getFilterFluid(target);
        if (!fluid.isEmpty()) return filter.test(level, fluid);
        return original.call(filter, level, target);
    }
}
