package io.github.nbcss.createfactorycontroller.content.production;

import io.github.nbcss.createfactorycontroller.content.compat.DeployerCompat;
import io.github.nbcss.createfactorycontroller.content.compat.ResourceKeys;
import io.github.nbcss.createfactorycontroller.content.logistics.OrderLinks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A single Stock-Keeper order that contained at least one Production Blueprint: a shared {@link #orderId} (also
 * carried by the instant in-stock package and every promise package, so a Re-Packager can merge them) plus one
 * {@link Task} per ordered blueprint type. Completes — and is removed by the manager — once every task is
 * terminal (no longer active).
 */
public record ProductionOrder(int orderId,
                              UUID network,
                              String address,
                              long createdGameTime,
                              Set<UUID> subscribers,   // players to toast on complete / gauge-invalid (may be empty)
                              List<Task> tasks,
                              OrderLinks links) {

    /**
     * True once every task has been {@link Task.State#SENT}. An {@link Task.State#INVALID_PATTERN} task does NOT
     * complete the order — it keeps the order open (so the player sees the problem) until manual removal.
     */
    public boolean isComplete() {
        for (Task r : tasks)
            if (r.state != Task.State.SENT) return false;
        return true;
    }

    /** True when no other unsent task still ships under the shared order id. */
    public boolean isLastLink(Task task) {
        for (Task t : tasks)
            if (t != task && t.isActive() && ResourceKeys.backendOf(t.item).joinsOrder(t.item)) return false;
        return true;
    }

    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("OrderId", orderId);
        tag.putUUID("Network", network);
        tag.putString("Address", address);
        tag.putLong("CreatedGameTime", createdGameTime);
        ListTag subs = new ListTag();
        for (UUID u : subscribers) subs.add(net.minecraft.nbt.NbtUtils.createUUID(u));
        tag.put("Subscribers", subs);
        ListTag list = new ListTag();
        for (Task r : tasks) list.add(r.save(registries));
        tag.put("Tasks", list);
        tag.putLongArray("UsedLinks", links.used());
        tag.putBoolean("FinalLinkSent", links.finalSent());
        return tag;
    }

    public static ProductionOrder load(CompoundTag tag, HolderLookup.Provider registries) {
        List<Task> tasks = new ArrayList<>();
        ListTag list = tag.getList("Tasks", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++)
            tasks.add(Task.load(list.getCompound(i), registries));
        Set<UUID> subscribers = new LinkedHashSet<>();   // empty on old saves / unsubscribed orders
        ListTag subs = tag.getList("Subscribers", Tag.TAG_INT_ARRAY);
        for (int i = 0; i < subs.size(); i++) subscribers.add(net.minecraft.nbt.NbtUtils.loadUUID(subs.get(i)));
        return new ProductionOrder(tag.getInt("OrderId"), tag.getUUID("Network"), tag.getString("Address"),
            tag.getLong("CreatedGameTime"), subscribers, tasks, loadLinks(tag, list, tasks));
    }

    /** Older saves fixed each task's link when the order was placed; a sent task has used its link. */
    private static OrderLinks loadLinks(CompoundTag tag, ListTag taskTags, List<Task> tasks) {
        if (tag.contains("UsedLinks"))
            return new OrderLinks(BitSet.valueOf(tag.getLongArray("UsedLinks")), tag.getBoolean("FinalLinkSent"));
        BitSet used = new BitSet();
        boolean finalSent = false;
        for (int i = 0; i < tasks.size(); i++) {
            if (tasks.get(i).isActive()) continue;
            used.set(taskTags.getCompound(i).getInt("LinkIndex"));
            finalSent |= taskTags.getCompound(i).getBoolean("FinalLink");
        }
        return new OrderLinks(used, finalSent);
    }

    public static class Task {

        public enum State {
            WAITING("createfactorycontroller.gui.production_status_waiting", ChatFormatting.WHITE),
            PROCESSING("createfactorycontroller.gui.production_status_processing", ChatFormatting.YELLOW),
            INVALID_PATTERN("createfactorycontroller.gui.production_status_invalid_pattern", ChatFormatting.RED),
            SENT("createfactorycontroller.gui.production_status_sent", ChatFormatting.GREEN);
            private final String translationKey;
            private final ChatFormatting format;
            State(String translationKey, ChatFormatting format){
                this.translationKey = translationKey;
                this.format = format;
            }
            public boolean isActive() {
                return this != SENT;
            }
            public Component getComponent() {
                return Component.translatable(translationKey).withStyle(format);
            }
        }

        /** Target gauge — a stable, position-independent reference. {@code network} is always set; {@code patternId}
         *  is null for an in-stock "real item" task. */
        public final UUID network;
        @Nullable public final UUID patternId;

        public final ItemStack item;           // the produced item this task ships (the gauge's filter)
        public final int amount;               // how much to ship (item count, or mB for a fluid)
        public final String address;

        // Shared-order bookkeeping: all packages of one keeper order carry the same orderId.
        public final int orderId;

        public State state = State.PROCESSING;
        public int timer = 0;                  // dispatch throttle, like the gauge's request timer

        public Task(UUID network, @Nullable UUID patternId, ItemStack item, int amount, String address,
                    int orderId) {
            this.network = network;
            this.patternId = patternId;
            this.item = item.copyWithCount(1);
            this.amount = amount;
            this.address = address;
            this.orderId = orderId;
        }

        /** An already-in-stock real item bundled into the order: no gauge, shipped instantly, recorded as SENT so
         *  it shows in the order entry. */
        public static Task completed(UUID network, ItemStack item, int amount, String address,
                                     int orderId) {
            Task t = new Task(network, null, item, amount, address, orderId);
            t.state = State.SENT;
            return t;
        }

        /** Active tasks still ship and contribute external demand (see {@link State#isActive()}). */
        public boolean isActive() {
            return state.isActive();
        }

        public CompoundTag save(HolderLookup.Provider registries) {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Network", network);
            if (patternId != null) tag.putUUID("Pattern", patternId);
            tag.put("Item", item.saveOptional(registries));
            tag.putInt("Amount", amount);
            tag.putString("Address", address);
            tag.putInt("OrderId", orderId);
            tag.putString("State", state.name());
            tag.putInt("Timer", timer);
            return tag;
        }

        public static Task load(CompoundTag tag, HolderLookup.Provider registries) {
            Task r = new Task(
                tag.getUUID("Network"), tag.hasUUID("Pattern") ? tag.getUUID("Pattern") : null,
                DeployerCompat.upgradeKey(ItemStack.parseOptional(registries, tag.getCompound("Item"))),
                tag.getInt("Amount"), tag.getString("Address"),
                tag.getInt("OrderId"));
            try {
                r.state = State.valueOf(tag.getString("State"));
            } catch (IllegalArgumentException e) {
                r.state = State.PROCESSING;
            }
            r.timer = tag.getInt("Timer");
            return r;
        }
    }
}
