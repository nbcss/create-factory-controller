package io.github.nbcss.createfactorycontroller.content.logistics;

import com.google.common.collect.Multimap;
import com.simibubi.create.Create;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagingRequest;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour.RequestType;
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager;
import com.simibubi.create.content.logistics.packagerLink.RequestPromise;
import com.simibubi.create.content.logistics.packagerLink.RequestPromiseQueue;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import io.github.nbcss.createfactorycontroller.content.compat.fluids.FluidCompat;
import io.github.nbcss.createfactorycontroller.content.promise.ControllerPromise;
import io.github.nbcss.createfactorycontroller.content.promise.PromiseCounts;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Create's own item logistics, which also carries virtual fluid keys (CFL, Create Fluid). The only place that calls
 * Create's dispatch and promise-queue API, so a logistics mod that replaces them needs one adapter here.
 */
public final class ItemLogisticsBackend implements LogisticsBackend {

    public static final ItemLogisticsBackend INSTANCE = new ItemLogisticsBackend();

    private ItemLogisticsBackend() {}

    @Override
    public int stock(UUID network, ItemStack key, boolean accurate) {
        return key.isEmpty() ? 0 : LogisticsManager.getSummaryOfNetwork(network, accurate).getCountOf(key);
    }

    @Override
    public int promised(UUID network, ItemStack key, int expiry) {
        RequestPromiseQueue promises = Create.LOGISTICS.getQueuedPromises(network);
        return promises == null || key.isEmpty() ? 0 : promises.getTotalPromisedAndRemoveExpired(key, expiry);
    }

    /** Promised amount of every data variant of {@code item}, fuzzy promises included. */
    public int promisedVariants(UUID network, Item item, int expiry) {
        RequestPromiseQueue promises = Create.LOGISTICS.getQueuedPromises(network);
        if (promises == null) return 0;
        List<ItemStack> variants = new ArrayList<>();
        for (RequestPromise p : promises.flatten(false)) {
            ItemStack s = p.promisedStack.stack;
            if (s.is(item) && variants.stream().noneMatch(v -> ItemStack.isSameItemSameComponents(v, s)))
                variants.add(s);
        }
        int total = 0;
        for (ItemStack v : variants) total += promises.getTotalPromisedAndRemoveExpired(v, expiry);
        return total;
    }

    @Override
    public void addPromise(UUID network, ItemStack key, int amount, @Nullable String ownerKey, @Nullable String address,
                           int ttl) {
        RequestPromiseQueue promises = Create.LOGISTICS.getQueuedPromises(network);
        if (promises != null)
            promises.add(new ControllerPromise(new BigItemStack(key.copy(), amount), ownerKey, address, ttl));
    }

    @Override
    public void forceClear(UUID network, ItemStack key) {
        RequestPromiseQueue promises = Create.LOGISTICS.getQueuedPromises(network);
        if (promises != null) promises.forceClear(key);
    }

    /** Virtual fluid tanks are only packaged through the static broadcast, which picks its own order id. */
    @Override
    public boolean joinsOrder(ItemStack key) {
        return !FluidCompat.isFluidFilter(key);
    }

    @Override
    public boolean dispatchLink(UUID network, ItemStack key, int amount, String address,
                                int orderId, OrderLinks links, boolean last) {
        PackageOrderWithCrafts order = PackageOrderWithCrafts.simple(List.of(new BigItemStack(key.copy(), amount)));
        if (!joinsOrder(key)) return broadcast(network, RequestType.RESTOCK, order, address);
        return dispatchWithOrderId(network, RequestType.RESTOCK, order, address, orderId, links, last);
    }

    /** Create's {@code broadcastPackageRequest}: finds packagers and sends at once, with a random order id. */
    public boolean broadcast(UUID network, RequestType type, PackageOrderWithCrafts order, String address) {
        return LogisticsManager.broadcastPackageRequest(network, type, order, null, address);
    }

    /**
     * Finds packagers for {@code order} without sending: the returned action sends it. Null when it can't be served in
     * full or a packager is too busy. Lets a multi-network order check every network before any sends.
     */
    @Nullable
    public Runnable planGaugeRequest(UUID network, PackageOrderWithCrafts order, String address) {
        Multimap<PackagerBlockEntity, PackagingRequest> found = findAll(network, order, address);
        return found == null ? null : () -> LogisticsManager.performPackageRequests(found);
    }

    /** Like {@link #findReady}, but also null when the packagers hold less than {@code order} asks for. */
    @Nullable
    public static Multimap<PackagerBlockEntity, PackagingRequest> findAll(UUID network, PackageOrderWithCrafts order,
                                                                         String address) {
        Multimap<PackagerBlockEntity, PackagingRequest> found = findReady(network, RequestType.RESTOCK, order, address);
        if (found == null) return null;
        // No entry is ever over-served, so equal totals mean every entry is covered
        long wanted = 0, planned = 0;
        for (BigItemStack b : order.stacks()) if (!b.stack.isEmpty()) wanted += b.count;
        for (PackagingRequest request : found.values()) planned += request.getCount();
        return planned < wanted ? null : found;
    }

    /** The requests that serve {@code order}, maybe only in part, or null when there are none or a packager is too busy. */
    @Nullable
    private static Multimap<PackagerBlockEntity, PackagingRequest> findReady(UUID network, RequestType type,
                                                                           PackageOrderWithCrafts order, String address) {
        Multimap<PackagerBlockEntity, PackagingRequest> found =
            LogisticsManager.findPackagersForRequest(network, order, null, address);
        if (found.isEmpty()) return null;
        for (PackagerBlockEntity packager : found.keySet())
            if (packager.isTooBusyFor(type)) return null;
        return found;
    }

    /**
     * Ships {@code order} to {@code address} as part of a shared multi-link order so a Re-Packager merges it with the
     * order's other parts. Every produced package is stamped with the shared {@code orderId} and its packager's own
     * link; only the {@code last} dispatch sets the final link. Create's repackager
     * (`PackageRepackageHelper.isOrderComplete`) walks links 0..final and won't release the order until <em>every</em>
     * link is present — so a non-final instant package waits in the repackager for the later promise packages.
     */
    public boolean dispatchWithOrderId(UUID network, RequestType type, PackageOrderWithCrafts order, String address,
                                       int orderId, OrderLinks links, boolean last) {
        if (order.isEmpty()) return false;
        Multimap<PackagerBlockEntity, PackagingRequest> found = findReady(network, type, order, address);
        if (found == null) return false;

        LogisticsManager.performPackageRequests(links.stamp(found, last, (o, linkIndex, finalLink) ->
            PackagingRequest.create(o.item(), o.getCount(), o.address(), linkIndex, finalLink,
                o.packageCounter().intValue(), orderId, o.context())));
        return true;
    }

    @Override
    public int ownedPromises(UUID network, @Nullable String ownerKey, long gameTime) {
        return PromiseCounts.owned(network, ownerKey, gameTime);
    }

    @Override
    public int addressPromises(UUID network, @Nullable String address, long gameTime) {
        return PromiseCounts.address(network, address, gameTime);
    }

    @Override
    public void onPromiseAdded(UUID network, @Nullable String ownerKey, @Nullable String address, long gameTime) {
        PromiseCounts.onAdded(network, ownerKey, address, gameTime);
    }
}
