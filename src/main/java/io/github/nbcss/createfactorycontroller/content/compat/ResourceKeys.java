package io.github.nbcss.createfactorycontroller.content.compat;

import com.simibubi.create.content.logistics.BigItemStack;
import io.github.nbcss.createfactorycontroller.api.FluidKeyProvider;
import io.github.nbcss.createfactorycontroller.api.ResourceKeyProvider;
import io.github.nbcss.createfactorycontroller.api.ResourceType;
import io.github.nbcss.createfactorycontroller.content.compat.fluids.FluidCompat;
import io.github.nbcss.createfactorycontroller.content.logistics.BackedKeyProvider;
import io.github.nbcss.createfactorycontroller.content.logistics.ItemLogisticsBackend;
import io.github.nbcss.createfactorycontroller.content.logistics.LogisticsBackend;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The key providers registered through {@link io.github.nbcss.createfactorycontroller.api.RegisterControllerResourcesEvent}.
 * Fluid providers are also handed to {@link FluidCompat}, which owns the fluid-specific paths.
 */
public final class ResourceKeys {

    /** Registration order; built-ins first. */
    private static volatile List<ResourceKeyProvider> providers = List.of();
    /** Providers a defined gauge measures. */
    private static volatile Set<ResourceKeyProvider> claimed = Set.of();
    /** Item logistics first, then each backed provider's backend. */
    private static volatile List<LogisticsBackend> backends = List.of(ItemLogisticsBackend.INSTANCE);

    private ResourceKeys() {}

    public static synchronized void register(ResourceKeyProvider provider) {
        List<ResourceKeyProvider> next = new ArrayList<>(providers);
        next.add(provider);
        providers = List.copyOf(next);
        if (provider instanceof FluidKeyProvider fluid) FluidCompat.register(fluid);
        if (provider instanceof BackedKeyProvider backed && !backends.contains(backed.backend())) {
            List<LogisticsBackend> nextBackends = new ArrayList<>(backends);
            nextBackends.add(backed.backend());
            backends = List.copyOf(nextBackends);
        }
    }

    public static synchronized void claim(ResourceKeyProvider provider) {
        Set<ResourceKeyProvider> next = new HashSet<>(claimed);
        next.add(provider);
        claimed = Set.copyOf(next);
    }

    /** The keys the factory gauge takes besides items: riding Create's item logistics, and no gauge claims them. */
    public static List<ResourceKeyProvider> factoryGaugeKeys() {
        return providers.stream().filter(p -> !claimed.contains(p)
            && !(p instanceof BackedKeyProvider)).toList();
    }

    /** The logistics system {@code key}'s stock lives in; item logistics for items and unknown keys. */
    public static LogisticsBackend backendOf(ItemStack key) {
        if (!key.isEmpty())
            for (ResourceKeyProvider provider : providers)
                if (provider instanceof BackedKeyProvider backed && provider.isKey(key)) return backed.backend();
        return ItemLogisticsBackend.INSTANCE;
    }

    /** {@code stacks} grouped by {@link #backendOf}; item logistics always has a (maybe empty) entry. */
    public static Map<LogisticsBackend, List<BigItemStack>> byBackend(List<BigItemStack> stacks) {
        Map<LogisticsBackend, List<BigItemStack>> grouped = new LinkedHashMap<>();
        grouped.put(ItemLogisticsBackend.INSTANCE, new ArrayList<>());
        for (BigItemStack b : stacks)
            grouped.computeIfAbsent(backendOf(b.stack), k -> new ArrayList<>()).add(b);
        return grouped;
    }

    public static List<LogisticsBackend> backends() {
        return backends;
    }

    public static ResourceType typeOf(ItemStack stack) {
        if (stack.isEmpty()) return ResourceType.ITEM;
        for (ResourceKeyProvider provider : providers)
            if (provider.isKey(stack)) return provider.type();
        return ResourceType.ITEM;
    }

    /** The non-fluid key for a held item, else EMPTY. Fluids go through {@link FluidCompat}. */
    public static ItemStack keyFromCarried(ItemStack carried) {
        if (carried.isEmpty()) return ItemStack.EMPTY;
        for (ResourceKeyProvider provider : providers) {
            if (provider instanceof FluidKeyProvider) continue;
            ItemStack key = provider.keyFromCarried(carried);
            if (!key.isEmpty()) return key;
        }
        return ItemStack.EMPTY;
    }

    /** What {@code stack} is looked up as in a recipe viewer: a key's resource, else the stack itself. */
    public static Object ingredientOf(ItemStack stack) {
        for (ResourceKeyProvider provider : providers)
            if (provider.isKey(stack)) return provider.ingredientFromKey(stack);
        return stack;
    }

    /** The non-fluid key for a recipe-viewer ingredient, else EMPTY. */
    public static ItemStack keyFromIngredient(Object ingredient) {
        for (ResourceKeyProvider provider : providers) {
            if (provider instanceof FluidKeyProvider) continue;
            ItemStack key = provider.keyFromIngredient(ingredient);
            if (!key.isEmpty()) return key;
        }
        return ItemStack.EMPTY;
    }
}
