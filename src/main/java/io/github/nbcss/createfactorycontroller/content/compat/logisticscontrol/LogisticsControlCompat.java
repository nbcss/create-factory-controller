package io.github.nbcss.createfactorycontroller.content.compat.logisticscontrol;

import io.github.nbcss.createfactorycontroller.content.compat.fluids.FluidCompat;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;

public final class LogisticsControlCompat {

    public static final String MODID = "createlogisticscontrol";

    private LogisticsControlCompat() {}

    /** Whether Create: Logistics Control is installed; gates the virtual gauge bridge (the Filter Link). */
    public static boolean isLoaded() {
        ModList list = ModList.get();
        return list != null && list.isLoaded(MODID);
    }

    /** Labels the orders a gauge measuring {@code filter} dispatches until {@link #endDispatch()}. */
    public static void beginDispatch(ItemStack filter) {
        if (!isLoaded()) return;
        // Pass the fluid itself: a Deployer fluid key is this mod's own item, unknown to Logistics Control
        FluidStack fluid = FluidCompat.getFilterFluid(filter);
        if (!fluid.isEmpty()) LogisticsControlIntegration.beginDispatch(fluid);
        else LogisticsControlIntegration.beginDispatch(filter);
    }

    public static void endDispatch() {
        if (isLoaded()) LogisticsControlIntegration.endDispatch();
    }
}
