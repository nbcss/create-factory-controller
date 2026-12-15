package io.github.nbcss.createfactorycontroller.content.compat.higherlogisticspatch;

import io.github.nbcss.higherlogisticspatch.api.NetworkAvailability;
import net.minecraft.core.GlobalPos;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

final class HigherLogisticsPatchIntegration {

    private HigherLogisticsPatchIntegration() {}

    static @Nullable List<GlobalPos> missingLinks(UUID network) {
        NetworkAvailability availability = NetworkAvailability.of(network);
        return availability.complete() || !availability.missingLinks().isEmpty() ? availability.missingLinks() : null;
    }
}
