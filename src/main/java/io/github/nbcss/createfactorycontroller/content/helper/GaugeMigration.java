package io.github.nbcss.createfactorycontroller.content.helper;

import io.github.nbcss.createfactorycontroller.content.compat.BuiltInResources;
import io.github.nbcss.createfactorycontroller.content.component.ComponentRegistry;
import net.minecraft.nbt.CompoundTag;

/**
 * Optional-mod-conditional, idempotent migration of stored gauge component tags.
 */
public final class GaugeMigration {

    private GaugeMigration() {}

    /** Migrates {@code component} in place (and returns it) */
    public static CompoundTag migrate(CompoundTag component) {
        migrateFluidGaugeToFactoryGauge(component);
        return component;
    }

    private static void migrateFluidGaugeToFactoryGauge(CompoundTag component) {
        if (!ComponentRegistry.contains(BuiltInResources.CFL_GAUGE_ITEM)) return;
        if (!"GAUGE".equals(component.getString("Type"))) return;
        if (!BuiltInResources.CFL_FILTER_ITEM.toString().equals(component.getCompound("Filter").getString("id")))
            return;
        component.putString("Type", BuiltInResources.CFL_GAUGE_ID);
        component.putString("Item", BuiltInResources.CFL_GAUGE_ITEM.toString());
    }
}
