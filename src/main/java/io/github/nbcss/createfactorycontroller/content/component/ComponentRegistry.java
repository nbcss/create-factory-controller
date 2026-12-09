package io.github.nbcss.createfactorycontroller.content.component;

import com.mojang.logging.LogUtils;
import io.github.nbcss.createfactorycontroller.api.GaugeConfiguration;
import io.github.nbcss.createfactorycontroller.api.SchematicPanel;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.api.ResourceKeyProvider;
import io.github.nbcss.createfactorycontroller.api.SchematicImporter;
import io.github.nbcss.createfactorycontroller.content.compat.DeployerCompat;
import io.github.nbcss.createfactorycontroller.content.compat.deployer.DeployerFluidKeys;
import io.github.nbcss.createfactorycontroller.content.compat.deployer.DeployerStock;
import io.github.nbcss.createfactorycontroller.content.compat.ResourceKeys;
import io.github.nbcss.createfactorycontroller.content.component.arithmetic.ArithmeticTubeBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.gauge.ConfiguredGaugeBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.gauge.LogicalTubeBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.gauge.VirtualGaugeBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.redstone.ButtonBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.redstone.LeverBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.redstone.PulseExtenderBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.redstone.PulseRepeaterBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.redstone.PulseTimerBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.requester.RedstoneRequesterBehaviour;
import io.github.nbcss.createfactorycontroller.content.helper.GaugeMigration;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.*;

/**
 * Central registry for virtual components.
 */
public final class ComponentRegistry {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Registration order preserved ({@link LinkedHashMap}) so the allowed-components listing is stable. */
    private static final Map<String, VirtualComponentBehaviour.Type> TYPE_REGISTRY = new LinkedHashMap<>();
    private static final Map<ResourceLocation, VirtualComponentBehaviour.Type> ITEM_REGISTRY = new HashMap<>();

    public static void registerType(VirtualComponentBehaviour.Type type) {
        TYPE_REGISTRY.put(type.id(), type);
        for (ResourceLocation item : type.items())
            registerItem(item, type);
    }

    public static void registerItem(ResourceLocation item, VirtualComponentBehaviour.Type type) {
        ITEM_REGISTRY.put(item, type);
    }

    static {
        registerType(VirtualGaugeBehaviour.TYPE);
        registerType(VirtualRedstoneLinkBehaviour.TYPE);
        registerType(LogicalTubeBehaviour.TYPE);
        registerType(ArithmeticTubeBehaviour.TYPE);
        registerType(LeverBehaviour.TYPE);
        registerType(ButtonBehaviour.TYPE);
        registerType(PulseRepeaterBehaviour.TYPE);
        registerType(PulseExtenderBehaviour.TYPE);
        registerType(PulseTimerBehaviour.TYPE);
        registerType(RedstoneRequesterBehaviour.TYPE);
    }

    /** See {@link io.github.nbcss.createfactorycontroller.api.RegisterControllerResourcesEvent#registerGauge}. A
     *  Deployer gauge's keys are built here and registered once the gauge is. */
    public static void registerGauge(GaugeConfiguration configuration) {
        ResourceKeyProvider keys = configuration.keys();
        SchematicImporter importer = configuration.schematicImporter();
        boolean deployer = configuration.deployerStock() != null;
        if (deployer) {
            if (!DeployerCompat.isLoaded()) {
                LOGGER.warn("Skipping controller component '{}': Deployer isn't installed.", configuration.id());
                return;
            }
            DeployerFluidKeys fluidKeys = DeployerStock.keys(configuration);
            if (fluidKeys == null) return;
            keys = fluidKeys;
            if (importer == null) importer = DeployerStock.importer(configuration, fluidKeys);
        }
        if (!tryRegisterType(new ConfiguredGaugeBehaviour.ConfiguredGaugeType(configuration, keys, importer)) || keys == null) return;
        if (deployer) ResourceKeys.register(keys);
        ResourceKeys.claim(keys);
    }

    /** Registers an addon's type; a taken id, no item, or an unregistered or already used item is logged and
     *  skipped. */
    public static boolean tryRegisterType(VirtualComponentBehaviour.Type type) {
        String problem = TYPE_REGISTRY.containsKey(type.id()) ? "its id is taken"
            : type.items().isEmpty() ? "it has no item"
            : type.items().stream()
                .map(item -> !BuiltInRegistries.ITEM.containsKey(item) ? "item " + item + " isn't registered"
                    : ITEM_REGISTRY.containsKey(item) ? "item " + item + " is already a component" : null)
                .filter(Objects::nonNull).findFirst().orElse(null);
        if (problem != null) {
            LOGGER.warn("Skipping controller component '{}': {}.", type.id(), problem);
            return false;
        }
        registerType(type);
        return true;
    }

    /** The first component type whose importer claims a world panel for schematic import, else null. */
    @Nullable
    public static VirtualComponentBehaviour.Type schematicClaim(SchematicPanel panel) {
        for (VirtualComponentBehaviour.Type type : TYPE_REGISTRY.values())
            if (type.schematicImporter() != null && type.schematicImporter().claims(panel))
                return type;
        return null;
    }

    /** The component type placed by {@code item}, else null. */
    @Nullable
    public static VirtualComponentBehaviour.Type typeOf(Item item) {
        return ITEM_REGISTRY.get(BuiltInRegistries.ITEM.getKey(item));
    }

    /** Whether attaching {@code itemId} needs a controller logistics network */
    public static boolean needsNetwork(ResourceLocation itemId) {
        VirtualComponentBehaviour.Type type = ITEM_REGISTRY.get(itemId);
        return type != null && type.isRequireNetwork();
    }

    /**
     * Builds a fresh component for a freshly-placed item. {@code networkId} is the resolved logistics network for
     * gauges (ignored by networkless components).
     */
    public static VirtualComponentBehaviour createFromItem(FactoryControllerBlockEntity controller,
                                                           VirtualComponentPosition pos,
                                                           Item item,
                                                           @Nullable UUID networkId) {
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
        VirtualComponentBehaviour.Type type = ITEM_REGISTRY.get(itemId);
        return type == null ? null : type.create(controller, pos, item, networkId);
    }

    // ── Item acceptance ───────────────────────────────────────────────────────

    public static boolean contains(ResourceLocation id) {
        return ITEM_REGISTRY.containsKey(id);
    }

    public static Collection<VirtualComponentBehaviour.Type> types() {
        return TYPE_REGISTRY.values();
    }

    /** A stack is a valid component if its item id is registered. */
    public static boolean containsItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return contains(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /**
     * A stack is a <i>network</i> component if it is a registered component that attaches to a logistics
     * network (a gauge) — i.e. not a networkless item like the redstone link. The network selector only
     * tunes / highlights for these, so a held redstone link is left alone.
     */
    public static boolean containsNetworkItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return contains(id) && needsNetwork(id);
    }

    /** See {@link VirtualComponentBehaviour.Type#isPreconfigured}. */
    public static boolean isPreconfigured(ItemStack stack) {
        if (stack.isEmpty()) return false;
        VirtualComponentBehaviour.Type type = ITEM_REGISTRY.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        return type != null && type.isPreconfigured(stack);
    }

    /**
     * Reconstructs a component from NBT, dispatching on the stored {@code "Type"} id.
     * Returns {@code null} for an unknown type (e.g. a component from a mod no longer present).
     */
    @Nullable
    public static VirtualComponentBehaviour fromNBT(FactoryControllerBlockEntity controller,
                                                    CompoundTag tag, HolderLookup.Provider registries) {
        tag = GaugeMigration.migrate(tag);
        String typeId = tag.getString("Type");
        VirtualComponentBehaviour.Type type = TYPE_REGISTRY.get(typeId);
        return type == null ? null : type.fromNBT(controller, tag, registries);
    }

    // ── Client sync (binary) ──────────────────────────────────────────────────

    public static void writeComponent(net.minecraft.network.RegistryFriendlyByteBuf buf, VirtualComponentBehaviour c) {
        buf.writeUtf(c.typeId());
        c.writeClient(buf);
    }

    /** Reconstructs a client component from {@link #writeComponent}. A null (unknown type) desyncs the rest of the
     *  buffer, but the sync path is only ever same-mod-version client↔server, so every written type is known here. */
    @Nullable
    public static VirtualComponentBehaviour readComponent(net.minecraft.network.RegistryFriendlyByteBuf buf) {
        VirtualComponentBehaviour.Type type = TYPE_REGISTRY.get(buf.readUtf());
        return type == null ? null : type.fromClient(buf);
    }
}
