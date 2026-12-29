package io.github.nbcss.createfactorycontroller.content.compat.deployer;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.simibubi.create.Create;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagingRequest;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour.RequestType;
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager;
import com.simibubi.create.content.logistics.packagerLink.RequestPromiseQueue;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import io.github.nbcss.createfactorycontroller.content.logistics.ItemLogisticsBackend;
import io.github.nbcss.createfactorycontroller.content.logistics.LogisticsBackend;
import io.github.nbcss.createfactorycontroller.content.logistics.OrderLinks;
import net.liukrast.deployer.lib.logistics.packager.AbstractPackagerBlockEntity;
import net.liukrast.deployer.lib.logistics.packager.GenericPackagingRequest;
import net.liukrast.deployer.lib.logistics.packager.StockInventoryType;
import net.liukrast.deployer.lib.logistics.packagerLink.GenericRequestPromise;
import net.liukrast.deployer.lib.logistics.packagerLink.LogisticsGenericManager;
import net.liukrast.deployer.lib.logistics.stockTicker.GenericOrderContained;
import net.liukrast.deployer.lib.mixinExtensions.PRExtension;
import net.liukrast.deployer.lib.mixinExtensions.RPQExtension;
import net.liukrast.deployer.lib.registry.DeployerRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Stock, promises and dispatch over one Deployer {@link StockInventoryType} (e.g. {@code repackaged:fluid}), whatever
 * its value type {@code V}. Only constructed when Deployer is installed.
 */
public final class DeployerBackend<V> implements LogisticsBackend {

    private final ResourceLocation stockTypeId;
    /** A key's value at any count; an empty value for a non-key. */
    private final Function<ItemStack, V> valueOf;
    @Nullable private StockInventoryType<?, V, ?> type;

    private long countTick = Long.MIN_VALUE;
    private final Map<UUID, Counts> counts = new HashMap<>();

    private record Counts(Map<String, Integer> owned, Map<String, Integer> address) {
        Counts() { this(new HashMap<>(), new HashMap<>()); }
    }

    public DeployerBackend(ResourceLocation stockTypeId, Function<ItemStack, V> valueOf) {
        this.stockTypeId = stockTypeId;
        this.valueOf = valueOf;
    }

    /** Null while the stock type isn't registered. */
    @SuppressWarnings("unchecked")
    @Nullable
    private StockInventoryType<?, V, ?> type() {
        if (type == null) type = (StockInventoryType<?, V, ?>) DeployerRegistries.STOCK_INVENTORY.get(stockTypeId);
        return type;
    }

    /** {@code key}'s value holding {@code amount}, or null when the key or the stock type is missing. */
    @Nullable
    private V value(ItemStack key, int amount) {
        StockInventoryType<?, V, ?> type = type();
        if (type == null || key.isEmpty()) return null;
        V value = valueOf.apply(key);
        return type.valueHandler().isEmpty(value) ? null : type.valueHandler().copyWithCount(value, amount);
    }

    @Nullable
    private static RPQExtension queue(UUID network) {
        RequestPromiseQueue queue = Create.LOGISTICS.getQueuedPromises(network);
        return queue == null ? null : (RPQExtension) queue;
    }

    @Override
    public int stock(UUID network, ItemStack key, boolean accurate) {
        V value = value(key, 1);
        return value == null ? 0 : LogisticsGenericManager.getSummaryOfNetwork(type, network, accurate).getCountOf(value);
    }

    @Override
    public int promised(UUID network, ItemStack key, int expiry) {
        V value = value(key, 1);
        RPQExtension queue = queue(network);
        return value == null || queue == null ? 0 : queue.deployer$getTotalPromisedAndRemoveExpired(type, value, expiry);
    }

    @Override
    public void addPromise(UUID network, ItemStack key, int amount, @Nullable String ownerKey, @Nullable String address,
                           int ttl) {
        V value = amount > 0 ? value(key, amount) : null;
        RPQExtension queue = queue(network);
        if (value != null && queue != null)
            queue.deployer$add(type, new ControllerGenericPromise<>(value, ownerKey, address));
    }

    @Override
    public void forceClear(UUID network, ItemStack key) {
        V value = value(key, 1);
        RPQExtension queue = queue(network);
        if (value != null && queue != null) queue.deployer$forceClear(type, value);
    }

    @Override
    public boolean dispatchLink(UUID network, ItemStack key, int amount, String address,
                                int orderId, OrderLinks links, boolean last) {
        V value = value(key, amount);
        return value != null && dispatchLink(type, network, value, address, orderId, links, last);
    }

    /** Finds the packagers and re-stamps each one's requests as a link of the shared order, so a re-packager merges them. */
    private static <K, V, H> boolean dispatchLink(StockInventoryType<K, V, H> type, UUID network, V value,
                                                  String address, int orderId, OrderLinks links, boolean last) {
        Multimap<AbstractPackagerBlockEntity<K, V, H>, GenericPackagingRequest<V>> found =
            findReady(type, network, List.of(value), address, orderId);
        if (found == null) return false;
        LogisticsGenericManager.performPackageRequests(links.stamp(found, last, (o, linkIndex, finalLink) ->
            GenericPackagingRequest.create(o.item(), o.getCount(), o.address(), linkIndex, finalLink,
                o.packageCounter().intValue(), orderId, o.context())), 0, true);
        return true;
    }

    /** The requests that serve {@code values}, maybe only in part, or null when there are none or a packager is too busy. */
    @Nullable
    private static <K, V, H> Multimap<AbstractPackagerBlockEntity<K, V, H>, GenericPackagingRequest<V>> findReady(
            StockInventoryType<K, V, H> type, UUID network, List<V> values, String address, int orderId) {
        Multimap<AbstractPackagerBlockEntity<K, V, H>, GenericPackagingRequest<V>> found =
            LogisticsGenericManager.findPackagersForRequest(type, network, type.valueHandler().createContained(values),
                null, address, () -> orderId);
        if (found.isEmpty()) return null;
        for (AbstractPackagerBlockEntity<K, V, H> packager : found.keySet())
            if (packager.isTooBusyFor(RequestType.RESTOCK)) return null;
        return found;
    }

    /**
     * Finds packagers for a recipe's item order and its ingredients of every Deployer backend without sending: the
     * returned action sends them as ONE order, since Repackaged's Package Shelf groups package fragments by order id.
     * Null when any part can't be served in full. Stands in for Deployer's {@code broadcastAllPackageRequest}, which sends
     * at once and ignores a busy non-item packager.
     */
    @Nullable
    public static Runnable planRecipe(UUID network, PackageOrderWithCrafts itemOrder,
                                      Map<LogisticsBackend, List<BigItemStack>> ingredients, String address) {
        // An order of only Custom Arrangement gaps has no item to find
        boolean hasItems = itemOrder.stacks().stream().anyMatch(b -> !b.stack.isEmpty() && b.count > 0);
        Multimap<PackagerBlockEntity, PackagingRequest> items = hasItems
            ? ItemLogisticsBackend.findAll(network, itemOrder, address) : ImmutableMultimap.of();
        if (items == null) return null;
        int orderId = hasItems ? items.values().iterator().next().orderId() : ThreadLocalRandom.current().nextInt();

        List<BiConsumer<Integer, Boolean>> parts = new ArrayList<>();
        for (Map.Entry<LogisticsBackend, List<BigItemStack>> e : ingredients.entrySet()) {
            BiConsumer<Integer, Boolean> part =
                ((DeployerBackend<?>) e.getKey()).planPart(network, e.getValue(), address, orderId);
            if (part == null) return null;
            parts.add(part);
        }
        return () -> {
            int first = hasItems ? 1 : 0;
            for (int i = 0; i < parts.size(); i++) parts.get(i).accept(first + i, i == parts.size() - 1);
            // Marks the item boxes as part of a bigger order
            for (PackagingRequest request : items.values()) ((PRExtension) (Object) request).deployer$flag();
            LogisticsManager.performPackageRequests(items);
        };
    }

    /**
     * Sends whatever part of an item order and its entries of every Deployer backend can be served, as ONE order.
     * {@link #planRecipe} is the all-or-nothing counterpart.
     */
    public static boolean broadcastOrder(UUID network, RequestType requestType, PackageOrderWithCrafts itemOrder,
                                         Map<LogisticsBackend, List<BigItemStack>> backed, String address) {
        Map<StockInventoryType<?, ?, ?>, GenericOrderContained<?>> orders = new LinkedHashMap<>();
        for (Map.Entry<LogisticsBackend, List<BigItemStack>> e : backed.entrySet()) {
            DeployerBackend<?> backend = (DeployerBackend<?>) e.getKey();
            GenericOrderContained<?> order = backend.contained(e.getValue());
            if (order == null) return false;
            orders.put(backend.type, order);
        }
        return LogisticsGenericManager.broadcastAllPackageRequest(itemOrder, network, requestType, orders, address);
    }

    @Nullable
    private GenericOrderContained<V> contained(List<BigItemStack> stacks) {
        StockInventoryType<?, V, ?> type = type();
        return type == null ? null : type.valueHandler().createContained(values(stacks));
    }

    private List<V> values(List<BigItemStack> stacks) {
        List<V> values = new ArrayList<>();
        for (BigItemStack b : stacks) {
            V value = value(b.stack, b.count);
            if (value != null) values.add(value);
        }
        return values;
    }

    /** Plans this backend's part of a recipe; the action takes the part's index in the order and whether it is the last. */
    @Nullable
    private BiConsumer<Integer, Boolean> planPart(UUID network, List<BigItemStack> stacks, String address, int orderId) {
        StockInventoryType<?, V, ?> type = type();
        return type == null ? null : planPart(type, network, values(stacks), address, orderId);
    }

    @Nullable
    private static <K, V, H> BiConsumer<Integer, Boolean> planPart(StockInventoryType<K, V, H> type, UUID network,
                                                                   List<V> values, String address, int orderId) {
        Multimap<AbstractPackagerBlockEntity<K, V, H>, GenericPackagingRequest<V>> found =
            findReady(type, network, values, address, orderId);
        if (found == null) return null;
        long wanted = 0, planned = 0;
        for (V value : values) wanted += type.valueHandler().getCount(value);
        for (GenericPackagingRequest<V> request : found.values()) planned += request.getCount();
        return planned < wanted ? null
            : (index, last) -> LogisticsGenericManager.performPackageRequests(found, index, last);
    }

    private Counts counts(UUID network, long gameTime) {
        if (gameTime != countTick) { countTick = gameTime; counts.clear(); }
        return counts.computeIfAbsent(network, n -> {
            Counts c = new Counts();
            StockInventoryType<?, V, ?> type = type();
            RPQExtension queue = queue(n);
            if (type == null || queue == null) return c;
            for (GenericRequestPromise<V> p : queue.deployer$flatten(type, false))
                if (p instanceof ControllerGenericPromise<V> cp) {
                    if (!cp.ownerKey.isBlank()) c.owned.merge(cp.ownerKey, 1, Integer::sum);
                    if (!cp.targetAddress.isBlank()) c.address.merge(cp.targetAddress, 1, Integer::sum);
                }
            return c;
        });
    }

    @Override
    public int ownedPromises(UUID network, @Nullable String ownerKey, long gameTime) {
        return ownerKey == null || ownerKey.isBlank() ? 0 : counts(network, gameTime).owned.getOrDefault(ownerKey, 0);
    }

    @Override
    public int addressPromises(UUID network, @Nullable String address, long gameTime) {
        return address == null || address.isBlank() ? 0 : counts(network, gameTime).address.getOrDefault(address, 0);
    }

    @Override
    public void onPromiseAdded(UUID network, @Nullable String ownerKey, @Nullable String address, long gameTime) {
        if (gameTime != countTick) return;
        Counts c = counts.get(network);
        if (c == null) return;
        if (ownerKey != null && !ownerKey.isBlank()) c.owned.merge(ownerKey, 1, Integer::sum);
        if (address != null && !address.isBlank()) c.address.merge(address, 1, Integer::sum);
    }
}
