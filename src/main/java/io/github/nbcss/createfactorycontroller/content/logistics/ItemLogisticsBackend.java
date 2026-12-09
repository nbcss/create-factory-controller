package io.github.nbcss.createfactorycontroller.content.logistics;

import com.simibubi.create.Create;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour.RequestType;
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager;
import com.simibubi.create.content.logistics.packagerLink.RequestPromiseQueue;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import io.github.nbcss.createfactorycontroller.content.compat.fluids.FluidCompat;
import io.github.nbcss.createfactorycontroller.content.production.ProductionOrderManager;
import io.github.nbcss.createfactorycontroller.content.promise.ControllerPromise;
import io.github.nbcss.createfactorycontroller.content.promise.PromiseCounts;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** Create's own item logistics, which also carries virtual fluid keys (CFL, Create Fluid). */
public final class ItemLogisticsBackend implements LogisticsBackend {

    public static final ItemLogisticsBackend INSTANCE = new ItemLogisticsBackend();

    private ItemLogisticsBackend() {}

    @Override
    public int stock(UUID network, ItemStack key) {
        return key.isEmpty() ? 0 : LogisticsManager.getSummaryOfNetwork(network, true).getCountOf(key);
    }

    @Override
    public int promised(UUID network, ItemStack key, int expiry) {
        RequestPromiseQueue promises = Create.LOGISTICS.getQueuedPromises(network);
        return promises == null || key.isEmpty() ? 0 : promises.getTotalPromisedAndRemoveExpired(key, expiry);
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

    @Override
    public boolean dispatchLink(UUID network, ItemStack key, int amount, String address,
                                int orderId, int linkIndex, boolean finalLink) {
        PackageOrderWithCrafts order = PackageOrderWithCrafts.simple(List.of(new BigItemStack(key.copy(), amount)));
        // virtual fluid tanks are only packaged through the static broadcast, which picks its own order id
        if (FluidCompat.isFluidFilter(key))
            return LogisticsManager.broadcastPackageRequest(network, RequestType.RESTOCK, order, null, address);
        return ProductionOrderManager.dispatchWithOrderId(network, RequestType.RESTOCK, order, address, orderId,
            linkIndex, finalLink);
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
