package io.github.nbcss.createfactorycontroller.api;

import com.mojang.logging.LogUtils;
import com.simibubi.create.content.logistics.BigItemStack;
import io.github.nbcss.createfactorycontroller.content.compat.ResourceKeys;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * What a gauge filter measures. {@link #ITEM} is plain items; every other type is "bulk": its keys are virtual items
 * riding Create's item logistics, counted in a base unit (mB, GU, …), one recipe slot per ingredient, never
 * ignore-data. Register a new type with {@link RegisterControllerResourcesEvent#registerResourceType}; subclass it
 * (constructor taking a {@link Builder}) to change how amounts are written.
 */
public class ResourceType {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<ResourceLocation> IDS = new HashSet<>();

    public static final ResourceType ITEM = register(new ResourceType(builder(id("item")).baseAmount(1)
            .unit("ITEMS", "", 1, "create.schedule.condition.threshold.items")
            .stackUnit("STACKS", "▤", "create.schedule.condition.threshold.stacks")) {
        @Override public int ingredientCap(ItemStack ingredient) { return Math.max(1, ingredient.getMaxStackSize()); }
        @Override public ThresholdUnit defaultUnit() { return fineUnit(); }
        @Override public String format(int amount) { return String.valueOf(amount); }
        @Override public String formatShort(int amount) { return String.valueOf(amount); }

        /** Stock-Keeper-style abbreviation */
        @Override
        public String abbreviate(int count) {
            if (count >= BigItemStack.INF) return INFINITE;
            return count >= 1000000 ? count / 1000000 + "m"
                : count >= 10000 ? count / 1000 + "k"
                : count >= 1000 ? (float) (count * 10 / 1000) / 10.0F + "k"
                : count >= 100 ? count + "" : " " + count;
        }
    });

    public static final ResourceType FLUID = register(new ResourceType(builder(id("fluid"))
            .ingredientCap(90_000).outputCap(64_000).patternGlyph("b")
            .gaugeColor(0xE2816C).gaugeSprites(id("components/fluid_gauge"))
            .unit("FLUID_MB", "mB", 1, "createfactorycontroller.gui.unit_fluid_mb")
            .unit("FLUID_BUCKET", "B", 1000, "createfactorycontroller.gui.unit_fluid_bucket")) {
        @Override
        public String abbreviate(int mb) {
            if (mb >= BigItemStack.INF) return INFINITE;
            if (mb >= 1_000_000) return compactUnit(mb, 1_000_000, "kB");
            if (mb >= 100) return compactUnit(mb, 1000, "B");
            return mb + "mB";
        }
    });

    public static final ResourceType GAS = register(new ResourceType(builder(id("gas")).patternGlyph("k")
            .gaugeColor(0xBC8EED).gaugeSprites(id("components/gas_gauge"))
            .unit("GAS_GU", "GU", 1, "createfactorycontroller.gui.unit_gas_gu")
            .unit("GAS_KGU", "kGU", 1000, "createfactorycontroller.gui.unit_gas_kgu")) {
        @Override
        public String format(int amount) {
            return amount < 1_000_000 ? super.format(amount) : rounded(amount, 1_000_000, 2) + "MGU";
        }

        @Override
        public String formatShort(int amount) {
            return amount < 1_000_000 ? super.formatShort(amount) : rounded(amount, 1_000_000, 1) + "MGU";
        }

        /** The compact sheet has no G/U glyphs, so gas shows a bare count with a k/m suffix. */
        @Override
        public String abbreviate(int gu) {
            if (gu >= BigItemStack.INF) return INFINITE;
            if (gu >= 1_000_000) return compactUnit(gu, 1_000_000, "m");
            if (gu >= 1000) return compactUnit(gu, 1000, "k");
            return ITEM.abbreviate(gu);
        }
    });

    protected static final String INFINITE = "∞";

    public final ResourceLocation id;
    /** Amount a fresh ingredient wire asks for, and what one ordered production pattern stands for (1 B / 1 kGU). */
    public final int baseAmount;
    /** Max amount of one bulk ingredient per craft (items cap at their stack size). */
    public final int bulkIngredientCap;
    /** Max produced amount per request for a bulk output (items use the gauge's own cap). */
    public final int bulkOutputCap;
    /** Compact-font suffix for a count of production patterns (one pattern = {@link #baseAmount}). */
    public final String patternGlyph;
    /** Defaults of a defined gauge measuring this type: wire and frame colour, board sprite base. */
    public final int gaugeColor;
    public final ResourceLocation gaugeSprites;
    private final List<ThresholdUnit> units;

    protected ResourceType(Builder b) {
        if (b.units.isEmpty()) throw new IllegalArgumentException("Resource type " + b.id + " has no units");
        id = b.id;
        baseAmount = b.baseAmount;
        bulkIngredientCap = b.ingredientCap;
        bulkOutputCap = b.outputCap;
        patternGlyph = b.patternGlyph;
        gaugeColor = b.gaugeColor;
        gaugeSprites = b.gaugeSprites;
        units = List.copyOf(b.units);
        for (ThresholdUnit unit : units) unit.type = this;
    }

    public static Builder builder(ResourceLocation id) {
        return new Builder(id);
    }

    /** The type of {@code stack} as a gauge filter: the type of the registered keys it is one of, else ITEM. */
    public static ResourceType of(ItemStack stack) {
        return ResourceKeys.typeOf(stack);
    }

    public static boolean isBulk(ItemStack stack) {
        return of(stack).isBulk();
    }

    public boolean isBulk() {
        return this != ITEM;
    }

    /** Threshold units in unit-box cycle order, finest first. */
    public List<ThresholdUnit> units() {
        return units;
    }

    /** Max amount of {@code ingredient} (of this type) in one craft. */
    public int ingredientCap(ItemStack ingredient) {
        return bulkIngredientCap;
    }

    /** Unit a gauge switches to when its filter becomes this type. */
    public ThresholdUnit defaultUnit() {
        return coarseUnit();
    }

    /** The {fine, coarse} unit pair: first and last of {@link #units()}. */
    public ThresholdUnit fineUnit() {
        return units.getFirst();
    }

    public ThresholdUnit coarseUnit() {
        return units.getLast();
    }

    /** Full-precision amount in base units: {@code 1234mB}, {@code 1.234B}. Default: the largest unit not above the
     *  amount, up to 3 decimals. */
    public String format(int amount) {
        return scaled(amount, 3);
    }

    /** Compact amount (one decimal) for tight labels: {@code 1.2B}. */
    public String formatShort(int amount) {
        return scaled(amount, 1);
    }

    /** Amount for the compact sprite font (digits, {@code .kmB▤∞} and a few signs; other characters are skipped). */
    public String abbreviate(int amount) {
        if (amount >= BigItemStack.INF) return INFINITE;
        ThresholdUnit unit = unitFor(amount);
        int multiplier = unit.toCountMultiplier(ItemStack.EMPTY);
        return multiplier == 1 ? ITEM.abbreviate(amount) : compactUnit(amount, multiplier, unit.suffix);
    }

    private String scaled(int amount, int scale) {
        ThresholdUnit unit = unitFor(amount);
        int multiplier = unit.toCountMultiplier(ItemStack.EMPTY);
        return (multiplier == 1 ? String.valueOf(amount) : rounded(amount, multiplier, scale)) + unit.suffix;
    }

    private ThresholdUnit unitFor(int amount) {
        ThresholdUnit best = units.getFirst();
        for (ThresholdUnit unit : units)
            if (unit.toCountMultiplier(ItemStack.EMPTY) <= amount) best = unit;
        return best;
    }

    protected static String rounded(int amount, int divisor, int scale) {
        return BigDecimal.valueOf(amount).divide(BigDecimal.valueOf(divisor), scale, RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString();
    }

    protected static String compactUnit(int amount, int divisor, String suffix) {
        if (amount % divisor == 0) return (amount / divisor) + suffix;
        if (amount / divisor <= 10)
            return String.format(Locale.ROOT, "%.1f%s", Math.floor(amount / (divisor / 10.0)) / 10.0, suffix);
        return String.format(Locale.ROOT, "%.0f%s", Math.floor(amount / (double) divisor), suffix);
    }

    @Override
    public String toString() {
        return id.toString();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("createfactorycontroller", path);
    }

    /** Registers {@code type} and its units; a taken type or unit id is logged and skipped. */
    static synchronized <T extends ResourceType> T register(T type) {
        String taken = IDS.contains(type.id) ? "its id"
            : type.units().stream().filter(u -> ThresholdUnit.byIdOrNull(u.id) != null).map(u -> "unit id " + u.id)
                .findFirst().orElse(null);
        if (taken != null) {
            LOGGER.warn("Skipping controller resource type {}: {} is taken.", type.id, taken);
            return type;
        }
        IDS.add(type.id);
        for (ThresholdUnit unit : type.units()) ThresholdUnit.register(unit);
        return type;
    }

    static synchronized boolean isRegistered(ResourceType type) {
        return IDS.contains(type.id) && ThresholdUnit.byIdOrNull(type.fineUnit().id) == type.fineUnit();
    }

    public static final class Builder {
        private final ResourceLocation id;
        private int baseAmount = 1000;
        private int ingredientCap = 1_000_000;
        private int outputCap = 1_000_000;
        private String patternGlyph = "";
        private int gaugeColor = 0xFBDC7D;
        private ResourceLocation gaugeSprites = id("components/factory_gauge");
        private final List<ThresholdUnit> units = new ArrayList<>();

        private Builder(ResourceLocation id) {
            this.id = Objects.requireNonNull(id);
        }

        /** Amount of a fresh ingredient wire and of one ordered production pattern. Default 1000. */
        public Builder baseAmount(int amount) {
            baseAmount = amount;
            return this;
        }

        /** Max amount of one ingredient per craft. Default 1,000,000. */
        public Builder ingredientCap(int cap) {
            ingredientCap = cap;
            return this;
        }

        /** Max produced amount per request. Default 1,000,000. */
        public Builder outputCap(int cap) {
            outputCap = cap;
            return this;
        }

        /** Compact-font suffix after a count of production patterns. Default none. */
        public Builder patternGlyph(String glyph) {
            patternGlyph = Objects.requireNonNull(glyph);
            return this;
        }

        /** Default wire and frame colour of gauges measuring this type, {@code 0xRRGGBB}. Default the item gauge's. */
        public Builder gaugeColor(int rgb) {
            gaugeColor = rgb;
            return this;
        }

        /** Default board sprite base of gauges measuring this type (see {@link GaugeConfiguration.Builder#sprites}).
         *  Default the item gauge's. */
        public Builder gaugeSprites(ResourceLocation base) {
            gaugeSprites = Objects.requireNonNull(base);
            return this;
        }

        /**
         * Adds a threshold unit; add them finest first. The first is the fine unit, the last the coarse (default)
         * unit, and amounts are written with the largest unit not above them.
         *
         * @param id             any string unique among all units; saved in gauges, so never change it
         * @param suffix         written after amounts in this unit
         * @param multiplier     base units per one of this unit (≥ 1)
         * @param translationKey the unit's name in the unit box
         */
        public Builder unit(String id, String suffix, int multiplier, String translationKey) {
            if (multiplier < 1) throw new IllegalArgumentException("Unit multiplier must be at least 1");
            units.add(new ThresholdUnit(id, suffix, multiplier, translationKey));
            return this;
        }

        private Builder stackUnit(String id, String suffix, String translationKey) {
            units.add(new ThresholdUnit(id, suffix, 0, translationKey));
            return this;
        }

        public ResourceType build() {
            return new ResourceType(this);
        }
    }
}
