package io.github.nbcss.createfactorycontroller.content.logistics;

import com.google.common.collect.Ordering;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager;
import io.github.nbcss.createfactorycontroller.content.component.gauge.VirtualGaugeBehaviour;
import it.unimi.dsi.fastutil.objects.Object2LongOpenCustomHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/** One network's allocation for one order. Summary stacks are read-only. */
public final class IngredientStock {
    public enum Mode { SPLIT, PIN, PLAN }

    public record SameItem(Item item) implements Predicate<ItemStack> {
        @Override public boolean test(ItemStack stack) { return stack.is(item); }
    }

    public record Portion(BigItemStack stock, int amount) {}

    public static final class Match {
        private final Predicate<ItemStack> accepts;
        private final long required;
        private final int slotSize;
        private int eligible;
        private int largest;
        private List<BigItemStack> partial;
        @Nullable public BigItemStack selected;
        public List<Portion> split = List.of();
        public long missing;

        private Match(Predicate<ItemStack> accepts, long required, int slotSize) {
            this.accepts = accepts;
            this.required = this.missing = required;
            this.slotSize = slotSize;
        }
    }

    private final InventorySummary summary;
    private Object2LongOpenCustomHashMap<ItemStack> reserved;
    private Reference2IntOpenHashMap<BigItemStack> taken;
    private Match first;
    private List<Match> shared;

    public IngredientStock(InventorySummary summary) {
        this.summary = summary;
    }

    public static IngredientStock forNetwork(UUID network) {
        return new IngredientStock(LogisticsManager.getSummaryOfNetwork(network, true));
    }

    public int available(ItemStack stack) {
        return remaining(stack, summary.getCountOf(stack));
    }

    public void reserve(ItemStack stack, long amount) {
        if (amount <= 0) return;
        if (reserved == null) reserved = new Object2LongOpenCustomHashMap<>(ItemStackLinkedSet.TYPE_AND_TAG);
        reserved.addTo(stack, amount);
    }

    public Match request(Predicate<ItemStack> accepts, long amount, int slotSize) {
        Match match = new Match(accepts, amount, slotSize);
        if (first == null) first = match;
        else {
            if (shared == null) {
                shared = new ArrayList<>();
                shared.add(first);
            }
            shared.add(match);
        }
        return match;
    }

    public int remaining(ItemStack stack, int count) {
        return reserved == null ? count : (int) Math.max(0, count - reserved.getLong(stack));
    }

    private int remaining(BigItemStack entry) {
        int count = remaining(entry.stack, entry.count);
        return taken == null ? count : count - taken.getInt(entry);
    }

    private void scan(Match match, Mode mode) {
        var items = summary.getItemMap();
        if (match.accepts instanceof SameItem same) {
            List<BigItemStack> group = items.get(same.item());
            if (group != null) scan(match, mode, group);
        } else {
            for (List<BigItemStack> group : items.values()) {
                scan(match, mode, group);
                if (match.missing == 0) break;
            }
        }
    }

    private void scan(Match match, Mode mode, List<BigItemStack> group) {
        boolean indexed = match.accepts instanceof SameItem;
        boolean countOptions = shared != null && taken == null;
        for (int i = 0; i < group.size(); i++) {
            BigItemStack entry = group.get(i);
            if (entry.count <= 0 || (!countOptions && entry.count <= match.largest)) continue;
            if (mode == Mode.PIN && entry.count < match.required) continue;
            if (!indexed && !match.accepts.test(entry.stack)) continue;
            int count = remaining(entry.stack, entry.count);
            if (count <= 0) continue;
            if (taken != null) count -= taken.getInt(entry);
            if (mode == Mode.PIN && count < match.required) continue;
            if (match.slotSize > 1 && entry.stack.getMaxStackSize() < match.slotSize) continue;
            if (mode == Mode.PLAN && shared == null) {
                match.missing -= Math.min(count, match.missing);
                if (match.missing == 0) return;
                continue;
            }
            if (countOptions) match.eligible++;
            if (count >= match.required) {
                if (count > match.largest) {
                    match.largest = count;
                    match.selected = entry;
                }
            } else if (match.selected == null) {
                if (match.partial == null) match.partial = new ArrayList<>();
                match.partial.add(entry);
            }
        }
    }

    public void allocate(Mode mode) {
        if (first == null) return;
        if (shared == null) {
            scan(first, mode);
            if (mode != Mode.PLAN) assign(first, mode);
            return;
        }

        // Rank narrower sources first, then larger requests.
        for (Match match : shared) scan(match, mode);
        shared.sort(Comparator.comparingInt((Match m) -> m.eligible).thenComparingLong(m -> -m.required));
        taken = new Reference2IntOpenHashMap<>(shared.size());
        for (Match match : shared) {
            // Only a previous allocation from the best stack can change the winner.
            if (match.selected != null && taken.containsKey(match.selected)) {
                match.selected = null;
                match.largest = 0;
                match.partial = null;
                scan(match, mode);
            }
            assign(match, mode);
        }
    }

    private void assign(Match match, Mode mode) {
        if (match.selected != null) {
            if (taken != null) taken.addTo(match.selected, (int) match.required);
            match.missing = 0;
            return;
        }
        if (match.partial == null) return;
        Ordering<BigItemStack> byStock = Ordering.from(Comparator.comparingInt(this::remaining));
        int limit = mode == Mode.SPLIT ? VirtualGaugeBehaviour.MAX_INGREDIENTS : match.partial.size();
        if (mode == Mode.SPLIT) match.split = new ArrayList<>();
        for (BigItemStack entry : byStock.greatestOf(match.partial, limit)) {
            int take = (int) Math.min(remaining(entry), match.missing);
            if (take <= 0) continue;
            if (mode == Mode.SPLIT) match.split.add(new Portion(entry, take));
            if (taken != null) taken.addTo(entry, take);
            match.missing -= take;
            if (match.missing == 0) break;
        }
    }
}
