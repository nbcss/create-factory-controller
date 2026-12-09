package io.github.nbcss.createfactorycontroller.api.client;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Look of gauge screens, registered through {@link RegisterGaugeScreenStylesEvent}. Each unset part, and each part
 * whose texture or palette isn't installed, keeps the layer below: gauge over resource type over the item look.
 */
public final class GaugeScreenStyle {

    @Nullable private final Region setFilterBackground;
    @Nullable private final Region recipeBackground;
    @Nullable private final Arrow arrow;
    @Nullable private final IntervalLabel intervalLabel;
    @Nullable private final ResourceLocation packageItem;
    @Nullable private final String helpPalette;
    @Nullable private final String filterHint;

    private GaugeScreenStyle(Builder b) {
        setFilterBackground = b.setFilterBackground;
        recipeBackground = b.recipeBackground;
        arrow = b.arrow;
        intervalLabel = b.intervalLabel;
        packageItem = b.packageItem;
        helpPalette = b.helpPalette;
        filterHint = b.filterHint;
    }

    public static Builder builder() {
        return new Builder();
    }

    @Nullable public Region setFilterBackground() { return setFilterBackground; }
    @Nullable public Region recipeBackground() { return recipeBackground; }
    @Nullable public Arrow arrow() { return arrow; }
    @Nullable public IntervalLabel intervalLabel() { return intervalLabel; }
    @Nullable public ResourceLocation packageItem() { return packageItem; }
    @Nullable public String helpPalette() { return helpPalette; }
    @Nullable public String filterHint() { return filterHint; }

    /** Region at ({@code u}, {@code v}) of a {@code sheetWidth}×{@code sheetHeight} texture. */
    public record Region(ResourceLocation texture, int u, int v, int sheetWidth, int sheetHeight) {}

    /**
     * The recipe screen's request-timer arrow, filling up as the next request nears: {@code frames} frames of
     * {@code width}×{@code height} stacked top to bottom in {@code texture} ({@code width} × {@code frames·height}),
     * drawn at ({@code x}, {@code y}) of the 200×184 panel.
     */
    public record Arrow(ResourceLocation texture, int x, int y, int width, int height, int frames) {
        public Arrow {
            Objects.requireNonNull(texture);
            if (width < 1 || height < 1 || frames < 1) throw new IllegalArgumentException("Empty gauge arrow");
        }
    }

    /**
     * The recipe screen's request-interval label, drawn right-aligned at ({@code rightX}, {@code y}) of the panel;
     * hovering or scrolling the ({@code hitX}, {@code hitY}, {@code hitWidth}, {@code hitHeight}) area shows and
     * adjusts it.
     */
    public record IntervalLabel(int rightX, int y, int hitX, int hitY, int hitWidth, int hitHeight) {}

    public static final class Builder {
        @Nullable private Region setFilterBackground;
        @Nullable private Region recipeBackground;
        @Nullable private Arrow arrow;
        @Nullable private IntervalLabel intervalLabel;
        @Nullable private ResourceLocation packageItem;
        @Nullable private String helpPalette;
        @Nullable private String filterHint;

        private Builder() {}

        /** The set-filter screen background, drawn at Create's factory-gauge set-item size. */
        public Builder setFilterBackground(Region region) {
            setFilterBackground = Objects.requireNonNull(region);
            return this;
        }

        /** The recipe screen background (200×184). Its slots and buttons keep the default layout; only the arrow
         *  and interval label move. */
        public Builder recipeBackground(Region region) {
            recipeBackground = Objects.requireNonNull(region);
            return this;
        }

        /** The request-timer arrow. Without {@link #intervalLabel}, the label keeps the type default's place and its
         *  hover area becomes the arrow. */
        public Builder arrow(Arrow arrow) {
            this.arrow = Objects.requireNonNull(arrow);
            return this;
        }

        public Builder intervalLabel(IntervalLabel label) {
            intervalLabel = Objects.requireNonNull(label);
            return this;
        }

        /** Item drawn in the recipe screen's open-promise slot (a package or similar). */
        public Builder packageItem(ResourceLocation item) {
            packageItem = Objects.requireNonNull(item);
            return this;
        }

        /**
         * Colour palette of the screens' help button.
         */
        public Builder helpPalette(String name) {
            helpPalette = Objects.requireNonNull(name);
            return this;
        }

        /** Translation key of the set-filter screen's empty-slot hint, replacing the one built from what the gauge
         *  accepts (e.g. which containers hold its resource). */
        public Builder filterHint(String translationKey) {
            filterHint = Objects.requireNonNull(translationKey);
            return this;
        }

        public GaugeScreenStyle build() {
            return new GaugeScreenStyle(this);
        }
    }
}
