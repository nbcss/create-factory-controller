package io.github.nbcss.createfactorycontroller.api;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * How a gauge's target threshold is measured; one of its {@link ResourceType}'s units, built by
 * {@link ResourceType.Builder#unit}. Saved and synced by {@link #id}.
 */
public final class ThresholdUnit {

    private static final Map<String, ThresholdUnit> BY_ID = new HashMap<>();
    /** Maximum value in gauge's target storage amount */
    private static final int MAX_REQUEST_COUNT = 9_999;

    public final String id;
    public final String suffix;
    /** Base units per one of this unit; 0 = one stack of the filter item. */
    private final int multiplier;
    private final String translationKey;
    /** Set by the owning type's constructor. */
    ResourceType type;

    ThresholdUnit(String id, String suffix, int multiplier, String translationKey) {
        this.id = id;
        this.suffix = suffix;
        this.multiplier = multiplier;
        this.translationKey = translationKey;
    }

    static void register(ThresholdUnit unit) {
        BY_ID.put(unit.id, unit);
    }

    @Nullable
    static ThresholdUnit byIdOrNull(String id) {
        return BY_ID.get(id);
    }

    /** The registered unit {@code id}, or {@link ResourceType#ITEM}'s fine unit when unknown. */
    public static ThresholdUnit byId(String id) {
        ThresholdUnit unit = BY_ID.get(id);
        return unit != null ? unit : ResourceType.ITEM.fineUnit();
    }

    /** What this unit measures; units of different types never mix. */
    public ResourceType type() {
        return type;
    }

    public int getMaxRequestCount() {
        return MAX_REQUEST_COUNT;
    }

    /** Next unit of the same type, advancing by {@code dir} (±1). */
    public ThresholdUnit cycle(int dir) {
        List<ThresholdUnit> units = type.units();
        return units.get(Math.floorMod(units.indexOf(this) + Integer.signum(dir == 0 ? 1 : dir), units.size()));
    }

    /**
     * Formats a bulk base-unit amount (mB / GU) in THIS unit: a coarse unit (B / kGU) rounds to one decimal, a
     * multiplier-1 unit is exact.
     */
    public String formatInUnit(int amount) {
        int multiplier = toCountMultiplier(ItemStack.EMPTY);
        if (multiplier == 1) return amount + suffix;
        return BigDecimal.valueOf(amount).divide(BigDecimal.valueOf(multiplier), 1, RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString() + suffix;
    }

    /**
     * Renders a threshold {@code value} expressed in THIS unit for display: a bulk amount uses this unit's own
     * notation, an item/stack amount is the plain count followed by the unit marker. Any class holding a count in
     * this unit (target, demand, minimum, …) can route it through here for one consistent look.
     */
    public String format(int value) {
        return format(value, false);
    }

    /**
     * {@link #format(int)} with {@code thousandsSeparator} toggling the {@code 1,234} grouping of item/stack counts
     * (bulk units ignore it — they carry their own notation).
     */
    public String format(int value, boolean thousandsSeparator) {
        String number = thousandsSeparator && !type.isBulk() ? String.format(Locale.US, "%,d", value)
            : Integer.toString(value);
        return number + suffix;
    }

    public int toCountMultiplier(ItemStack stack) {
        return multiplier > 0 ? multiplier : Math.max(1, stack.getMaxStackSize());
    }

    /** Display label for the unit box / tooltip. */
    public Component label() {
        return Component.translatable(translationKey);
    }

    public Component tooltipLine(boolean active) {
        return Component.literal(active ? "-> " : "> ").append(label())
            .withStyle(active ? ChatFormatting.WHITE : ChatFormatting.GRAY);
    }

    @Override
    public String toString() {
        return id;
    }
}
