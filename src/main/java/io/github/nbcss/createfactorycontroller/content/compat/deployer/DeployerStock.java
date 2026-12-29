package io.github.nbcss.createfactorycontroller.content.compat.deployer;

import com.mojang.logging.LogUtils;
import com.simibubi.create.content.logistics.BigItemStack;
import io.github.nbcss.createfactorycontroller.api.GaugeConfiguration;
import io.github.nbcss.createfactorycontroller.api.ResourceType;
import io.github.nbcss.createfactorycontroller.api.SchematicImporter;
import io.github.nbcss.createfactorycontroller.api.SchematicPanel;
import io.github.nbcss.createfactorycontroller.content.compat.DeployerCompat;
import io.github.nbcss.createfactorycontroller.content.compat.fluids.FluidCompat;
import net.liukrast.deployer.lib.logistics.board.StockPanelBehaviour;
import net.liukrast.deployer.lib.logistics.packager.StockInventoryType;
import net.liukrast.deployer.lib.logistics.stockTicker.GenericOrderContained;
import net.liukrast.deployer.lib.registry.DeployerRegistries;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Builds the keys and schematic importer of a {@code deployerStock} gauge configuration. Needs Deployer installed. */
public final class DeployerStock {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final ResourceLocation EXTRA_REQUEST_DATA =
        ResourceLocation.fromNamespaceAndPath(DeployerCompat.MODID, "extra_request_data");

    private DeployerStock() {}

    /** The fluids a Stock Keeper programmed {@code requester} with, as keys; stock types without registered keys are
     *  skipped. */
    public static List<BigItemStack> encodedFluids(ItemStack requester) {
        List<BigItemStack> fluids = new ArrayList<>();
        DataComponentType<?> component = BuiltInRegistries.DATA_COMPONENT_TYPE.get(EXTRA_REQUEST_DATA);
        if (component == null || !(requester.get(component) instanceof Map<?, ?> orders)) return fluids;
        orders.forEach((type, order) -> {
            ResourceLocation id = DeployerRegistries.STOCK_INVENTORY.getKey((StockInventoryType<?, ?, ?>) type);
            for (Object value : ((GenericOrderContained<?>) order).stacks()) {
                if (!(value instanceof FluidStack fluid)) continue;
                ItemStack key = DeployerFluidKeys.key(id, fluid);
                if (FluidCompat.isFluidFilter(key)) fluids.add(new BigItemStack(key, fluid.getAmount()));
            }
        });
        return fluids;
    }

    /** The keys of {@code configuration}'s stock type, or null (logged) when it can't be measured. */
    @Nullable
    public static DeployerFluidKeys keys(GaugeConfiguration configuration) {
        ResourceLocation id = configuration.deployerStock();
        StockInventoryType<?, ?, ?> type = DeployerRegistries.STOCK_INVENTORY.get(id);
        String problem = type == null ? "Deployer stock type " + id + " isn't registered"
            : configuration.type() != ResourceType.FLUID || !(type.valueHandler().empty() instanceof FluidStack)
                ? "only fluid Deployer stock types are supported so far" : null;
        if (problem == null) return new DeployerFluidKeys(id);
        LOGGER.warn("Skipping controller component '{}': {}.", configuration.id(), problem);
        return null;
    }

    /** Claims the world panels of {@code configuration}'s stock type and reads their value, target and unit. */
    public static SchematicImporter importer(GaugeConfiguration configuration, DeployerFluidKeys keys) {
        ResourceLocation id = configuration.deployerStock();
        return new SchematicImporter() {
            @Override
            public boolean claims(SchematicPanel panel) {
                return panel.panel() instanceof StockPanelBehaviour<?, ?> stock
                    && id.equals(DeployerRegistries.STOCK_INVENTORY.getKey(stock.getStockInventoryType()));
            }

            @Override
            public void read(SchematicPanel panel) {
                StockPanelBehaviour<?, ?> stock = (StockPanelBehaviour<?, ?>) panel.panel();
                CompoundTag tag = panel.panelTag();
                Object value = !tag.contains("Stack") ? null : stock.getStockInventoryType().valueHandler().codec()
                    .parse(NbtOps.INSTANCE, tag.get("Stack")).result().orElse(null);
                panel.filter = value instanceof FluidStack fluid ? keys.keyOf(fluid) : ItemStack.EMPTY;
                // the panel's own scale (e.g. mB / B / KB)
                int multiplier = stock.getMultiplier();
                panel.target = (long) stock.count * multiplier + Math.max(0, tag.getInt("SeparateCount"));
                panel.unit = configuration.type().units().stream()
                    .filter(u -> u.toCountMultiplier(panel.filter) == multiplier).findFirst().orElse(null);
                panel.craftingArrangement = List.of();
            }
        };
    }
}
