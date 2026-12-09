package io.github.nbcss.createfactorycontroller.content.compat;

import io.github.nbcss.createfactorycontroller.content.compat.deployer.DeployerFluidKeys;
import io.github.nbcss.createfactorycontroller.content.compat.deployer.StockValue;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * The seam between this mod and the optional Deployer mod. Deployer adds the Stock Keeper tab system
 * ({@code KeeperTabScreen}/{@code TabsWidget}, registered via {@code ClientRegisterHelpers}), the generic order
 * dispatch path ({@code LogisticsGenericManager}) that this mod's Production Orders feature hooks into, and the generic
 * stock types that {@code GaugeConfiguration.Builder#deployerStock} gauges measure.
 *
 * <p>Deployer is a soft dependency: every reference to its classes is reached only through a branch guarded by
 * {@link #isLoaded()} (or, for the order-dispatch mixin, skipped by {@code CfcMixinPlugin}), so the JVM never resolves
 * a Deployer class when it's absent. When Deployer is present the Production Orders page is a keeper tab and its
 * generic dispatch is intercepted by {@code LogisticsGenericManagerMixin}; when it's absent the page is reached via an
 * in-GUI button on the Stock Keeper and order dispatch is intercepted at Create's static broadcast by
 * {@code LogisticsManagerMixin}.</p>
 */
public final class DeployerCompat {

    public static final String MODID = "deployer";

    /** The virtual key item of every Deployer stock type, holding a {@link StockValue}; null without Deployer. */
    @Nullable public static DeferredItem<Item> STOCK_KEY;
    @Nullable public static DeferredHolder<DataComponentType<?>, DataComponentType<StockValue>> STOCK_VALUE;

    /** The pre-{@link #STOCK_KEY} key of Repackaged fluids, kept registered so saved ones load and get upgraded. */
    @Nullable private static DeferredItem<Item> LEGACY_FLUID_KEY;
    @Nullable private static DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>> LEGACY_FLUID_CONTENT;
    private static final ResourceLocation LEGACY_FLUID_STOCK = ResourceLocation.fromNamespaceAndPath("repackaged", "fluid");

    private DeployerCompat() {}

    /** Whether Deployer is installed; gates every reference to a {@code net.liukrast.deployer} class. */
    public static boolean isLoaded() {
        ModList list = ModList.get();
        return list != null && list.isLoaded(MODID);
    }

    /** Registers the key items and their components when Deployer is present. */
    public static void register(DeferredRegister.Items items, DeferredRegister<DataComponentType<?>> dataComponents) {
        if (!isLoaded()) return;
        STOCK_KEY = items.register("stock_key", () -> new Item(new Item.Properties()));
        STOCK_VALUE = dataComponents.register("stock_value", () ->
            DataComponentType.<StockValue>builder()
                .persistent(StockValue.CODEC)
                .networkSynchronized(StockValue.STREAM_CODEC)
                .build());
        LEGACY_FLUID_KEY = items.register("fluid_filter", () -> new Item(new Item.Properties()));
        LEGACY_FLUID_CONTENT = dataComponents.register("fluid_content", () ->
            DataComponentType.<SimpleFluidContent>builder()
                .persistent(SimpleFluidContent.CODEC)
                .networkSynchronized(SimpleFluidContent.STREAM_CODEC)
                .build());
    }

    /** {@code stack} with a legacy Repackaged fluid key turned into a {@link #STOCK_KEY} (empty once Repackaged is
     *  gone); any other stack unchanged. Call where saved keys load. */
    public static ItemStack upgradeKey(ItemStack stack) {
        if (LEGACY_FLUID_KEY == null || !stack.is(LEGACY_FLUID_KEY.get())) return stack;
        FluidStack fluid = stack.getOrDefault(LEGACY_FLUID_CONTENT.get(), SimpleFluidContent.EMPTY).copy();
        return DeployerFluidKeys.key(LEGACY_FLUID_STOCK, fluid).copyWithCount(stack.getCount());
    }
}
