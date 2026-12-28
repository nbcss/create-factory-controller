package io.github.nbcss.createfactorycontroller.content.component.gauge;

import com.simibubi.create.content.logistics.BigItemStack;
import io.github.nbcss.createfactorycontroller.ServerConfig;
import io.github.nbcss.createfactorycontroller.api.LogisticsSource;
import io.github.nbcss.createfactorycontroller.api.ResourceType;
import io.github.nbcss.createfactorycontroller.content.GaugeWorkMode;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.compat.ResourceKeys;
import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import io.github.nbcss.createfactorycontroller.content.component.connection.LogisticsConnection;
import io.github.nbcss.createfactorycontroller.content.helper.ArrangementUnpackingHandler;
import io.github.nbcss.createfactorycontroller.content.logistics.IngredientStock;
import io.github.nbcss.createfactorycontroller.content.logistics.ItemLogisticsBackend;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenCustomHashMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/** The wires, cell assignments and stock choices for one recipe request. */
public final class RecipeInputs {
    public static final class Input {
        public final LogisticsConnection wire;
        public final ItemStack sample;
        @Nullable public final UUID network;
        @Nullable public final Predicate<ItemStack> variants;
        public long amount;
        int largestSlot;
        IngredientStock.Match match;

        public Input(LogisticsConnection wire, @Nullable LogisticsSource source) {
            this.wire = wire;
            sample = source == null ? ItemStack.EMPTY : source.logisticsItem();
            network = source == null ? null : source.logisticsNetwork();
            variants = source == null ? null : source.logisticsVariants();
        }

        ItemStack shipped() {
            return match == null || match.selected == null ? sample : match.selected.stack;
        }
    }

    public final List<Input> wires = new ArrayList<>();
    final List<Input> cells;
    private Map<UUID, Network> networks;

    private RecipeInputs(VirtualGaugeBehaviour gauge) {
        cells = switch (gauge.mode) {
            case CRAFTING -> new ArrayList<>(gauge.activeCraftingArrangement.size());
            case CUSTOM -> new ArrayList<>(gauge.recipeSlots.size());
            case REGULAR -> List.of();
        };
    }

    @Nullable
    public static Input find(List<Input> wires, ItemStack cell) {
        if (cell.isEmpty()) return null;
        for (Input input : wires)
            if (ItemStack.isSameItemSameComponents(input.sample, cell)) return input;
        for (Input input : wires)
            if (!input.sample.isEmpty() && input.variants != null && input.variants.test(cell)) return input;
        return null;
    }

    @Nullable
    public static RecipeInputs resolve(VirtualGaugeBehaviour gauge, FactoryControllerBlockEntity controller) {
        RecipeInputs recipe = new RecipeInputs(gauge);
        for (Connection c : gauge.incomingConnections()) {
            if (!(c instanceof LogisticsConnection wire)) continue;
            if (!(controller.components.get(c.from) instanceof LogisticsSource source)) return null;
            Input input = new Input(wire, source);
            if (input.sample.isEmpty() || input.network == null) return null;
            if (gauge.mode == GaugeWorkMode.REGULAR) input.amount = wire.amount();
            recipe.wires.add(input);
        }
        if (gauge.mode == GaugeWorkMode.CRAFTING) {
            int width = gauge.craftDimension > 0 ? gauge.craftDimension : 3;
            if (width > ServerConfig.CRAFT_GRID_LIMIT
                    || gauge.activeCraftingArrangement.size() > width * ServerConfig.CRAFT_GRID_LIMIT) return null;
            int batch = gauge.effectiveBatch();
            Map<ItemStack, Input> assignments =
                new Object2ObjectOpenCustomHashMap<>(recipe.wires.size(), ItemStackLinkedSet.TYPE_AND_TAG);
            for (ItemStack cell : gauge.activeCraftingArrangement) {
                Input input = null;
                if (!cell.isEmpty()) {
                    input = assignments.get(cell);
                    if (input == null) {
                        input = find(recipe.wires, cell);
                        if (input == null) return null;
                        assignments.put(cell, input);
                    }
                    input.amount += batch;
                }
                recipe.cells.add(input);
            }
        } else if (gauge.mode == GaugeWorkMode.CUSTOM) {
            for (RecipeSlot slot : gauge.recipeSlots) {
                Input input = null;
                if (!slot.isEmpty()) {
                    for (Input candidate : recipe.wires) {
                        if (!candidate.wire.from.equals(slot.source())) continue;
                        input = candidate;
                        input.amount += slot.count();
                        input.largestSlot = Math.max(input.largestSlot, slot.count());
                        break;
                    }
                }
                recipe.cells.add(input);
            }
        }
        return recipe;
    }

    /** Return zero if even one set cannot be supplied or packaged. */
    int allocate(VirtualGaugeBehaviour gauge, int scaler) {
        boolean crafting = gauge.mode == GaugeWorkMode.CRAFTING;
        boolean custom = gauge.mode == GaugeWorkMode.CUSTOM;
        networks = new LinkedHashMap<>();
        boolean hasVariants = false;
        for (Input input : wires) {
            if (input.amount <= 0) continue;
            Network network = networks.computeIfAbsent(input.network, k -> new Network());
            if (input.variants == null) continue;
            hasVariants = true;
            if (network.stock == null) network.stock = IngredientStock.forNetwork(input.network);
            input.match = network.stock.request(input.variants, input.amount, input.largestSlot);
        }
        if (networks.isEmpty()) return 0;
        if (hasVariants) {
            for (Input input : wires) {
                if (input.amount <= 0 || input.variants != null) continue;
                IngredientStock stock = networks.get(input.network).stock;
                if (stock != null) stock.reserve(input.sample, input.amount);
            }
            IngredientStock.Mode mode = crafting || custom ? IngredientStock.Mode.PIN : IngredientStock.Mode.SPLIT;
            for (Network network : networks.values())
                if (network.stock != null) network.stock.allocate(mode);
        }

        for (Input input : wires) {
            if (input.amount <= 0) continue;
            Network network = networks.get(input.network);
            boolean excluded = !crafting && input.wire.excludeFromRequestMultiplier;
            if (input.match == null) {
                network.addDemand(input.sample, input.amount, excluded);
            } else if (input.match.missing > 0) {
                return 0;
            } else if (input.match.selected != null) {
                BigItemStack selected = input.match.selected;
                network.addDemand(selected.stack, input.amount, excluded).itemStock = selected.count;
            } else {
                for (IngredientStock.Portion part : input.match.split)
                    network.addDemand(part.stock().stack, part.amount(), excluded).itemStock = part.stock().count;
            }
            if (custom) {
                ItemStack stack = input.shipped();
                int cap = ResourceType.of(stack).ingredientCap(stack);
                if (input.largestSlot > cap) return 0;
                if (!excluded) scaler = Math.min(scaler, cap / input.largestSlot);
            }
        }

        long craftSlots = 0;
        for (var entry : networks.entrySet()) {
            for (DemandParts need : entry.getValue().demands) {
                var backend = ResourceKeys.backendOf(need.stack);
                int available = need.itemStock >= 0 && backend == ItemLogisticsBackend.INSTANCE
                    ? need.itemStock : backend.stock(entry.getKey(), need.stack);
                if (available < need.fixed + need.scalable) return 0;
                if (need.scalable > 0)
                    scaler = Math.min(scaler, (int) ((available - need.fixed) / need.scalable));
                if (crafting) craftSlots += Math.ceilDiv(need.scalable / gauge.effectiveBatch(), need.capacity);
            }
        }
        if (craftSlots > VirtualGaugeBehaviour.MAX_INGREDIENTS) return 0;
        if (custom || crafting || !hasVariants) return scaler;

        // A split or a smaller replacement stack can consume more slots than the sample.
        int low = 0, high = scaler;
        while (low < high) {
            int mid = (low + high + 1) / 2;
            long slots = 0;
            for (Network network : networks.values())
                for (DemandParts demand : network.demands)
                    slots += Math.ceilDiv(demand.fixed + demand.scalable * mid, demand.capacity);
            if (slots <= VirtualGaugeBehaviour.MAX_INGREDIENTS) low = mid;
            else high = mid - 1;
        }
        return low;
    }

    Map<UUID, List<BigItemStack>> orders(VirtualGaugeBehaviour gauge, int scaler) {
        Map<UUID, List<BigItemStack>> result = new LinkedHashMap<>();
        for (var entry : networks.entrySet()) {
            List<BigItemStack> order = new ArrayList<>();
            if (gauge.mode == GaugeWorkMode.CUSTOM) {
                for (int i = 0; i < cells.size(); i++) {
                    Input input = cells.get(i);
                    if (input == null || !entry.getKey().equals(input.network)) continue;
                    while (order.size() < i) order.add(new BigItemStack(ItemStack.EMPTY, 0));
                    int count = gauge.recipeSlots.get(i).count() * (input.wire.excludeFromRequestMultiplier ? 1 : scaler);
                    order.add(new BigItemStack(input.shipped().copyWithCount(1), count));
                }
                order.add(ArrangementUnpackingHandler.marker());
            } else {
                for (DemandParts demand : entry.getValue().demands) {
                    long count = demand.fixed + demand.scalable * scaler;
                    order.add(new BigItemStack(demand.stack.copyWithCount(1), (int) count));
                }
            }
            result.put(entry.getKey(), order);
        }
        return result;
    }

    /** One concrete resource's base demand, split so excluded and scalable contributions can safely merge. */
    private static final class DemandParts {
        final ItemStack stack;
        final int capacity;
        int itemStock = -1; // Full summary count before reservations, when known.
        long fixed;
        long scalable;

        DemandParts(ItemStack stack) {
            this.stack = stack;
            capacity = ResourceType.of(stack).ingredientCap(stack);
        }
    }

    private static final class Network {
        final List<DemandParts> demands = new ArrayList<>();
        IngredientStock stock;

        DemandParts addDemand(ItemStack stack, long count, boolean excluded) {
            DemandParts found = null;
            for (DemandParts demand : demands)
                if (ItemStack.isSameItemSameComponents(demand.stack, stack)) { found = demand; break; }
            if (found == null) {
                found = new DemandParts(stack);
                demands.add(found);
            }
            if (excluded) found.fixed += count;
            else found.scalable += count;
            return found;
        }
    }
}
