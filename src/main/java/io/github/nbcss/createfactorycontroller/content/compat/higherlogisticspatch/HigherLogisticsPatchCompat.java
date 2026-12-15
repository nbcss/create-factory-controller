package io.github.nbcss.createfactorycontroller.content.compat.higherlogisticspatch;

import com.simibubi.create.Create;
import com.simibubi.create.content.logistics.packagerLink.LogisticsNetwork;
import net.minecraft.core.GlobalPos;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class HigherLogisticsPatchCompat {

    public static final String MODID = "createhigherlogisticspatch";
    private static final Comparator<GlobalPos> POSITION_ORDER = Comparator
        .comparing((GlobalPos pos) -> pos.dimension().location().toString())
        .thenComparingInt(pos -> pos.pos().getX())
        .thenComparingInt(pos -> pos.pos().getY())
        .thenComparingInt(pos -> pos.pos().getZ());

    private HigherLogisticsPatchCompat() {}

    public static boolean isLoaded() {
        ModList list = ModList.get();
        return list != null && list.isLoaded(MODID);
    }

    /**
     * Links missing from the network's cached stock summary; {@code null} when its coverage is unknown.
     * Without HLP only unloaded links are seen (links in loaded but non-ticking chunks are missed).
     */
    public static @Nullable List<GlobalPos> missingLinks(UUID network) {
        if (isLoaded()) return HigherLogisticsPatchIntegration.missingLinks(network);
        LogisticsNetwork registry = Create.LOGISTICS.logisticsNetworks.get(network);
        if (registry == null || registry.totalLinks.size() == registry.loadedLinks.size()) return List.of();
        return registry.totalLinks.stream()
            .filter(link -> !registry.loadedLinks.contains(link))
            .sorted(POSITION_ORDER)
            .toList();
    }
}
