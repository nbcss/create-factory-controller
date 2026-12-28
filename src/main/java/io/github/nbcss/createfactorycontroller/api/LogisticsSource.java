package io.github.nbcss.createfactorycontroller.api;

import io.github.nbcss.createfactorycontroller.content.component.connection.LogisticsConnection;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.Predicate;

/**
 * A component that supplies an ingredient over {@link LogisticsConnection}.
 */
@ApiStatus.Experimental
public interface LogisticsSource {

    /**
     * The sample: shown, used for amounts and caps, and ordered as-is when {@link #logisticsVariants()} is null.
     * {@link ItemStack#EMPTY} only while unconfigured; a variant source keeps its last sample (an empty one fails
     * every consumer's request).
     */
    ItemStack logisticsItem();

    /** The logistics network {@link #logisticsItem()} is requested from. */
    @Nullable
    UUID logisticsNetwork();

    /**
     * Items a consumer may order in place of the sample, resolved from network stock per request; {@code null} for
     * the sample only. Must answer on both sides and stay cheap: it is tested against every stack of the network.
     */
    @Nullable
    default Predicate<ItemStack> logisticsVariants() {
        return null;
    }

    /** Whether {@code stack} may serve this source. */
    default boolean logisticsAccepts(ItemStack stack) {
        Predicate<ItemStack> variants = logisticsVariants();
        return variants != null ? variants.test(stack) : ItemStack.isSameItemSameComponents(logisticsItem(), stack);
    }
}
