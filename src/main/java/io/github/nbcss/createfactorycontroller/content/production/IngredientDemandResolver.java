package io.github.nbcss.createfactorycontroller.content.production;

import io.github.nbcss.createfactorycontroller.content.GaugeWorkMode;
import io.github.nbcss.createfactorycontroller.content.component.gauge.RecipeInputs;
import io.github.nbcss.createfactorycontroller.content.logistics.IngredientStock;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.compat.ResourceKeys;
import io.github.nbcss.createfactorycontroller.content.logistics.ItemLogisticsBackend;
import io.github.nbcss.createfactorycontroller.content.logistics.LogisticsBackend;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.gauge.VirtualGaugeBehaviour;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Server-side ingredient pre-check for a Stock-Keeper order containing Production Patterns. Builds the recipe DAG
 * reachable from the ordered patterns (intra-controller {@code targetedBy} connections), then totals raw-ingredient
 * demand and reports the raw ingredients the network can't supply.
 *
 * <p>The walk descends into passive+connected gauges (which scale production on demand) and stops at leaves —
 * non-passive gauges, passive gauges without ingredients, or items with no producer — where the network must
 * already hold the item. Demand is accumulated <b>per item</b> across every branch and the DAG is processed in
 * topological order (a product is sized only once all of its consumers' demand is known), so an item needed by
 * several recipes is crafted in one rounded batch rather than over-counted per branch.</p>
 *
 * <p>Exact demand and items shipping with the order reserve stock before variant leaves share the balance.</p>
 */
public final class IngredientDemandResolver {

    /** One ordered pattern: the gauge it targets and how many of the produced item the player wants. */
    public record PatternDemand(UUID patternId, int demand) {}

    /** A real (non-pattern) item also in the same order: it will ship out, so it's subtracted from available stock
     *  before the ingredient demand is computed. */
    public record Reserved(ItemStack stack, int amount) {}

    /** A raw ingredient the network can't supply enough of: how much is in stock vs. how much the order needs. */
    public record Shortfall(ItemStack item, int inStock, int required) {}

    /** {@code patternMissing} means the pattern or one of its required inputs could not be resolved. */
    public record Result(boolean patternMissing, List<Shortfall> shortfalls) {}

    private IngredientDemandResolver() {}

    public static Result resolve(MinecraftServer server, UUID network, List<PatternDemand> demands,
                                 List<Reserved> reserved, long now) {
        Graph g = new Graph();
        if (!reserved.isEmpty()) {
            IngredientStock stock = g.stocks.computeIfAbsent(network, IngredientStock::forNetwork);
            for (Reserved item : reserved) stock.reserve(item.stack(), item.amount());
        }

        for (PatternDemand pd : demands) {
            if (pd.demand() <= 0) continue;
            OrderableGaugeRegistry.Located loc = OrderableGaugeRegistry.locate(network, pd.patternId(), now);
            FactoryControllerBlockEntity controller = controllerAt(server, loc);
            VirtualGaugeBehaviour gauge = controller == null ? null : findGauge(controller, pd.patternId());
            if (gauge == null) return new Result(true, List.of());

            Node root = g.intern(network, gauge.filter);
            if (!g.explore(root, gauge, controller)) return new Result(true, List.of());
            root.demand += pd.demand();
        }
        return new Result(false, g.solve());
    }

    private static FactoryControllerBlockEntity controllerAt(MinecraftServer server, OrderableGaugeRegistry.Located loc) {
        if (loc == null) return null;
        ServerLevel level = server.getLevel(loc.dim());
        if (level == null) return null;
        BlockEntity be = level.getBlockEntity(loc.pos());
        return be instanceof FactoryControllerBlockEntity fc ? fc : null;
    }

    private static VirtualGaugeBehaviour findGauge(FactoryControllerBlockEntity controller, UUID patternId) {
        for (VirtualComponentBehaviour c : controller.components.values())
            if (c instanceof VirtualGaugeBehaviour g && patternId.equals(g.gaugeId)) return g;
        return null;
    }

    private record Edge(Node child, long amount, boolean excluded) {}

    private static final class Node {
        final UUID network;
        final ItemStack item;
        final List<Edge> ingredients = new ArrayList<>();
        final Predicate<ItemStack> variants;
        VirtualGaugeBehaviour producer;
        IngredientStock.Match match;
        long demand;
        int consumers;

        Node(UUID network, ItemStack item, @Nullable Predicate<ItemStack> variants) {
            this.network = network;
            this.item = item;
            this.variants = variants;
        }
    }

    private static final class Graph {
        final Map<UUID, IngredientStock> stocks = new HashMap<>();
        final List<Node> nodes = new ArrayList<>();
        final Map<VirtualComponentBehaviour, Node> variantLeaves = new IdentityHashMap<>();

        Node intern(UUID network, ItemStack item) {
            for (Node node : nodes)
                if (node.variants == null && node.network.equals(network)
                        && ItemStack.isSameItemSameComponents(node.item, item)) return node;
            Node node = new Node(network, item, null);
            nodes.add(node);
            return node;
        }

        boolean explore(Node node, VirtualGaugeBehaviour gauge, FactoryControllerBlockEntity controller) {
            if (node.producer != null) return true;
            node.producer = gauge;
            RecipeInputs inputs = RecipeInputs.resolve(gauge, controller);
            if (inputs == null) return false;
            for (RecipeInputs.Input input : inputs.wires) {
                if (input.amount == 0) continue;
                VirtualComponentBehaviour source = controller.components.get(input.wire.from);
                VirtualGaugeBehaviour producer = source instanceof VirtualGaugeBehaviour g && g.requestMode.isPassive()
                    && g.hasIngredientInputs() ? g : null;
                Node child;
                if (producer == null && input.variants != null
                        && ResourceKeys.backendOf(input.sample) == ItemLogisticsBackend.INSTANCE) {
                    child = variantLeaves.computeIfAbsent(source, s -> {
                        Node leaf = new Node(input.network, input.sample, input.variants);
                        nodes.add(leaf);
                        return leaf;
                    });
                } else {
                    child = intern(input.network, input.sample);
                    if (child == node) continue;
                    if (producer != null && !explore(child, producer, controller)) return false;
                }
                boolean excluded = gauge.mode != GaugeWorkMode.CRAFTING && input.wire.excludeFromRequestMultiplier;
                node.ingredients.add(new Edge(child, input.amount, excluded));
                child.consumers++;
            }
            return true;
        }

        List<Shortfall> solve() {
            Deque<Node> queue = new ArrayDeque<>();
            for (Node node : nodes) if (node.consumers == 0) queue.add(node);
            List<Shortfall> shortfalls = new ArrayList<>();
            while (!queue.isEmpty()) {
                Node node = queue.remove();
                if (node.variants != null || (node.demand == 0 && node.producer == null)) continue;
                LogisticsBackend backend = ResourceKeys.backendOf(node.item);
                int available;
                if (backend == ItemLogisticsBackend.INSTANCE) {
                    IngredientStock stock = stocks.computeIfAbsent(node.network, IngredientStock::forNetwork);
                    available = stock.available(node.item);
                    stock.reserve(node.item, Math.min(available, node.demand));
                } else {
                    available = backend.stock(node.network, node.item);
                    IngredientStock stock = stocks.get(node.network);
                    if (stock != null) available = stock.remaining(node.item, available);
                }

                long net = node.demand - available;
                VirtualGaugeBehaviour gauge = node.producer;
                if (gauge == null) {
                    if (net > 0) shortfalls.add(new Shortfall(node.item.copy(), available, clampInt(node.demand)));
                    continue;
                }
                long output = (long) Math.max(1, gauge.recipeOutput) * gauge.effectiveBatch();
                long crafts = net > 0 ? Math.ceilDiv(net, output) : 0;
                long dispatches = crafts == 0 ? 0 : Math.ceilDiv(crafts, gauge.effectiveRequestMultiplierCeiling());
                for (Edge edge : node.ingredients) {
                    Node child = edge.child();
                    child.demand += (edge.excluded() ? dispatches : crafts) * edge.amount();
                    if (--child.consumers == 0) queue.add(child);
                }
            }

            for (Node leaf : nodes) {
                if (leaf.variants == null || leaf.demand <= 0) continue;
                IngredientStock stock = stocks.computeIfAbsent(leaf.network, IngredientStock::forNetwork);
                leaf.match = stock.request(leaf.variants, leaf.demand, 0);
            }
            for (IngredientStock stock : stocks.values()) stock.allocate(IngredientStock.Mode.PLAN);
            for (Node leaf : nodes) {
                if (leaf.match != null && leaf.match.missing > 0)
                    shortfalls.add(new Shortfall(leaf.item.copy(), clampInt(leaf.demand - leaf.match.missing),
                        clampInt(leaf.demand)));
            }
            return shortfalls;
        }

        private static int clampInt(long v) {
            return (int) Math.min(v, Integer.MAX_VALUE);
        }
    }
}
