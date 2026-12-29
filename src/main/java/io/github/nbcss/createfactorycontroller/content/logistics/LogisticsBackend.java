package io.github.nbcss.createfactorycontroller.content.logistics;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The logistics system a resource key's stock lives in: Create's item logistics ({@link ItemLogisticsBackend}) or a
 * Deployer stock type. Look one up with {@code ResourceKeys.backendOf(key)}. Promise counts are per-tick cached.
 */
public interface LogisticsBackend {

    /** Accurate summaries last one tick. GUI polling can use the 20-tick summary. */
    int stock(UUID network, ItemStack key, boolean accurate);

    default int stock(UUID network, ItemStack key) {
        return stock(network, key, true);
    }

    int promised(UUID network, ItemStack key, int expiry);

    /** Promises {@code amount} of {@code key}, tagged with the minting gauge and target address for the promise limit.
     *  {@code ttl} is honoured by item logistics only. */
    void addPromise(UUID network, ItemStack key, int amount, @Nullable String ownerKey, @Nullable String address, int ttl);

    void forceClear(UUID network, ItemStack key);

    /** False when {@code key} ships as an order of its own, taking no link of the shared one. */
    default boolean joinsOrder(ItemStack key) {
        return true;
    }

    /** Ships {@code amount} of {@code key} to {@code address} as the next {@code links} of the shared order
     *  {@code orderId}; {@code last} closes the order. */
    boolean dispatchLink(UUID network, ItemStack key, int amount, String address,
                         int orderId, OrderLinks links, boolean last);

    int ownedPromises(UUID network, @Nullable String ownerKey, long gameTime);

    int addressPromises(UUID network, @Nullable String address, long gameTime);

    /** Folds a promise added this tick into the count cache. */
    void onPromiseAdded(UUID network, @Nullable String ownerKey, @Nullable String address, long gameTime);
}
