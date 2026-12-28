package io.github.nbcss.createfactorycontroller.content.component;

import io.github.nbcss.createfactorycontroller.api.SchematicImporter;
import io.github.nbcss.createfactorycontroller.content.block.ComponentHolder;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.component.connection.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * A component that can be placed in the controller's virtual panel.
 * Experimental for addons (see {@code RegisterControllerResourcesEvent#registerComponentType}): no compatibility
 * promise.
 */
@ApiStatus.Experimental
public interface VirtualComponentBehaviour {
    enum NbtProfile {
        SERVER(true, true, true),
        // CLIENT(true, false), //looks like we no longer need CLIENT profile after rework sync packet
        /** Copies (blueprints, move preview): never carries {@link #containedItems()}, or the copy duplicates them. */
        EXPORT(false, false, false),
        /** The board moving into a preserved controller item: EXPORT plus {@link #containedItems()}. */
        PRESERVE(false, false, true);

        private final boolean runtime;
        private final boolean serverOnly;
        private final boolean contents;

        NbtProfile(boolean runtime, boolean serverOnly, boolean contents) {
            this.runtime = runtime;
            this.serverOnly = serverOnly;
            this.contents = contents;
        }

        public boolean includesRuntime() { return runtime; }
        public boolean includesServerOnly() { return serverOnly; }
        /** Read only by components that hold real items. */
        public boolean includesContents() { return contents; }
    }

    interface Type extends Comparable<Type> {
        String id();
        List<ResourceLocation> items();
        int color();
        boolean isRequireNetwork();
        /** Arrangement key (e.g. the Component Supply catalog), by plain string comparison; ties fall back to {@link #id()}. */
        default String order() {
            return "zzz_" + id();
        }
        VirtualComponentBehaviour create(FactoryControllerBlockEntity controller,
                                          VirtualComponentPosition pos,
                                          Item item,
                                          UUID networkId);
        VirtualComponentBehaviour fromNBT(FactoryControllerBlockEntity controller,
                                          CompoundTag tag,
                                          HolderLookup.Provider registries);
        /** Reconstructs a client-side component (controller null) from {@link #writeClient}. */
        VirtualComponentBehaviour fromClient(RegistryFriendlyByteBuf buf);
        /** Whether {@code stack} carries data {@link VirtualComponentBehaviour#onAddedByItem} reads. */
        default boolean isPreconfigured(ItemStack stack) { return false; }
        /** Turns world factory panels into this component on schematic import; null for none. */
        @Nullable default SchematicImporter schematicImporter() { return null; }

        @Override
        default int compareTo(Type o) { return order().compareTo(o.order()); }
    }

    /** The registry id of this component's kind ({@code "GAUGE"}, {@code "FLUID_GAUGE"}, …). */
    String typeId();

    /** Writes everything the client needs to render this component, binary (no NBT keys). Body is ordered
     *  config-then-runtime: it MUST end with exactly the {@link #writeClientState} bytes (implementations call it
     *  as their last write), and {@code Type.fromClient} must end by reading them via {@link #readClientState}.
     *  Read by {@code Type.fromClient}. */
    void writeClient(RegistryFriendlyByteBuf buf);

    /**
     * Writes only the runtime ("hot") fields — the tail of {@link #writeClient}. These are the fields the server
     * mutates during normal operation (counts, satisfied/powered flags, request stamps) and syncs via a cheap
     * per-component STATE delta, as opposed to config fields, which only change on player edits and sync as a
     * FULL body.
     *
     * <p><b>Adding a field:</b> a new runtime field goes in this write/read pair only — it then automatically
     * rides both the full snapshot and the STATE delta. A new config field goes in the {@code writeClient} body /
     * {@code Type.fromClient} instead (its edit path must mark {@code syncComponentFull}).</p>
     */
    void writeClientState(RegistryFriendlyByteBuf buf);

    /** Reads {@link #writeClientState} into this (client-side) instance, mutating it in place — the STATE delta
     *  apply. The menu's widgets wrap behaviour instances, so they observe the new values without a rebuild. */
    void readClientState(RegistryFriendlyByteBuf buf);

    // ── Identity & placement ────────────────────────────────────────────────

    /** Where this component sits on the board. */
    VirtualComponentPosition position();

    /** Repositions this component on the board. The controller re-keys the component map and the
     *  connection graph around it (see {@code FactoryControllerBlockEntity#moveComponent}). */
    void setPosition(VirtualComponentPosition pos);

    /** Item id this component renders as / refunds to. */
    default ResourceLocation getItemId(){
        return BuiltInRegistries.ITEM.getKey(getItem());
    }

    /** Item this component renders as / refunds to. */
    Item getItem();

    /**
     * GUI-sprite folder for this component's body. The canvas widget renders {@code {folder}/back}
     * first and {@code {folder}/front} last (16×16 sprites stretched to the cell), sandwiching any
     * content between them. Custom gauges return their own folder to supply their own look.
     */
    ResourceLocation getTexture();

    int getColor();

    /** The default name; {@link #displayName()} is the one to show. */
    default Component getName() {
        return new ItemStack(getItem()).getHoverName();
    }

    /** The player-given name, or empty. */
    default String getCustomName() { return ""; }

    default void setCustomName(String name) {}

    default boolean canRename() { return false; }

    /** The custom name in italics, else {@link #getName()}. */
    default Component displayName() {
        return getCustomName().isEmpty() ? getName()
                : Component.literal(getCustomName()).withStyle(ChatFormatting.ITALIC);
    }

    /** The name shown for this component on hover: {@link #displayName()} */
    default Component getHoverName() {
        return displayName();
    }

    /** Items the board search matches against (names, mod, tags, id), besides the component name. */
    default List<ItemStack> searchItems() {
        return List.of();
    }

    /** Extra info lines describing this component's current config (a link's or tube's mode, a requester's address).
     *  The client widget's {@code infoRows} shows them under the component name, along with any image rows. Empty by
     *  default. */
    default List<Component> infoTooltip() {
        return List.of();
    }

    // ── Lifecycle ───────────────────────────────────────────────────────────

    /** Called on every component at the very start of the controller tick, <b>before</b> any connection settle.
     *  Sequential components (logic tubes) commit their previously-computed output here, which — because it runs ahead
     *  of this tick's settles — gives a deterministic one-tick delay; combinational components do nothing. */
    default void preTick() {}

    /** Server tick. No-op on the client snapshot. */
    void tick();

    /** Server tick every 20t, for upkeep too coarse to run every tick. Iteration order is unspecified. */
    default void lazyTick() {}

    /** Reads data carried by the item stack placed by hand as this component, before {@link #onAdded}. */
    default void onAddedByItem(ItemStack stack) {}

    /** The component is added to the controller. */
    default void onAdded() {}

    /** The component was permanently removed from the controller。 */
    default void onRemoved() {}

    /** Real items this component holds (never ghosts). The controller refunds them when the component is removed or
     *  the board is dropped as items; a component never spawns or hands out items itself. */
    default List<ItemStack> containedItems() {
        return List.of();
    }

    /** The controller block entity unloaded (chunk unload / block break). */
    default void onUnload() {}

    /** The logistics network this component is bound to, or {@code null} if it has none. */
    @Nullable
    default UUID networkId() {
        return null;
    }

    /** Updates component-owned position references after one or more board components move. {@code remap} returns
     *  {@code null} for a referenced component that is not carried along. */
    default void onComponentsRelocated(UnaryOperator<VirtualComponentPosition> remap) {}

    // ── Connection graph (shared by all component kinds) ─────────────────────

    /** Incoming connections (this component as sink), across every source and type. */
    Collection<Connection> incomingConnections();

    /** Incoming connections, filtered by given type. */
    default Collection<Connection> incomingConnections(Connection.Type type) {
        return incomingConnections().stream().filter(c -> c.type == type).toList();
    }

    /** The single incoming wire from {@code source} of {@code type} (this component as sink), or {@code null}. */
    @Nullable
    Connection incomingConnection(VirtualComponentPosition source, Connection.Type type);

    /** Outgoing connections (this component as source). Symmetric to {@link #incomingConnections()}. */
    Collection<Connection> outgoingConnections();

    /** Outgoing connections, filtered by given type. */
    default Collection<Connection> outgoingConnections(Connection.Type type) {
        return outgoingConnections().stream().filter(c -> c.type == type).toList();
    }

    /** The single outgoing wire to {@code sink} of {@code type} (this component as source), or {@code null}. */
    @Nullable
    Connection outgoingConnection(VirtualComponentPosition sink, Connection.Type type);

    /** Reconciles component-owned assignments after an edge is added or removed. Returns whether a full component sync
     *  is required. */
    default boolean onConnectionSetChanged(Connection.Type type) {
        return false;
    }

    /** The connection {@link ConnectionCapability types} this component participates in (its static capabilities). Read by
     *  {@link ConnectionResolver} to decide whether a wire is possible — no {@code instanceof} pair matrix. */
    List<ConnectionCapability> ports();

    /** Receives the subtype if this component declares it in any role, otherwise its parent. */
    ValidationResult validateAsSource(Connection.Type type, VirtualComponentBehaviour sink);

    /** Validates this component acting as the SINK of a {@code type} wire from {@code source}. (E.g. a gauge sink
     *  caps its ingredient slots; a link rejects a link partner.) */
    ValidationResult validateAsSink(Connection.Type type, VirtualComponentBehaviour source);

    /** For component to look up other components. */
    void setHolder(ComponentHolder holder);

    /** Injects the central {@link ConnectionGraph} this component is a view into (client snapshot — the server uses the
     *  controller's graph). */
    void setGraph(ConnectionGraph graph);

    /** Removes this component from the graph entirely (called before removal). */
    void disconnectAll();

    // ── Signal propagation ──────

    /** Pure output for this type. Returning null for a subtype inherits its parent's value. */
    ConnectionValue outputValue(Connection.Type type);

    /** Write my {@link #outputValue} to outgoing edges of this type and its subtypes and, for each edge whose value actually
     *  changed, flag its sink dirty on the controller (folded once at the next {@code settleConnections} drain — see
     *  the coalescing note on {@code FactoryControllerBlockEntity#settleConnections}). A source calls this when its
     *  output may have changed (and on connect). The single, generic implementation lives in
     *  {@code AbstractVirtualComponent}. */
    void publish(Connection.Type type);

    /** Re-fold my incoming wires of {@code type} and apply the result (a gauge refreshes its request gate; a SEND link
     *  its network transmit). Called once per dirty sink by the settle pass, and directly on load/sync reconcile. */
    void onInputChanged(Connection.Type type);

    List<Connection> connectionsToCycle();

    void cycleArrowMode();

    void cycleOperationMode();

    // ── Persistence ─────────────────────────────────────────────────────────

    CompoundTag toNBT(HolderLookup.Provider registries, NbtProfile profile);
}
