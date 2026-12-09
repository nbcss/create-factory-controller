package io.github.nbcss.createfactorycontroller.content.component.gauge;

import io.github.nbcss.createfactorycontroller.content.logistics.LogisticsBackend;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

public interface LogisticsControl {
    int stockOf(VirtualGaugeBehaviour gauge, ItemStack stack);
    int promised(VirtualGaugeBehaviour gauge);
    void forceClearPromise(UUID networkId, ItemStack filter);
    /** Adds a promise; {@code ownerKey}/{@code targetAddress}/{@code ttl} tag it as a controller promise (see
     *  {@code ControllerPromise}) so a gauge's timeout only clears its own and it can be counted for the limit. */
    void addPromise(UUID networkId, ItemStack filter, boolean ignoreData, int amount,
                    String ownerKey, String targetAddress, int ttl);

    /** Exact-key requests through {@code backend}. */
    static LogisticsControl of(LogisticsBackend backend) {
        return new LogisticsControl() {
            @Override public int stockOf(VirtualGaugeBehaviour gauge, ItemStack stack) {
                return backend.stock(gauge.networkId, stack);
            }
            @Override public int promised(VirtualGaugeBehaviour gauge) {
                return backend.promised(gauge.networkId, gauge.filter, gauge.getPromiseExpiryTimeInTicks());
            }
            @Override public void forceClearPromise(UUID networkId, ItemStack filter) {
                backend.forceClear(networkId, filter);
            }
            @Override public void addPromise(UUID networkId, ItemStack filter, boolean ignoreData, int amount,
                                             String ownerKey, String targetAddress, int ttl) {
                backend.addPromise(networkId, filter, amount, ownerKey, targetAddress, ttl);
            }
        };
    }
}
