package io.github.nbcss.createfactorycontroller.content.component.gauge;

import io.github.nbcss.createfactorycontroller.api.FluidKeyProvider;
import io.github.nbcss.createfactorycontroller.api.GaugeConfiguration;
import io.github.nbcss.createfactorycontroller.api.ResourceType;
import io.github.nbcss.createfactorycontroller.api.ResourceKeyProvider;
import io.github.nbcss.createfactorycontroller.api.SchematicImporter;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.component.SyncCodecs;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.logistics.BackedKeyProvider;
import io.github.nbcss.createfactorycontroller.content.logistics.LogisticsBackend;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * A gauge registered through {@link GaugeConfiguration}. A keyed gauge builds filters with its own key provider, since
 * each logistics system's packagers report only their own keys; it requests through those keys' backend (Create's
 * item logistics unless they are a {@link BackedKeyProvider}).
 */
public class ConfiguredGaugeBehaviour extends VirtualGaugeBehaviour {

    private final ConfiguredGaugeType type;

    public ConfiguredGaugeBehaviour(ConfiguredGaugeType type, @Nullable FactoryControllerBlockEntity controller,
                                 VirtualComponentPosition position, UUID networkId, Item gaugeItem) {
        super(controller, position, networkId, gaugeItem);
        this.type = type;
    }

    public GaugeConfiguration configuration() {
        return type.configuration;
    }

    @Override public GaugeFilterResolver filterResolver() {
        return type.resolver != null ? type.resolver : super.filterResolver();
    }

    @Override public LogisticsControl logisticsControl() {
        return type.logistics != null ? type.logistics : super.logisticsControl();
    }

    @Override public LogisticsBackend backend() {
        return type.keys instanceof BackedKeyProvider backed ? backed.backend() : super.backend();
    }

    @Override protected VirtualComponentBehaviour.Type componentType() { return type; }
    @Override public ResourceLocation getTexture() { return type.configuration.sprites(); }
    @Override public ResourceLocation getFrontTexture() { return type.configuration.sprites().withSuffix("/front"); }
    @Override public int getColor() { return type.configuration.color(); }

    @Override public ResourceType measuredType() { return type.configuration.type(); }

    public static final class ConfiguredGaugeType implements VirtualComponentBehaviour.Type {
        private final GaugeConfiguration configuration;
        /** Null for an item gauge. */
        @Nullable private final ResourceKeyProvider keys;
        @Nullable private final SchematicImporter importer;
        /** Null for an item gauge (base gauge resolver). */
        @Nullable private final GaugeFilterResolver resolver;
        /** Null when the keys ride item logistics. */
        @Nullable private final LogisticsControl logistics;

        /** {@code keys}/{@code importer}: the configuration's own, or the ones built for its Deployer stock type. */
        public ConfiguredGaugeType(GaugeConfiguration configuration, @Nullable ResourceKeyProvider keys,
                           @Nullable SchematicImporter importer) {
            this.configuration = configuration;
            this.keys = keys;
            this.importer = importer;
            resolver = keys != null ? keyResolver(keys) : null;
            logistics = keys instanceof BackedKeyProvider backed ? LogisticsControl.of(backed.backend()) : null;
        }

        public GaugeConfiguration configuration() { return configuration; }

        @Override public String id() { return configuration.id(); }
        @Override public String order() { return configuration.sortOrder(); }
        @Override public List<ResourceLocation> items() { return List.of(configuration.item()); }
        @Override public int color() { return configuration.color(); }
        @Override public boolean isRequireNetwork() { return true; }
        @Override public SchematicImporter schematicImporter() { return importer; }

        @Override
        public VirtualComponentBehaviour create(FactoryControllerBlockEntity controller, VirtualComponentPosition pos,
                                                Item item, UUID networkId) {
            return new ConfiguredGaugeBehaviour(this, controller, pos, networkId, item);
        }

        @Override
        public VirtualComponentBehaviour fromNBT(FactoryControllerBlockEntity controller, CompoundTag tag,
                                                 HolderLookup.Provider registries) {
            VirtualComponentPosition pos = VirtualComponentPosition.fromNBT(tag.getCompound("Pos"));
            Item gaugeItem = BuiltInRegistries.ITEM.get(ResourceLocation.parse(tag.getString("Item")));
            ConfiguredGaugeBehaviour b = new ConfiguredGaugeBehaviour(this, controller, pos, tag.getUUID("Network"), gaugeItem);
            b.readNBT(tag, registries);
            return b;
        }

        @Override
        public VirtualComponentBehaviour fromClient(RegistryFriendlyByteBuf buf) {
            VirtualComponentPosition pos = SyncCodecs.readPos(buf);
            Item item = BuiltInRegistries.ITEM.get(buf.readResourceLocation());
            String name = buf.readUtf();
            ConfiguredGaugeBehaviour g = new ConfiguredGaugeBehaviour(this, null, pos, buf.readUUID(), item);
            g.setCustomName(name);
            g.readClientBody(buf);
            return g;
        }
    }

    /** Accepts and builds only {@code keys}' keys. */
    private static GaugeFilterResolver keyResolver(ResourceKeyProvider keys) {
        return new GaugeFilterResolver() {
            @Override public boolean acceptsFilter(ItemStack filter) { return filter.isEmpty() || keys.isKey(filter); }
            @Override public boolean supportsIgnoreData() { return false; }
            @Override public boolean acceptsItemDrop() { return false; }
            @Override public boolean acceptsFluidDrop() { return keys instanceof FluidKeyProvider; }
            @Override public ItemStack fromCarried(ItemStack carried, int mouseButton) { return keys.keyFromCarried(carried); }

            @Override
            public ItemStack fromFluid(FluidStack fluid) {
                return keys instanceof FluidKeyProvider fluidKeys && !fluid.isEmpty() ? fluidKeys.keyOf(fluid) : ItemStack.EMPTY;
            }

            @Override
            public ItemStack fromIngredient(Object ingredient) {
                ItemStack key = keys.keyFromIngredient(ingredient);
                return keys.isKey(key) ? key : ItemStack.EMPTY;
            }
        };
    }
}
