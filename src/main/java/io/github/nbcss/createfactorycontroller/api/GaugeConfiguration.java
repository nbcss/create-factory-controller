package io.github.nbcss.createfactorycontroller.api;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * A gauge item that can be placed on the controller board. By default the gauge rides Create's item logistics: stock,
 * promises and requests use its filter as an item key. With {@link Builder#keys} it measures those keys' resource type;
 * with {@link Builder#deployerStock} it measures a Deployer stock type instead; with neither, it is an item gauge like
 * Create's factory gauge.
 * <p>
 * Describes a gauge kind, registered once; a placed gauge's own settings (filter, target) are separate.
 */
public final class GaugeConfiguration {

    private final String id;
    private final ResourceLocation item;
    @Nullable private final ResourceKeyProvider keys;
    @Nullable private final ResourceLocation deployerStock;
    @Nullable private final ResourceType deployerType;
    private final int color;
    private final String sortOrder;
    private final ResourceLocation sprites;
    @Nullable private final SchematicImporter schematicImporter;

    private GaugeConfiguration(Builder b) {
        id = b.id;
        item = b.item;
        keys = b.keys;
        deployerStock = b.deployerStock;
        deployerType = b.deployerType;
        color = b.color != null ? b.color : type().gaugeColor;
        sortOrder = b.sortOrder != null ? b.sortOrder : "zzz_" + id;
        sprites = b.sprites != null ? b.sprites : type().gaugeSprites;
        schematicImporter = b.schematicImporter;
    }

    /**
     * Starts a configuration.
     *
     * @param id   the component type id, any string unique among board components. It is saved in boards and
     *             blueprints, returned to ComputerCraft scripts and matched by search, so never change it. When the
     *             gauge is no longer registered, its saved components are dropped on load.
     * @param item the gauge item placed on the board; it must be registered
     */
    public static Builder builder(String id, ResourceLocation item) {
        return new Builder(id, item);
    }

    public String id() { return id; }
    public ResourceLocation item() { return item; }
    /** The keys this gauge builds and accepts; null for an item gauge. */
    @Nullable public ResourceKeyProvider keys() { return keys; }
    /** The Deployer stock type this gauge measures, or null. */
    @Nullable public ResourceLocation deployerStock() { return deployerStock; }
    /** The resource type this gauge measures. */
    public ResourceType type() {
        return deployerType != null ? deployerType : keys == null ? ResourceType.ITEM : keys.type();
    }
    public int color() { return color; }
    public String sortOrder() { return sortOrder; }
    public ResourceLocation sprites() { return sprites; }
    @Nullable public SchematicImporter schematicImporter() { return schematicImporter; }

    public static final class Builder {
        private final String id;
        private final ResourceLocation item;
        @Nullable private ResourceKeyProvider keys;
        @Nullable private ResourceLocation deployerStock;
        @Nullable private ResourceType deployerType;
        @Nullable private Integer color;
        @Nullable private String sortOrder;
        @Nullable private ResourceLocation sprites;
        @Nullable private SchematicImporter schematicImporter;

        private Builder(String id, ResourceLocation item) {
            this.id = Objects.requireNonNull(id);
            this.item = Objects.requireNonNull(item);
        }

        /** Makes this gauge measure {@code keys}' type; its filters are only these keys (from held containers and
         *  recipe-viewer drops), since each logistics system's packagers report only their own keys. Pass the
         *  instance given to {@link RegisterControllerResourcesEvent#registerKeys}: the factory gauge then stops
         *  taking these keys, which it takes from every unclaimed provider. */
        public Builder keys(ResourceKeyProvider keys) {
            this.keys = Objects.requireNonNull(keys);
            return this;
        }

        /**
         * Makes this gauge measure the Deployer stock type {@code stockType} (its {@code deployer:stock_inventory}
         * registry id) as {@code type}: stock, promises and requests go through Deployer's generic logistics, and
         * the keys and schematic importer (that type's world panels, at their own scale) are built for it. Replaces
         * {@link #keys}. The gauge is skipped with a warning when Deployer or the stock type is missing. Only
         * fluid-valued stock types ({@link ResourceType#FLUID}) are supported so far.
         */
        public Builder deployerStock(ResourceLocation stockType, ResourceType type) {
            deployerStock = Objects.requireNonNull(stockType);
            deployerType = Objects.requireNonNull(type);
            return this;
        }

        /** Wire and frame colour, {@code 0xRRGGBB}. Default the type's. */
        public Builder color(int rgb) {
            color = rgb;
            return this;
        }

        /** Arrangement key in component listings, compared as plain strings. Default {@code "zzz_" + id}. */
        public Builder sortOrder(String order) {
            sortOrder = Objects.requireNonNull(order);
            return this;
        }

        /** Base of the board sprites (GUI atlas): {@code <base>/back} and {@code <base>/front}. Default the type's. */
        public Builder sprites(ResourceLocation base) {
            sprites = Objects.requireNonNull(base);
            return this;
        }

        /** Claims world panels and reads their settings for schematic import. Default: only panels of this gauge's
         *  own block, read from Create's panel fields. */
        public Builder schematicImporter(SchematicImporter importer) {
            schematicImporter = Objects.requireNonNull(importer);
            return this;
        }

        public GaugeConfiguration build() {
            if (keys != null && deployerStock != null)
                throw new IllegalStateException("Gauge " + id + " sets both keys and deployerStock");
            return new GaugeConfiguration(this);
        }
    }
}
