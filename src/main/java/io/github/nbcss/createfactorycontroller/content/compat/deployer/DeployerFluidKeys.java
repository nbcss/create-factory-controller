package io.github.nbcss.createfactorycontroller.content.compat.deployer;

import io.github.nbcss.createfactorycontroller.api.FluidKeyProvider;
import io.github.nbcss.createfactorycontroller.content.compat.DeployerCompat;
import io.github.nbcss.createfactorycontroller.content.logistics.BackedKeyProvider;
import io.github.nbcss.createfactorycontroller.content.logistics.LogisticsBackend;
import net.liukrast.deployer.lib.logistics.packager.StockInventoryType;
import net.liukrast.deployer.lib.registry.DeployerRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/** Keys of one fluid-valued Deployer stock type: {@link DeployerCompat#STOCK_KEY}s holding that type's fluid. */
public final class DeployerFluidKeys implements FluidKeyProvider, BackedKeyProvider {

    private final ResourceLocation stockType;
    private final LogisticsBackend backend;
    @Nullable private StockInventoryType<?, ?, ?> type;

    DeployerFluidKeys(ResourceLocation stockType) {
        this.stockType = stockType;
        backend = new DeployerBackend<>(stockType, this::fluidOf);
    }

    /** A key of {@code stockType} holding {@code fluid}; empty when either is missing. */
    public static ItemStack key(ResourceLocation stockType, FluidStack fluid) {
        StockInventoryType<?, ?, ?> type = DeployerRegistries.STOCK_INVENTORY.get(stockType);
        if (fluid.isEmpty() || type == null || DeployerCompat.STOCK_KEY == null) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(DeployerCompat.STOCK_KEY.get());
        stack.set(DeployerCompat.STOCK_VALUE.get(), new StockValue(type, fluid.copyWithAmount(1)));
        return stack;
    }

    @Nullable
    private StockValue valueOf(ItemStack stack) {
        StockValue value = DeployerCompat.STOCK_KEY != null && stack.is(DeployerCompat.STOCK_KEY.get())
            ? stack.get(DeployerCompat.STOCK_VALUE.get()) : null;
        if (value == null) return null;
        if (type == null) type = DeployerRegistries.STOCK_INVENTORY.get(stockType);
        return value.type() == type ? value : null;
    }

    @Override
    public boolean isKey(ItemStack stack) {
        return valueOf(stack) != null;
    }

    @Override
    public FluidStack fluidOf(ItemStack stack) {
        return valueOf(stack) instanceof StockValue value && value.value() instanceof FluidStack fluid
            ? fluid.copy() : FluidStack.EMPTY;
    }

    @Override
    public ItemStack keyOf(FluidStack fluid) {
        return key(stockType, fluid);
    }

    @Override
    public LogisticsBackend backend() {
        return backend;
    }
}
