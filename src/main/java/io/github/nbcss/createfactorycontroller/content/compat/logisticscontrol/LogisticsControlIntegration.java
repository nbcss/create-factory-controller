package io.github.nbcss.createfactorycontroller.content.compat.logisticscontrol;

import io.github.nbcss.logisticscontrol.api.LogisticsControlApi;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

final class LogisticsControlIntegration {

    private LogisticsControlIntegration() {}

    static void beginDispatch(ItemStack filter) {
        LogisticsControlApi.beginDispatch(filter);
    }

    static void beginDispatch(FluidStack fluid) {
        LogisticsControlApi.beginDispatch(fluid);
    }

    static void endDispatch() {
        LogisticsControlApi.endDispatch();
    }
}
