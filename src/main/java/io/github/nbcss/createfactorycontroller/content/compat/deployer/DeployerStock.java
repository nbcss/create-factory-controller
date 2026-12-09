package io.github.nbcss.createfactorycontroller.content.compat.deployer;

import com.mojang.logging.LogUtils;
import io.github.nbcss.createfactorycontroller.api.GaugeConfiguration;
import io.github.nbcss.createfactorycontroller.api.ResourceType;
import io.github.nbcss.createfactorycontroller.api.SchematicImporter;
import io.github.nbcss.createfactorycontroller.api.SchematicPanel;
import net.liukrast.deployer.lib.logistics.board.StockPanelBehaviour;
import net.liukrast.deployer.lib.logistics.packager.StockInventoryType;
import net.liukrast.deployer.lib.registry.DeployerRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.List;

/** Builds the keys and schematic importer of a {@code deployerStock} gauge configuration. Needs Deployer installed. */
public final class DeployerStock {

    private static final Logger LOGGER = LogUtils.getLogger();

    private DeployerStock() {}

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
