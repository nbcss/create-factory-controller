package io.github.nbcss.createfactorycontroller.content.compat.fluids;

import com.simibubi.create.content.fluids.potion.PotionFluidHandler;
import io.github.nbcss.createfactorycontroller.api.FluidKeyProvider;
import io.github.nbcss.createfactorycontroller.content.logistics.BackedKeyProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

import java.util.ArrayList;
import java.util.List;

/**
 * The seam between this mod and the fluid key providers registered through
 * {@link io.github.nbcss.createfactorycontroller.api.RegisterControllerResourcesEvent}.
 */
public final class FluidCompat {

    /** Registration order; built-ins first. */
    private static volatile List<FluidKeyProvider> providers = List.of();

    private FluidCompat() {}

    public static synchronized void register(FluidKeyProvider keys) {
        List<FluidKeyProvider> next = new ArrayList<>(providers);
        next.add(keys);
        providers = List.copyOf(next);
    }

    /** True when {@code stack} is a fluid filter from any installed provider. */
    public static boolean isFluidFilter(ItemStack stack) {
        if (stack.isEmpty()) return false;
        for (FluidKeyProvider provider : providers)
            if (provider.isKey(stack)) return true;
        return false;
    }

    /** The fluid carried by a fluid-filter stack, or {@link FluidStack#EMPTY} if it isn't one. */
    public static FluidStack getFilterFluid(ItemStack stack) {
        if (stack.isEmpty()) return FluidStack.EMPTY;
        for (FluidKeyProvider provider : providers) {
            FluidStack fluid = provider.fluidOf(stack);
            if (!fluid.isEmpty()) return fluid;
        }
        return FluidStack.EMPTY;
    }

    /**
     * Display name for a filter stack
     */
    public static Component filterName(ItemStack stack) {
        FluidStack fluid = getFilterFluid(stack);
        return fluid.isEmpty() ? stack.getHoverName() : fluid.getHoverName();
    }

    public static List<Component> fluidTooltip(FluidStack fluid, boolean advanced) {
        List<Component> lines = new ArrayList<>();
        lines.add(fluid.getHoverName());
        ResourceLocation id = BuiltInRegistries.FLUID.getKey(fluid.getFluid());
        if (advanced) lines.add(Component.literal(id.toString()).withStyle(ChatFormatting.DARK_GRAY));
        String modName = ModList.get().getModContainerById(id.getNamespace())
            .map(c -> c.getModInfo().getDisplayName()).orElse(id.getNamespace());
        lines.add(Component.literal(modName).withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
        return lines;
    }

    /** Builds a fluid filter tagging {@code fluid}'s type: the first addon riding item logistics, else the first with
     *  its own backend. */
    public static ItemStack makeFluidFilter(FluidStack fluid) {
        if (fluid.isEmpty() || providers.isEmpty()) return ItemStack.EMPTY;
        for (FluidKeyProvider provider : providers)
            if (!(provider instanceof BackedKeyProvider)) return provider.keyOf(fluid);
        return providers.getFirst().keyOf(fluid);
    }

    /**
     * The fluid held in a container item
     */
    public static FluidStack fluidInContainer(ItemStack container) {
        if (container.isEmpty()) return FluidStack.EMPTY;
        if (isFluidFilter(container)) {
            FluidStack fluid = getFilterFluid(container);
            if (!fluid.isEmpty()) return fluid.copy();
        }
        // Potion bottles carry no standard fluid-handler capability; read their Create potion fluid directly
        if (PotionFluidHandler.isPotionItem(container)) {
            FluidStack potion = PotionFluidHandler.getFluidFromPotionItem(container);
            if (!potion.isEmpty()) return potion.copy();
        }
        // buckets
        IFluidHandlerItem handler = container.getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null) return FluidStack.EMPTY;
        for (int i = 0; i < handler.getTanks(); i++) {
            FluidStack fluid = handler.getFluidInTank(i);
            if (!fluid.isEmpty()) return fluid.copy();
        }
        return FluidStack.EMPTY;
    }
}
