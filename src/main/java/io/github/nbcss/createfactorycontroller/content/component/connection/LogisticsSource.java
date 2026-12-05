package io.github.nbcss.createfactorycontroller.content.component.connection;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A component that supplies an ingredient over {@link LogisticsConnection}.
 */
public interface LogisticsSource {

    /** The supplied resource key; {@link ItemStack#EMPTY} when nothing is supplied. */
    ItemStack logisticsItem();

    /** The logistics network {@link #logisticsItem()} is requested from. */
    @Nullable
    UUID logisticsNetwork();

    /** Whether any component variant of {@link #logisticsItem()}'s item may serve it. */
    boolean logisticsIgnoreData();
}
