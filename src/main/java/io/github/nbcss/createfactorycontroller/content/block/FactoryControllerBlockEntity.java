package io.github.nbcss.createfactorycontroller.content.block;

import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBlockItem;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.component.arithmetic.ArithmeticTubeBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.gauge.LogicalTubeBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.gauge.RecipeSlot;
import io.github.nbcss.createfactorycontroller.content.component.gauge.VirtualGaugeBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.redstone.ManualRedstoneSourceBehaviour;
import io.github.nbcss.createfactorycontroller.registry.CFCBlockEntityTypes;
import io.github.nbcss.createfactorycontroller.ServerConfig;
import io.github.nbcss.createfactorycontroller.api.ResourceType;
import io.github.nbcss.createfactorycontroller.api.ThresholdUnit;
import io.github.nbcss.createfactorycontroller.content.*;
import io.github.nbcss.createfactorycontroller.content.blueprint.BlueprintStorage;
import io.github.nbcss.createfactorycontroller.content.blueprint.SchematicImport;
import io.github.nbcss.createfactorycontroller.content.component.*;
import io.github.nbcss.createfactorycontroller.content.component.arithmetic.ArithmeticOperator;
import io.github.nbcss.createfactorycontroller.content.component.arithmetic.BuiltinOperator;
import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionGraph;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionKey;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionResolver;
import io.github.nbcss.createfactorycontroller.content.component.connection.LogisticsConnection;
import io.github.nbcss.createfactorycontroller.api.LogisticsSource;
import io.github.nbcss.createfactorycontroller.content.gui.screen.ConnectionPathResolver;
import io.github.nbcss.createfactorycontroller.content.helper.ControllerAccessor;
import io.github.nbcss.createfactorycontroller.content.helper.ControllerDataFixer;
import io.github.nbcss.createfactorycontroller.content.helper.GaugeMigration;
import io.github.nbcss.createfactorycontroller.content.sound.BoardSound;
import io.github.nbcss.createfactorycontroller.content.sound.ControllerSounds;
import io.github.nbcss.createfactorycontroller.content.supply.AdjacentContainerSource;
import io.github.nbcss.createfactorycontroller.content.supply.ComponentItemTier;
import io.github.nbcss.createfactorycontroller.content.supply.PlayerInventorySource;
import io.github.nbcss.createfactorycontroller.content.supply.ComponentSupplyCatalog;
import io.github.nbcss.createfactorycontroller.content.supply.ComponentSupplyEntry;
import io.github.nbcss.createfactorycontroller.content.supply.ComponentSupplyStock;
import io.github.nbcss.createfactorycontroller.content.supply.SpendableSlot;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import io.github.nbcss.createfactorycontroller.content.production.OrderableGaugeRegistry;
import io.github.nbcss.createfactorycontroller.content.production.PassiveDemandSolver;
import io.github.nbcss.createfactorycontroller.content.production.ProductionOrderManager;
import io.github.nbcss.createfactorycontroller.content.packet.SyncPanelDeltaPacket;
import io.github.nbcss.createfactorycontroller.content.packet.SyncPanelStatePacket;
import net.createmod.catnip.animation.LerpedFloat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import io.github.nbcss.createfactorycontroller.content.network.NetworkSettings;
import io.github.nbcss.createfactorycontroller.content.network.NetworkSettingsStore;
import io.github.nbcss.createfactorycontroller.content.network.MissingLinkStatus;
import io.github.nbcss.createfactorycontroller.content.compat.higherlogisticspatch.HigherLogisticsPatchCompat;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

public class FactoryControllerBlockEntity extends SmartBlockEntity implements MenuProvider, ComponentHolder {

    /** Cap on components a single controller may hold — bounds the BE/item NBT and sync size.
     *  Configurable via {@link ServerConfig#maxComponents()} (default 256, max 1024). */
    public static int maxComponents() {
        return ServerConfig.maxComponents();
    }
    /** Max characters of a gauge's or requester's packager address (clamped server-side, authoritative). */
    public static final int MAX_ADDRESS_LENGTH = 100;
    /** Max characters of the controller's custom display name (clamped server-side, authoritative). */
    public static final int MAX_NAME_LENGTH = 25;
    public static final int BOARD_LIMIT = 64;

    public static final int DATA_VERSION = 2;
    /** Version of the data most recently {@link #read}; {@code 0} = pre-versioning. For future migration logic. */

    /** Whether the given position lies on the finite ±{@link #BOARD_LIMIT}-cell board. */
    public static boolean isOutBoard(VirtualComponentPosition pos) {
        return Math.abs(pos.x()) > BOARD_LIMIT || Math.abs(pos.y()) > BOARD_LIMIT;
    }

    public final Map<VirtualComponentPosition, VirtualComponentBehaviour> components = new LinkedHashMap<>();
    /** Controller-level store of every connection on the board; components are live views into it (Phase 2). */
    private final ConnectionGraph connectionGraph = new ConnectionGraph();
    public ConnectionGraph connectionGraph() { return connectionGraph; }

    /** Sinks whose incoming signal value changed since the last drain (per connection type); folded once each by
     *  {@link #settleConnections}. Server-only — the client folds directly on sync. */
    private final Set<DirtySink> dirtySinks = new LinkedHashSet<>();
    private record DirtySink(VirtualComponentPosition pos, Connection.Type type) {}

    /** Flags {@code pos}'s sink-side state stale for {@code type}; it is re-folded at the next {@link #settleConnections}. */
    public void markSinkDirty(VirtualComponentPosition pos, Connection.Type type) {
        dirtySinks.add(new DirtySink(pos, type));
    }

    /**
     * Folds every sink flagged since the last drain, exactly once each. This coalesces a sink fed by several sources
     * that all changed in the same tick into a single fold.
     */
    public void settleConnections() {
        int guard = components.size() + 1;
        while (!dirtySinks.isEmpty() && guard-- > 0) {
            List<DirtySink> batch = new ArrayList<>(dirtySinks);
            dirtySinks.clear();
            for (DirtySink d : batch) {
                VirtualComponentBehaviour c = components.get(d.pos());
                if (c != null) c.onInputChanged(d.type());
            }
        }
    }
    public final Set<UUID> networks = new LinkedHashSet<>();

    private static final int COMPONENT_SUPPLY_STOCK_INTERVAL = 20;
    /** Server only: item handlers on the four horizontal sides, created lazily. */
    @Nullable private List<BlockCapabilityCache<IItemHandler, @Nullable Direction>> containerCaches;
    private ComponentSupplyStock componentSupplyStock = ComponentSupplyStock.EMPTY;
    private long componentSupplyStockTime;
    private boolean componentSupplyStockDirty = true;

    /** Links missing from the cached stock summaries, ordered like {@link #networks}. */
    private List<MissingLinkStatus> missingLinkStatuses = List.of();
    /** Per network: missing links, or {@code null} when the summary coverage is unknown. */
    private final Map<UUID, List<GlobalPos>> networkMissingLinks = new HashMap<>();
    private boolean gaugeWaitingDirty = true;

    public List<MissingLinkStatus> missingLinkStatuses() {
        return missingLinkStatuses;
    }

    /** Player-assigned display name; blank means use the default translated block name. */
    public String customName = "";
    /** Whether Component Supply may draw on and refund to adjacent containers; off by default. */
    private boolean useAdjacentContainers;

    // ── Menu sync bookkeeping ──────────────────────────────────────────────
    // Mutation paths mark what changed

    /** What changed since the last flush; cleared by {@link #syncMenuToPlayers}. */
    private final PanelDeltaTracker deltaTracker = new PanelDeltaTracker();
    /** Random per-BE-load token stamped on every menu-sync payload. A client holding state from a previous
     *  BE instance (reload/restart) can never match it, so it detects the swap and requests a full resync. */
    private final int syncEpoch = java.util.concurrent.ThreadLocalRandom.current().nextInt();
    /** Bumps once per flush that sends anything; a delta carries {@code (base = rev, new = rev + 1)} so the
     *  client detects a gap and requests a resync. */
    private int syncRevision = 0;

    public int syncEpoch() { return syncEpoch; }
    public int syncRevision() { return syncRevision; }

    /** Component runtime tail changed (counts/flags — {@code writeClientState}). The cheap, per-tick mark. */
    public void syncComponentState(VirtualComponentPosition pos) { deltaTracker.componentState(pos); }
    /** Component config changed, or the component is new/replaced — ship its whole body. */
    public void syncComponentFull(VirtualComponentPosition pos) { deltaTracker.componentFull(pos); }
    public void syncComponentRemoved(VirtualComponentPosition pos) { deltaTracker.componentRemoved(pos); }
    /** Wire changed (value/success/amount/bend) or is new — edges are small, always shipped whole. */
    public void syncConnection(ConnectionKey key) { deltaTracker.connection(key); }
    public void syncConnectionRemoved(ConnectionKey key) { deltaTracker.connectionRemoved(key); }
    /** Controller name / redstone power changed. */
    public void syncHeader() { deltaTracker.header(); }
    /** Known-network list or shared network settings changed. */
    public void syncNetworks() { deltaTracker.networks(); }
    /** Controller-wide unloaded-link diagnostics changed. */
    public void syncMissingLinks() { deltaTracker.missingLinks(); }
    /** Escalate to a full snapshot — for mutations that touch an intricate web of state (relocations, setup
     *  restore) where precise marking isn't worth the bug surface. Always correct, just fat. */
    public void syncEverything() { deltaTracker.everything(); }

    /** Whether the controller block is currently receiving a redstone signal. While powered, every
     *  gauge stops issuing new requests (mirrors Create's factory-panel redstone gate). */
    private boolean redstonePowered = false;

    /** Set whenever an orderable gauge's state may have changed (and once after load); flushed in {@link #tick()}
     *  to promptly heartbeat this controller's entries to {@link OrderableGaugeRegistry} (needs a non-null level,
     *  not guaranteed during {@link #read}). A periodic heartbeat also runs in {@link #lazyTick()} every 20t. */
    private boolean orderableDirty = true;

    /** Used by BlockEntityType.Builder registration (2-arg supplier form). */
    public FactoryControllerBlockEntity(BlockPos pos, BlockState state) {
        super(CFCBlockEntityTypes.FACTORY_CONTROLLER.get(), pos, state);
        setLazyTickRate(20);
    }

    public FactoryControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        setLazyTickRate(20);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void tick() {
        super.tick();
        if (level == null) return;
        if (level.isClientSide()) {
            bulb.tickChaser();
            return;
        }
        lastTickTime = level.getGameTime();
        refreshMissingLinks();

        for (VirtualComponentBehaviour component : components.values())
            component.preTick();
        settleConnections();

        if (ServerConfig.passiveTotalDemand()) {
            PassiveDemandSolver.solve(this);
        } else {
            for (VirtualComponentBehaviour component : components.values())
                if (component instanceof VirtualGaugeBehaviour gauge && gauge.requestMode.isPassive())
                    gauge.computeDemand();
        }

        for (VirtualComponentBehaviour component : components.values())
            component.tick();

        settleConnections();

        // Promptly heartbeat when an orderable gauge's state may have changed (the 20t lazyTick keeps it fresh).
        if (orderableDirty) {
            orderableDirty = false;
            heartbeatOrderableGauges();
        }

        if (!deltaTracker.isEmpty())
            syncMenuToPlayers();
        sounds.flush((ServerLevel) level, getBlockPos(), this::viewers);
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level != null && !level.isClientSide()) {
            updateRedstonePower();
            heartbeatOrderableGauges();
            gaugeWaitingDirty = true;
            for (VirtualComponentBehaviour component : components.values())
                component.lazyTick();
        }
    }

    private void refreshMissingLinks() {
        boolean changed = false;
        for (UUID network : networks) {
            boolean known = networkMissingLinks.containsKey(network);
            List<GlobalPos> missing = HigherLogisticsPatchCompat.missingLinks(network);
            if (!Objects.equals(networkMissingLinks.put(network, missing), missing) || !known) changed = true;
        }
        if (networkMissingLinks.size() != networks.size()) {
            networkMissingLinks.keySet().retainAll(networks);
            changed = true;
        }
        if (!changed && !gaugeWaitingDirty) return;
        gaugeWaitingDirty = false;

        List<MissingLinkStatus> next = new ArrayList<>();
        for (UUID network : networks) {
            List<GlobalPos> missing = networkMissingLinks.get(network);
            if (missing != null && !missing.isEmpty()) next.add(new MissingLinkStatus(network, missing));
        }
        if (!missingLinkStatuses.equals(next)) {
            missingLinkStatuses = List.copyOf(next);
            syncMissingLinks();
        }
        updateGaugeWaiting();
    }

    private void updateGaugeWaiting() {
        boolean gaugeChanged = false;
        for (VirtualComponentBehaviour component : components.values()) {
            if (!(component instanceof VirtualGaugeBehaviour gauge)) continue;
            List<GlobalPos> missing = networkMissingLinks.getOrDefault(gauge.networkId, List.of());
            boolean waiting = !gauge.filter.isEmpty() && (missing == null || !missing.isEmpty());
            if (gauge.waitingForNetwork == waiting) continue;
            gauge.waitingForNetwork = waiting;
            syncComponentState(gauge.position());
            gaugeChanged = true;
        }
        if (gaugeChanged) setChanged();
    }

    /** Called from {@link FactoryControllerBlock#neighborChanged} so redstone edges are picked up at once. */
    public void onNeighborChanged() {
        if (level != null && !level.isClientSide())
            updateRedstonePower();
    }

    /** Gauge edits can change both orderability and waiting state without changing the stock summary. */
    public void markOrderableDirty() {
        orderableDirty = true;
        gaugeWaitingDirty = true;
    }

    /** Heartbeats this controller's orderable gauges (allow-order + configured)
     *  to {@link OrderableGaugeRegistry}, refreshing their freshness so their tasks stay live. */
    private void heartbeatOrderableGauges() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        long now = serverLevel.getServer().overworld().getGameTime();
        List<OrderableGaugeRegistry.Entry> entries = new ArrayList<>();
        for (VirtualComponentBehaviour c : components.values())
            if (c instanceof VirtualGaugeBehaviour g && g.gaugeId != null && isOrderable(g))
                entries.add(new OrderableGaugeRegistry.Entry(g.networkId, g.gaugeId,
                        g.filter.copyWithCount(Math.max(1, g.recipeOutput) * g.effectiveBatch()),
                    gaugeIngredients(g), g.recipeAddress));
        OrderableGaugeRegistry.heartbeat(level.dimension(), getBlockPos(), entries, now);
    }

    private static boolean isOrderable(VirtualGaugeBehaviour g) {
        return g.requestMode.allowsOrder() && !g.filter.isEmpty() && !g.recipeAddress.isBlank();
    }

    private List<ItemStack> gaugeIngredients(VirtualGaugeBehaviour g) {
        // Amounts are per request, so scale the per-craft connection amount by the crafter batch (as tickRequests does).
        int batch = g.effectiveBatch();
        List<ItemStack> ingredients = new ArrayList<>();
        for (Connection c : g.incomingConnections()) {
            if (!(c instanceof LogisticsConnection conn)) continue;
            if (!(components.get(c.from) instanceof LogisticsSource source)) continue;
            ItemStack item = source.logisticsItem();
            if (item.isEmpty()) continue;
            int amount = conn.amount() * batch;
            boolean merged = false;
            for (ItemStack existing : ingredients)
                if (ItemStack.isSameItemSameComponents(existing, item)) {
                    existing.grow(amount);
                    merged = true;
                    break;
                }
            if (!merged) ingredients.add(item.copyWithCount(amount));
        }
        return ingredients;
    }

    private void invalidateGaugeTasks(VirtualGaugeBehaviour g) {
        if (level != null && !level.isClientSide() && g.gaugeId != null)
            ProductionOrderManager.invalidateTasksFor(level, g.networkId, g.gaugeId);
    }

    private void refreshGaugeIdentity(VirtualGaugeBehaviour g, boolean filterIdentityChanged) {
        if (g.filter.isEmpty()) {
            g.setCustomName("");
            invalidateGaugeTasks(g);
            g.gaugeId = null;
            return;
        }
        if (filterIdentityChanged || g.gaugeId == null) {
            invalidateGaugeTasks(g);
            g.gaugeId = java.util.UUID.randomUUID();
        }
    }

    /** Ensures a filtered gauge has a stable server-side id, and invalidates open production tasks when it is no
     *  longer orderable. */
    public void updateGaugeOrderable(VirtualGaugeBehaviour g) {
        if (level == null || level.isClientSide()) return;
        refreshGaugeIdentity(g, false);
        if (!isOrderable(g)) invalidateGaugeTasks(g);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        // Called from setRemoved() on both block break and chunk unload — drop our entries promptly (the
        // registry's TTL is the fallback). On reload, the first tick/lazyTick heartbeats again.
        if (level != null && !level.isClientSide()) {
            OrderableGaugeRegistry.remove(level.dimension(), getBlockPos());
            // Let each component drop transient external registrations (a link leaves Create's frequency network;
            // re-registered lazily on reload's first tick). Components stay in the map for reload.
            for (VirtualComponentBehaviour c : components.values())
                c.onUnload();
        }
    }

    private void updateRedstonePower() {
        assert level != null;
        boolean powered = level.hasNeighborSignal(getBlockPos());
        if (powered == redstonePowered) return;   // no edge → nothing to propagate
        redstonePowered = powered;
        syncHeader();   // push the new powered state to any open GUI
    }

    @Override
    public boolean isRedstonePowered() {
        return redstonePowered;
    }

    // ── Gauge attach ───────────────────────────────────────────────────────

    public void attachComponent(VirtualComponentPosition pos, Player player, @Nullable UUID selectedNetwork) {
        if (!ControllerAccessor.canTransferItems(player)) { ControllerSounds.deny(player); return; }
        ItemStack carried = player.containerMenu.getCarried();
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(carried.getItem());

        if (!ComponentRegistry.contains(itemId)) return;

        if (!canAttachAt(pos)) return;

        UUID networkId = null;
        if (ComponentRegistry.needsNetwork(itemId)) {
            if (LogisticallyLinkedBlockItem.isTuned(carried)) {
                networkId = LogisticallyLinkedBlockItem.networkFromStack(carried);
                if (networkId == null) return;
                if (networks.add(networkId)) syncNetworks();
            } else {
                if (selectedNetwork == null || !networks.contains(selectedNetwork)) {
                    return;
                }
                networkId = selectedNetwork;
            }
        }

        Item item = carried.getItem();
        VirtualComponentBehaviour behaviour = ComponentRegistry.createFromItem(this, pos, item, networkId);
        if (behaviour == null) return;
        behaviour.onAddedByItem(carried);
        if (!player.isCreative())
            carried.shrink(1);
        commitAttach(pos, behaviour, item);
    }

    /** Places a Component Supply item */
    public void attachFromComponentSupply(VirtualComponentPosition pos, ServerPlayer player,
                                      ResourceLocation itemId, @Nullable UUID network) {
        ComponentSupplyEntry entry = ComponentSupplyCatalog.byId(itemId);
        if (entry == null || !canAttachAt(pos)) return;
        UUID networkId = null;
        if (entry.networked()) {
            if (network == null || !networks.contains(network)
                    && !PlayerInventorySource.networks(player.getInventory()).contains(network)
                    && !componentSupplyStock().networks().contains(network)) return;
            networkId = network;
        }

        VirtualComponentBehaviour behaviour = ComponentRegistry.createFromItem(this, pos, entry.item(), networkId);
        if (behaviour == null) return;
        if (!player.isCreative()) {
            ComponentItemTier tier = new ComponentItemTier(networkId, networks);
            ItemStack taken = adjacentContainers().extractOne(entry.item(), tier);
            if (!taken.isEmpty()) {
                adjustComponentSupplyStock(Map.of(entry.item(), -taken.getCount()));
            } else if (ControllerAccessor.canTransferItems(player)) {
                int slot = PlayerInventorySource.bestSlot(player.getInventory(), entry.item(), tier);
                if (slot >= 0) taken = player.getInventory().removeItem(slot, 1);
            }
            if (taken.isEmpty()) {
                ControllerSounds.deny(player);
                return;
            }
        }
        if (networkId != null && networks.add(networkId)) syncNetworks();
        commitAttach(pos, behaviour, entry.item());
    }

    private boolean canAttachAt(VirtualComponentPosition pos) {
        return !components.containsKey(pos) && !isOutBoard(pos) && components.size() < maxComponents();
    }

    private void commitAttach(VirtualComponentPosition pos, VirtualComponentBehaviour behaviour, Item item) {
        components.put(pos, behaviour);
        behaviour.onAdded();
        sounds.playToViewers(BoardSound.place(item));
        markOrderableDirty();
        setChanged();
        syncComponentFull(pos);
    }

    // ── Blueprint placement ────────────────────────────────────────────────

    /**
     * Upper bound on a decompressed controller board
     */
    public static final long MAX_BOARD_NBT_BYTES = 64L * 1024 * 1024;

    /** Reads a gzip-compressed board tag with our board-sized accounter quota ({@link #MAX_BOARD_NBT_BYTES}). */
    private static CompoundTag readCompressedBoard(byte[] compressed) throws IOException {
        return NbtIo.readCompressed(new ByteArrayInputStream(compressed),
                NbtAccounter.create(MAX_BOARD_NBT_BYTES));
    }

    /**
     * Materialises a client-held blueprint at {@code anchor}. {@code assignments} binds each network
     * placeholder (1-based in the file, 0-based here) to a real network. With {@code componentSupply} the adjacent
     * containers supply materials (and bindable networks) before the inventory, which a terminal that may not move
     * items leaves out.
     */
    public void placeBlueprint(byte[] payload, VirtualComponentPosition anchor,
                               List<UUID> assignments, @Nullable BlockPos boxMin, @Nullable BlockPos boxMax,
                               boolean componentSupply, ServerPlayer player) {
        if (level == null || level.isClientSide()) return;
        boolean inventoryUsable = ControllerAccessor.canTransferItems(player);
        AdjacentContainerSource containers = componentSupply ? adjacentContainers() : AdjacentContainerSource.NONE;
        if (!inventoryUsable && containers.isEmpty()) { ControllerSounds.deny(player); return; }

        CompoundTag root;
        try {
            root = readCompressedBoard(payload);
        } catch (IOException | RuntimeException ignored) {
            ControllerSounds.deny(player);
            return;
        }
        if (!root.getString("Format").equals(CreateFactoryController.MODID + ":blueprint")
                || root.getInt("Version") > BlueprintStorage.FORMAT_VERSION) {
            ControllerSounds.deny(player);
            return;
        }

        ListTag componentList = root.getList("Components", Tag.TAG_COMPOUND);
        if (componentList.isEmpty() || components.size() + componentList.size() > maxComponents()) {
            ControllerSounds.deny(player);
            return;
        }
        // Migrate blueprint gauges up front
        for (int i = 0; i < componentList.size(); i++)
            GaugeMigration.migrate(componentList.getCompound(i));

        // One pass per source: these slots supply both the bindable networks and the materials.
        List<SpendableSlot> inventorySlots = inventorySlots(player);
        List<SpendableSlot> containerSlots = containers.isEmpty() ? List.of() : containers.spendableSlots();
        Set<UUID> bindable = new LinkedHashSet<>(networks);
        bindable.addAll(networksOf(inventorySlots));
        bindable.addAll(networksOf(containerSlots));
        if (boxMin != null && boxMax != null)
            bindable.addAll(SchematicImport.selectionNetworks(level, boxMin, boxMax));

        Set<VirtualComponentPosition> targets = new LinkedHashSet<>();
        Set<UUID> newNetworks = new LinkedHashSet<>();
        List<VirtualComponentBehaviour> placed = new ArrayList<>();
        Map<Material, Integer> needed = new LinkedHashMap<>();
        // Networks this placement binds join the controller, so items tuned to them rank as KNOWN.
        Set<UUID> known = new HashSet<>(networks);
        for (int i = 0; i < componentList.size(); i++) {
            CompoundTag component = componentList.getCompound(i);
            ResourceLocation itemId = ResourceLocation.tryParse(component.getString("Item"));
            if (itemId == null || !ComponentRegistry.contains(itemId)) {
                ControllerSounds.deny(player);
                return;
            }
            VirtualComponentPosition target = offsetBy(
                    VirtualComponentPosition.fromNBT(component.getCompound("Pos")), anchor);
            if (isOutBoard(target) || components.containsKey(target) || !targets.add(target)) {
                ControllerSounds.deny(player);
                return;
            }
            UUID network = null;
            if (ComponentRegistry.needsNetwork(itemId)) {
                network = resolveNetwork(component, assignments, bindable);
                if (network == null) {
                    ControllerSounds.deny(player);
                    return;
                }
                known.add(network);
            }
            CompoundTag tag = component.copy();
            tag.put("Pos", target.toNBT());
            if (network != null) tag.putUUID("Network", network);
            VirtualComponentBehaviour behaviour = ComponentRegistry.fromNBT(this, tag, level.registryAccess());
            if (behaviour == null) continue;
            if (!target.equals(behaviour.position()) || behaviour.getItem() != BuiltInRegistries.ITEM.get(itemId)
                    || behaviour.containedItems().stream().anyMatch(stack -> !stack.isEmpty())) {
                ControllerSounds.deny(player);
                return;
            }
            if (network != null && !networks.contains(network)) newNetworks.add(network);
            placed.add(behaviour);
            needed.merge(new Material(behaviour.getItem(), network), 1, Integer::sum);
        }

        if (!player.isCreative()) {
            List<MaterialPool> pools = new ArrayList<>(2);
            if (!containers.isEmpty()) pools.add(new MaterialPool(containerSlots, stack -> {
                ItemStack left = containers.insert(stack, false);
                if (!left.isEmpty()) Block.popResource(level, worldPosition, left);
            }));
            if (inventoryUsable) pools.add(new MaterialPool(inventorySlots,
                    stack -> player.getInventory().placeItemBackInInventory(stack)));
            int[][] allocation = allocateMaterials(pools, needed, known);
            boolean spent = allocation != null && spendMaterials(pools, allocation);
            if (inventoryUsable) player.getInventory().setChanged();
            if (!containers.isEmpty()) {
                // The containers pool is always first. A rollback may land items in other slots, so rescan then.
                if (spent) adjustComponentSupplyStock(spentItems(containerSlots, allocation[0]));
                else invalidateComponentSupplyStock();
            }
            if (!spent) {
                ControllerSounds.deny(player);
                return;
            }
        }

        // ── Commit ──

        Set<VirtualComponentPosition> placedCells = new LinkedHashSet<>();
        UnaryOperator<VirtualComponentPosition> remap = local -> offsetBy(local, anchor);
        for (VirtualComponentBehaviour behaviour : placed) {
            behaviour.onComponentsRelocated(remap);
            components.put(behaviour.position(), behaviour);
            placedCells.add(behaviour.position());
        }

        ListTag connectionList = root.getList("Connections", Tag.TAG_COMPOUND);
        for (int i = 0; i < connectionList.size(); i++) {
            CompoundTag tag = connectionList.getCompound(i).copy();
            VirtualComponentPosition from = offsetBy(
                    VirtualComponentPosition.fromNBT(tag.getCompound("From")), anchor);
            VirtualComponentPosition to = offsetBy(
                    VirtualComponentPosition.fromNBT(tag.getCompound("To")), anchor);
            tag.put("From", from.toNBT());
            tag.put("To", to.toNBT());
            Connection conn = Connection.fromNBT(tag);
            if (conn != null && placedCells.contains(from) && placedCells.contains(to)
                    && ConnectionResolver.canImport(conn.type, components.get(from), components.get(to)))
                connectionGraph.add(conn);
        }

        networks.addAll(newNetworks);

        for (VirtualComponentBehaviour c : placed)
            for (Connection.Type type : Connection.Type.values())
                c.onConnectionSetChanged(type);

        // Re-derive the imported signal state; publishing a root covers its subtypes
        for (VirtualComponentBehaviour c : placed)
            for (Connection.Type type : Connection.Type.values())
                if (type.parent() == null) c.publish(type);
        for (VirtualComponentBehaviour c : placed)
            c.onAdded();
        for (VirtualComponentBehaviour c : placed)
            if (c instanceof VirtualGaugeBehaviour gauge && gauge.requestMode.allowsOrder())
                updateGaugeOrderable(gauge);
        bindConnectionHooks();
        settleConnections();

        if (!newNetworks.isEmpty()) syncNetworks();
        if (!placed.isEmpty()) sounds.playToViewers(BoardSound.place(placed.getFirst().getItem()));
        markOrderableDirty();
        setChanged();
        syncEverything();
    }

    private static VirtualComponentPosition offsetBy(VirtualComponentPosition local,
                                                     VirtualComponentPosition anchor) {
        return new VirtualComponentPosition(anchor.x() + local.x(), anchor.y() + local.y());
    }

    /** The network a blueprint component binds to, or {@code null} when its placeholder has no valid binding. */
    @Nullable
    private static UUID resolveNetwork(CompoundTag component, List<UUID> assignments, Set<UUID> bindable) {
        if (!component.contains("Network", Tag.TAG_INT)) return null;
        int placeholder = component.getInt("Network") - 1;   // placeholders are 1-based in the file
        if (placeholder < 0 || placeholder >= assignments.size()) return null;
        UUID network = assignments.get(placeholder);
        return network != null && bindable.contains(network) ? network : null;
    }

    /** A blueprint component's cost: the item spent and the network it binds ({@code null} when networkless). */
    private record Material(Item item, @Nullable UUID network) {}

    /** Where blueprint materials come from, and how a rolled-back placement gives taken items back. */
    private record MaterialPool(List<SpendableSlot> slots, Consumer<ItemStack> giveBack) {}

    /** The main inventory's component items as spendable slots, in vanilla order. */
    private static List<SpendableSlot> inventorySlots(Player player) {
        List<SpendableSlot> slots = new ArrayList<>();
        for (ItemStack stack : player.getInventory().items)
            if (!stack.isEmpty() && ComponentSupplyCatalog.contains(stack.getItem()) && !ComponentRegistry.isPreconfigured(stack))
                slots.add(new SpendableSlot(stack.copy(), stack.getCount(), stack::split));
        return slots;
    }

    /** Networks carried on tuned component items among {@code slots}. */
    private static Set<UUID> networksOf(List<SpendableSlot> slots) {
        Set<UUID> networks = new LinkedHashSet<>();
        for (SpendableSlot slot : slots) {
            UUID network = ComponentItemTier.tunedNetwork(slot.view());
            if (network != null) networks.add(network);
        }
        return networks;
    }

    /** Per item, minus what {@code taken} spent from {@code slots}. */
    private static Map<Item, Integer> spentItems(List<SpendableSlot> slots, int[] taken) {
        Map<Item, Integer> spent = new HashMap<>();
        for (int i = 0; i < taken.length; i++)
            if (taken[i] > 0) spent.merge(slots.get(i).view().getItem(), -taken[i], Integer::sum);
        return spent;
    }

    /**
     * Plans how many items each slot gives, or {@code null} when the pools fall short. Pools are drained in order
     * (adjacent containers before the inventory); within a pool allocation runs tier by tier across every material,
     * so one component never spends an item that is another's exact match.
     */
    @Nullable
    private static int[][] allocateMaterials(List<MaterialPool> pools, Map<Material, Integer> needed, Set<UUID> known) {
        Map<Material, Integer> remaining = new LinkedHashMap<>(needed);
        int[][] allocation = new int[pools.size()][];
        for (int p = 0; p < pools.size(); p++) {
            List<SpendableSlot> pool = pools.get(p).slots();
            int[] taken = new int[pool.size()];
            allocation[p] = taken;
            for (int rank = ComponentItemTier.EXACT; rank <= ComponentItemTier.FOREIGN; rank++) {
                for (Map.Entry<Material, Integer> entry : remaining.entrySet()) {
                    Material material = entry.getKey();
                    ComponentItemTier tier = new ComponentItemTier(material.network(), known);
                    int want = entry.getValue();
                    for (int i = 0; i < taken.length && want > 0; i++) {
                        SpendableSlot slot = pool.get(i);
                        int left = slot.available() - taken[i];
                        if (left <= 0 || tier.rank(slot.view(), material.item()) != rank) continue;
                        int take = Math.min(want, left);
                        taken[i] += take;
                        want -= take;
                    }
                    entry.setValue(want);
                }
            }
        }
        for (int want : remaining.values())
            if (want > 0) return null;
        return allocation;
    }

    /**
     * Takes the planned items. A handler may hand over less (or something else) than it simulated, so every take is
     * checked; on any mismatch everything already taken goes back and the placement is refused.
     */
    private static boolean spendMaterials(List<MaterialPool> pools, int[][] allocation) {
        List<Map.Entry<MaterialPool, ItemStack>> takenSoFar = new ArrayList<>();
        for (int p = 0; p < pools.size(); p++) {
            MaterialPool pool = pools.get(p);
            for (int i = 0; i < allocation[p].length; i++) {
                int want = allocation[p][i];
                if (want <= 0) continue;
                SpendableSlot slot = pool.slots().get(i);
                ItemStack got = slot.take().apply(want);
                if (!got.isEmpty()) takenSoFar.add(Map.entry(pool, got));
                if (got.getCount() != want || !ItemStack.isSameItemSameComponents(got, slot.view())) {
                    for (Map.Entry<MaterialPool, ItemStack> taken : takenSoFar)
                        taken.getKey().giveBack().accept(taken.getValue());
                    return false;
                }
            }
        }
        return true;
    }

    // ── Component remove ───────────────────────────────────────────────────────

    /**
     * Removes a component and refunds its item and {@linkplain VirtualComponentBehaviour#containedItems() contents}
     * (none in creative). In Component Supply mode the refund goes to the adjacent containers first; a terminal that
     * may not move items allows the removal only when they take it all.
     */
    public void removeComponent(VirtualComponentPosition pos, Player player, boolean componentSupply) {
        VirtualComponentBehaviour existing = components.get(pos);
        if (existing == null) return;
        AdjacentContainerSource containers = componentSupply && !player.isCreative()
                ? adjacentContainers() : AdjacentContainerSource.NONE;
        List<ItemStack> refunds = new ArrayList<>();
        if (!player.isCreative()) {
            refunds.add(new ItemStack(existing.getItem()));
            for (ItemStack item : existing.containedItems())
                if (!item.isEmpty()) refunds.add(item.copy());
        }
        boolean restricted = !ControllerAccessor.canTransferItems(player);
        List<AdjacentContainerSource.Insertion> plan = restricted ? containers.planInsert(refunds) : List.of();
        if (plan == null) {
            ControllerSounds.deny(player);
            return;
        }

        VirtualComponentBehaviour behaviour = components.remove(pos);
        behaviour.onRemoved();
        behaviour.disconnectAll();

        boolean returnedComponent = false;
        if (restricted) {
            for (AdjacentContainerSource.Insertion insert : plan) {
                ItemStack rest = insert.handler().insertItem(insert.slot(), insert.stack(), false);
                if (!rest.isEmpty()) Block.popResource(level, worldPosition, rest);
                else if (insert.stack().is(behaviour.getItem())) returnedComponent = true;
            }
        } else {
            for (ItemStack item : refunds) {
                ItemStack rest = containers.insert(item, false);
                if (rest.isEmpty() && item.is(behaviour.getItem())) returnedComponent = true;
                if (!rest.isEmpty() && !player.getInventory().add(rest))
                    player.drop(rest, false);
            }
        }
        if (!containers.isEmpty()) {
            if (refunds.size() > 1) invalidateComponentSupplyStock();
            else if (returnedComponent) adjustComponentSupplyStock(Map.of(behaviour.getItem(), 1));
        }

        if (pruneEmptyNetworks())   // removing the last gauge on a network auto-forgets that network
            syncNetworks();

        sounds.playToViewers(BoardSound.remove(behaviour.getItem()));
        markOrderableDirty();
        setChanged();
        syncComponentRemoved(pos);
    }

    // ── Component Supply adjacent containers ───────────────────────────────────────

    public AdjacentContainerSource adjacentContainers() {
        if (!useAdjacentContainers || !(level instanceof ServerLevel server)) return AdjacentContainerSource.NONE;
        if (containerCaches == null) {
            containerCaches = new ArrayList<>(4);
            for (Direction dir : Direction.Plane.HORIZONTAL)
                containerCaches.add(BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, server,
                        worldPosition.relative(dir), dir.getOpposite()));
        }
        Set<IItemHandler> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        List<IItemHandler> handlers = new ArrayList<>(4);
        for (BlockCapabilityCache<IItemHandler, @Nullable Direction> cache : containerCaches) {
            if (!server.isLoaded(cache.pos())) continue;   // never load a neighbouring chunk for a count
            IItemHandler handler = cache.getCapability();
            if (handler != null && seen.add(handler)) handlers.add(handler);
        }
        return handlers.isEmpty() ? AdjacentContainerSource.NONE : new AdjacentContainerSource(handlers);
    }

    /** The adjacent-container stock, rescanned at most every {@value #COMPONENT_SUPPLY_STOCK_INTERVAL} ticks. */
    public ComponentSupplyStock componentSupplyStock() {
        if (level == null || level.isClientSide()) return ComponentSupplyStock.EMPTY;
        long now = level.getGameTime();
        if (componentSupplyStockDirty || now - componentSupplyStockTime >= COMPONENT_SUPPLY_STOCK_INTERVAL) {
            componentSupplyStock = adjacentContainers().snapshot();
            componentSupplyStockTime = now;
            componentSupplyStockDirty = false;
        }
        return componentSupplyStock;
    }

    /** Forces the next {@link #componentSupplyStock()} to rescan. */
    public void invalidateComponentSupplyStock() {
        componentSupplyStockDirty = true;
    }

    /**
     * Applies a known take (negative) or refund (positive) to the cached stock so viewers see it on the next tick
     * without a rescan; the regular rescan corrects any drift, such as a network whose last tuned item was taken.
     */
    private void adjustComponentSupplyStock(Map<Item, Integer> deltas) {
        if (deltas.isEmpty() || componentSupplyStockDirty || !componentSupplyStock.present()) return;
        // A fresh map: the menu detects changes by comparing against the stock it last sent.
        Map<Item, Integer> counts = new HashMap<>(componentSupplyStock.counts());
        deltas.forEach((item, delta) -> {
            if (counts.merge(item, delta, Integer::sum) <= 0) counts.remove(item);
        });
        componentSupplyStock = new ComponentSupplyStock(counts, componentSupplyStock.networks(), true);
    }

    public boolean useAdjacentContainers() {
        return useAdjacentContainers;
    }

    public void setUseAdjacentContainers(boolean enabled) {
        if (enabled == useAdjacentContainers) return;
        useAdjacentContainers = enabled;
        invalidateComponentSupplyStock();
        setChanged();
        syncHeader();
    }

    /** Forgets networks this controller no longer uses; true when any was dropped. */
    private boolean pruneEmptyNetworks() {
        return networks.removeIf(net -> !isNetworkInUse(net));
    }

    private boolean isNetworkInUse(UUID network) {
        for (VirtualComponentBehaviour c : components.values())
            if (network.equals(c.networkId()))
                return true;
        return false;
    }

    // ── Component relocate ─────────────────────────────────────────────────────

    public void moveComponent(VirtualComponentPosition from, VirtualComponentPosition to, ServerPlayer player) {
        if (from.equals(to)) return;
        VirtualComponentBehaviour behaviour = components.get(from);
        if (behaviour == null) return;
        if (isOutBoard(to)) return;     // can't relocate off the finite board
        if (components.containsKey(to)) {
            ControllerSounds.deny(player);
            return;
        }

        components.remove(from);
        connectionGraph.rename(from, to);   // re-key every wire touching `from` (both indexes + payload endpoints)
        behaviour.setPosition(to);
        components.put(to, behaviour);
        UnaryOperator<VirtualComponentPosition> remap = p -> p.equals(from) ? to : p;
        for (VirtualComponentBehaviour c : components.values()) c.onComponentsRelocated(remap);

        sounds.playToViewers(BoardSound.MOVE);
        markOrderableDirty();
        setChanged();

        syncEverything();
    }

    /**
     * Batch-relocates {@code sources} by a uniform cell delta {@code (dx, dy)} — the Selection-Mode relocate.
     * <b>Atomic</b>: commits only if EVERY moving component lands on an in-board cell that is either empty or vacated
     * by another moving component; otherwise nothing moves (deny blip). Connection references to any moved cell are
     * remapped through {@code f(p) = moving ? p+delta : p}, so wires survive whether one or both endpoints moved.
     */
    public void moveComponents(List<VirtualComponentPosition> sources, int dx, int dy, ServerPlayer player) {
        if (dx == 0 && dy == 0) return;

        // Live moving set (skip stale positions sent by the client).
        Set<VirtualComponentPosition> moving = new LinkedHashSet<>();
        for (VirtualComponentPosition p : sources)
            if (components.containsKey(p)) moving.add(p);
        if (moving.isEmpty()) return;

        // Validate ALL destinations first (atomic): in-board, and not occupied by a NON-moving component.
        for (VirtualComponentPosition p : moving) {
            VirtualComponentPosition to = new VirtualComponentPosition(p.x() + dx, p.y() + dy);
            if (isOutBoard(to) || (components.containsKey(to) && !moving.contains(to))) {
                ControllerSounds.deny(player);
                return;
            }
        }

        UnaryOperator<VirtualComponentPosition> remap = p ->
            moving.contains(p) ? new VirtualComponentPosition(p.x() + dx, p.y() + dy) : p;

        // Rewire every connection reference (owner/source keys + payload endpoints) in one atomic pass.
        connectionGraph.remap(remap);
        for (VirtualComponentBehaviour c : components.values()) c.onComponentsRelocated(remap);

        // Move the components themselves: re-key the map and update each stored position.
        List<VirtualComponentBehaviour> movers = new ArrayList<>();
        for (VirtualComponentPosition p : moving) movers.add(components.remove(p));
        for (VirtualComponentBehaviour mover : movers) {
            VirtualComponentPosition to = new VirtualComponentPosition(mover.position().x() + dx, mover.position().y() + dy);
            mover.setPosition(to);
            components.put(to, mover);
        }

        sounds.playToViewers(BoardSound.MOVE);
        markOrderableDirty();
        setChanged();
        syncEverything();   // same reasoning as moveComponent
    }

    // ── Configure panel ────────────────────────────────────────────────────

    /** Sets a component's custom name (blank clears it). */
    public void renameComponent(VirtualComponentPosition pos, String name) {
        VirtualComponentBehaviour component = components.get(pos);
        if (component == null || !component.canRename()) return;
        String previous = component.getCustomName();
        component.setCustomName(name);
        if (component.getCustomName().equals(previous)) return;
        setChanged();
        syncComponentFull(pos);
    }

    public void setComponentItem(VirtualComponentPosition pos, ItemStack filter, boolean ignoreData) {
        if (!(components.get(pos) instanceof VirtualGaugeBehaviour gauge)) return;
        if (!gauge.filterResolver().acceptsFilter(filter)) return;
        ResourceType type = ResourceType.of(filter);
        ItemStack oldFilter = gauge.filter.copy();
        // Ignore-data never applies to a fluid/gas filter (the set-item screen hides the toggle there).
        gauge.ignoreData = ignoreData && !type.isBulk();
        // With ignore-data on, store the filter as a "pure" item (a fresh stack with no NBT/components) so
        // its identity is the item type alone — matching the type-only stock/promise/ingredient matching.
        gauge.filter = gauge.ignoreData ? new ItemStack(filter.getItem()) : filter.copy();
        refreshGaugeIdentity(gauge, !ItemStack.isSameItemSameComponents(oldFilter, gauge.filter));
        if (gauge.unit.type() != type)
            gauge.unit = type.defaultUnit();
        if (gauge.requestMode.isPassive())
            gauge.resetPassiveDemand();   // filter/unit changes invalidate the derived target's unit and identity
        updateGaugeOrderable(gauge);   // filter change can make it (in)eligible
        gauge.publishRedstoneOutput();
        settleConnections();   // fold any SEND links this gauge's (in)activation just flagged
        markOrderableDirty();   // filter (the blueprint's display item) changed
        setChanged();
        syncComponentFull(pos);
    }

    /**
     * Applies a recipe-config edit from {@code ConfigureRecipeScreen}. {@code reset} wipes the gauge's
     * whole recipe config (filter, threshold, address, output, promise interval, connections);
     * otherwise the address / output-per-craft / promise interval and per-connection ingredient
     * amounts are updated.
     */
    /** Sets a gauge's request interval (ticks; 0 = clear the override) and restarts its countdown at the new value,
     *  so the recipe screen's scroll/reset takes effect immediately rather than at the next confirm. */
    public void setGaugeRequestInterval(VirtualComponentPosition pos, int customRequestTimer) {
        if (!(components.get(pos) instanceof VirtualGaugeBehaviour gauge)) return;
        gauge.customRequestTimer = customRequestTimer <= 0 ? 0 : Math.clamp(customRequestTimer, 20, 1200);
        gauge.restartRequestTimer();
        setChanged();
        syncComponentFull(pos);
    }

    public void configureRecipe(VirtualComponentPosition pos, String address, int recipeOutput, int craftBatch,
                                int maxRequestMultiplier, int customRequestTimer,
                                int craftDimension, int promiseInterval, int promiseLimit,
                                boolean promiseLimitByAddress, int count, ThresholdUnit mode,
                                RequestMode requestMode, GaugeWorkMode workMode,
                                Map<VirtualComponentPosition, Integer> inputAmounts,
                                Map<VirtualComponentPosition, Boolean> inputMultiplierExclusions,
                                List<ItemStack> craftingArrangement, List<RecipeSlot> recipeSlots,
                                boolean clearPromises, boolean reset) {
        if (!(components.get(pos) instanceof VirtualGaugeBehaviour gauge)) return;

        if (reset) {
            gauge.filter = ItemStack.EMPTY;
            gauge.count = 0;
            gauge.resetPassiveDemand();
            gauge.unit = ResourceType.ITEM.fineUnit();
            gauge.requestMode = RequestMode.NORMAL;
            gauge.recipeAddress = "";
            gauge.recipeOutput = 1;
            gauge.craftBatch = 1;
            gauge.maxRequestMultiplier = 1;
            gauge.customRequestTimer = 0;
            gauge.craftDimension = 0;
            gauge.promiseClearingInterval = -1;
            gauge.promiseLimit = 0;
            gauge.promiseLimitByAddress = false;
            gauge.activeCraftingArrangement = new ArrayList<>();
            gauge.recipeSlots = new ArrayList<>();
            gauge.mode = GaugeWorkMode.REGULAR;
            gauge.disconnectAll();   // marks its wires' removals for the sync
            refreshGaugeIdentity(gauge, true);
            updateGaugeOrderable(gauge);   // no longer orderable → abort tasks
            markOrderableDirty();
            setChanged();
            syncComponentFull(pos);
            return;
        }

        if (!gauge.isAddressManaged())
            gauge.recipeAddress = address.length() > MAX_ADDRESS_LENGTH
                ? address.substring(0, MAX_ADDRESS_LENGTH) : address;
        gauge.recipeOutput = Math.max(1, recipeOutput);
        gauge.craftBatch = Math.max(1, craftBatch);
        gauge.customRequestTimer = customRequestTimer <= 0 ? 0 : Math.clamp(customRequestTimer, 20, 1200);
        gauge.craftDimension = Math.max(0, craftDimension);
        gauge.promiseClearingInterval = Math.clamp(promiseInterval, -1, 31);
        gauge.promiseLimit = Math.clamp(promiseLimit, 0, 999);
        gauge.promiseLimitByAddress = promiseLimitByAddress;
        RequestMode previousRequestMode = gauge.requestMode;
        ThresholdUnit previousUnit = gauge.unit;
        gauge.unit = mode;
        gauge.requestMode = requestMode;
        if (!gauge.isNumberManaged())
            gauge.count = Math.clamp(count, 0, mode.getMaxRequestCount());
        if (previousRequestMode.isPassive() != requestMode.isPassive()
                || requestMode.isPassive() && previousUnit != mode)
            gauge.resetPassiveDemand();
        gauge.activeCraftingArrangement = new ArrayList<>(craftingArrangement);
        gauge.mode = workMode;
        gauge.recipeSlots = workMode == GaugeWorkMode.CUSTOM
            ? new ArrayList<>(recipeSlots.subList(0, Math.min(recipeSlots.size(), VirtualGaugeBehaviour.MAX_INGREDIENTS)))
            : new ArrayList<>();
        // Apply per-input amounts only if they keep the ingredient grid within its slot cap. A larger amount can take
        // several grid slots (ceil(amount / stackSize)), so an unchecked edit could overflow the cap the connection
        // create-time check enforces one wire at a time. Reject the whole amount set on overflow (other config stands).
        if (gauge.projectedInputSlots(inputAmounts) <= VirtualGaugeBehaviour.MAX_INGREDIENTS)
            for (Map.Entry<VirtualComponentPosition, Integer> e : inputAmounts.entrySet())
                if (gauge.incomingConnection(e.getKey(), LogisticsConnection.TYPE) instanceof LogisticsConnection conn) {
                    int amount = Math.max(1, e.getValue());
                    if (conn.amount != amount) {
                        conn.amount = amount;
                        syncConnection(ConnectionKey.of(conn));
                    }
                }
        // Exclusions are meaningful only outside mechanical-crafting mode. Iterate every live input so a stale or
        // omitted client entry clears safely instead of retaining hidden state.
        for (Connection c : gauge.incomingConnections(LogisticsConnection.TYPE)) {
            if (!(c instanceof LogisticsConnection conn)) continue;
            boolean excluded = workMode != GaugeWorkMode.CRAFTING
                && inputMultiplierExclusions.getOrDefault(c.from, false);
            if (conn.excludeFromRequestMultiplier != excluded) {
                conn.excludeFromRequestMultiplier = excluded;
                syncConnection(ConnectionKey.of(conn));
            }
        }
        // Clamp last — the structural cap must see the just-applied mode, amounts, output, and batch.
        gauge.maxRequestMultiplier = gauge.clampMultiplierToStructure(maxRequestMultiplier);
        if (clearPromises) gauge.requestClearPromises();
        updateGaugeOrderable(gauge);   // mode/address change can make it (in)eligible
        gauge.publishRedstoneOutput();
        settleConnections();   // fold any SEND links this gauge's (in)activation just flagged
        markOrderableDirty();   // request mode / filter / address may have changed
        setChanged();
        syncComponentFull(pos);
    }

    @Override
    public VirtualComponentBehaviour componentAt(VirtualComponentPosition pos) {
        return components.get(pos);
    }

    // ── Connections ────────────────────────────────────────────────────────

    public void addConnection(String typeName,
                              VirtualComponentPosition sourcePos,
                              VirtualComponentPosition sinkPos,
                              int arrowBendMode,
                              ServerPlayer player) {
        Connection.Type type = Connection.Type.get(typeName);
        VirtualComponentBehaviour source = components.get(sourcePos);
        VirtualComponentBehaviour sink = components.get(sinkPos);
        if (type == null || source == null || sink == null) {
            ControllerSounds.deny(player);
            return;
        }
        boolean loop = sourcePos.equals(sinkPos);
        // The client resolved type/source/sink; the server only validates that exact setup is still legal. A loop
        // (source == sink) uses the loop resolver, which admits a self-edge on a BOTH-role port.
        boolean valid = loop
                ? ConnectionResolver.resolveLoopAs(source, type).ok()
                : ConnectionResolver.validate(type, source, sink).isSuccess();
        if (!valid) {
            ControllerSounds.deny(player);
            return;
        }
        Connection conn = type.create(source, sink);
        // -1 stays auto for both (a loop then auto-picks a clear orientation each render); otherwise a loop stores a
        // concrete 0..7 and a normal wire one of the four bends.
        conn.arrowBendMode = arrowBendMode < 0 ? -1 : (loop ? (arrowBendMode & 7) : (arrowBendMode % 4));
        connectionGraph.add(conn);
        syncConnection(ConnectionKey.of(conn));
        if (sink.onConnectionSetChanged(type)) syncComponentFull(sinkPos);
        source.publish(type);          // write the new edge's value + flag the sink if it changed
        markSinkDirty(sinkPos, type);  // an empty text equals the new edge's default, yet the sink must still apply it
        settleConnections();           // fold the sink once
        sounds.playToViewers(BoardSound.CONNECT);
        setChanged();
    }

    /** Reconciles each sink's reactive state from the edge values after load/sync. Edges are authoritative — they carry
     *  their own value in NBT — and propagation is data-driven (no callbacks to rebind), so we only re-fold every sink.
     *  Sources need no bind action: their edges arrive correct, and a source self-heals them on its next tick if its
     *  output has since changed. (Folds directly, not via the dirty set — this is a one-off reconcile, not a tick.) */
    private void bindConnectionHooks() {
        for (Connection conn : connectionGraph.connections()) {
            VirtualComponentBehaviour sink = components.get(conn.to);
            if (sink != null) sink.onInputChanged(conn.type);
        }
    }

    public void connectionSetChanged(VirtualComponentPosition sinkPos, Connection.Type type) {
        VirtualComponentBehaviour sink = components.get(sinkPos);
        if (sink != null && sink.onConnectionSetChanged(type)) syncComponentFull(sinkPos);
    }

    public void removeConnection(VirtualComponentPosition from, VirtualComponentPosition to, Connection.Type type) {
        Connection conn = connectionGraph.get(from, to, type);
        if (conn == null) return;
        connectionGraph.remove(to, from, type);
        syncConnectionRemoved(new ConnectionKey(from, to, type));
        connectionSetChanged(to, type);
        markSinkDirty(to, conn.type);   // re-fold without the removed edge (the source is unaffected)
        settleConnections();
        setChanged();
    }

    /** Cycles one specific wire's arrow-path mode (include loop connection). */
    public void cycleConnectionArrowMode(VirtualComponentPosition from, VirtualComponentPosition to, Connection.Type type) {
        Connection conn = connectionGraph.get(from, to, type);
        if (conn == null) return;
        if (conn.isLoop())
            conn.arrowBendMode = (loopBendMode(conn) + 2) % 8;   // lock the auto-resolved location
        else
            conn.arrowBendMode = (conn.arrowBendMode + 1) % 4;     // auto (-1) → 0 on the first press
        setChanged();
        syncConnection(ConnectionKey.of(conn));
    }

    /** Flips a loop wire's arrow direction. */
    public void flipLoopDirection(VirtualComponentPosition from, VirtualComponentPosition to, Connection.Type type) {
        Connection conn = connectionGraph.get(from, to, type);
        if (conn == null || !conn.isLoop()) return;
        conn.arrowBendMode = (loopBendMode(conn) & 7) ^ 1;
        setChanged();
        syncConnection(ConnectionKey.of(conn));
    }

    private int loopBendMode(Connection conn) {
        if (conn.arrowBendMode >= 0) return conn.arrowBendMode;
        return ConnectionPathResolver.autoLoopOrientation(conn.from, new HashSet<>(components.keySet()));
    }

    /** Swaps the direction of the wire {@code from → to} (→ {@code to → from}), if the reversed orientation is legal
     *  (rejected for a redstone link, whose role fixes direction) and doesn't collide with an existing {@code to → from}
     *  edge. {@code connectionGraph.reverse} keeps the rendered path shape stable (only the arrow flips). */
    public void reverseConnection(VirtualComponentPosition from, VirtualComponentPosition to, Connection.Type type,
                                  ServerPlayer player) {
        Connection conn = connectionGraph.get(from, to, type);
        if (conn == null) return;
        if (!conn.canReverse(this)) {   // one authority (shared with the UI): kind is reversible + reversed edge is legal
            ControllerSounds.deny(player);
            return;
        }
        connectionGraph.reverse(conn);
        syncConnectionRemoved(new ConnectionKey(from, to, type));   // reversing re-keys the wire
        syncConnection(ConnectionKey.of(conn));
        connectionSetChanged(to, type);
        connectionSetChanged(from, type);
        // Re-evaluate both endpoints in their new roles (publish output + re-fold input), then settle once.
        for (VirtualComponentPosition p : List.of(from, to)) {
            VirtualComponentBehaviour c = components.get(p);
            if (c != null) { c.publish(conn.type); markSinkDirty(p, conn.type); }
        }
        settleConnections();
        setChanged();
    }

    /** Disconnects every NON-logistics wire touching the gauge at {@code gaugePos} (the "link reset" slot): redstone
     *  links and logic tubes, in either direction. Leaves ingredient (logistics) wires intact. Each removal re-folds
     *  the surviving sink. Does not touch the gauge's recipe config. */
    public void disconnectLinks(VirtualComponentPosition gaugePos) {
        if (!(components.get(gaugePos) instanceof VirtualGaugeBehaviour)) return;
        List<Connection> toRemove = new ArrayList<>();
        for (Connection conn : connectionGraph.incomingConnections(gaugePos))
            if (!LogisticsConnection.TYPE.equals(conn.type)) toRemove.add(conn);
        for (Connection conn : connectionGraph.outgoingConnections(gaugePos))
            if (!LogisticsConnection.TYPE.equals(conn.type)) toRemove.add(conn);
        for (Connection conn : toRemove) {
            connectionGraph.remove(conn.to, conn.from, conn.type);
            syncConnectionRemoved(ConnectionKey.of(conn));
            connectionSetChanged(conn.to, conn.type);
            markSinkDirty(conn.to, conn.type);   // the gauge (its gate) or the wire's sink re-folds
        }
        settleConnections();
        setChanged();
    }

    /** Cycles a component's operation mode, if it has one. */
    public void cycleOperationMode(VirtualComponentPosition pos) {
        VirtualComponentBehaviour behaviour = components.get(pos);
        if (behaviour != null) behaviour.cycleOperationMode();
    }

    /** Applies Logical Tube settings (currently the operation {@code mode}). The output follows one tick later (preTick).
     *  {@code setMode} syncs only when it actually changes. */
    public void configureLogicalTube(VirtualComponentPosition pos, String modeName) {
        if (components.get(pos) instanceof LogicalTubeBehaviour tube)
            tube.setMode(LogicalTubeBehaviour.Mode.fromName(modeName));
    }

    /** A player pressed or released a clickable component. */
    public void pressComponent(VirtualComponentPosition pos, ServerPlayer player, boolean pressed) {
        if (!(components.get(pos) instanceof ManualRedstoneSourceBehaviour source)) return;
        if (pressed) source.onPress(player);
        else source.onRelease(player);
    }

    /** Sets an Arithmetic Tube's operator (the operator picker). Ignored if the target operator can't hold the
     *  current inputs — the picker disables those, so this only guards against a desynced request. */
    public void configureArithmeticTube(VirtualComponentPosition pos, String operatorId) {
        if (components.get(pos) instanceof ArithmeticTubeBehaviour tube) {
            ArithmeticOperator op = BuiltinOperator.byName(operatorId);
            if (tube.canSwitchTo(op)) tube.setOperator(op);
        }
    }

    /** Applies an operator-tube input edit from the settings GUI (see {@code ConfigureArithmeticInputPacket}). */
    public void configureArithmeticInput(VirtualComponentPosition pos, int op, boolean primary, int index, double value) {
        if (components.get(pos) instanceof ArithmeticTubeBehaviour tube) tube.configureInput(op, primary, index, value);
    }

    /** Cycles a component's connection arrow-bend mode. */
    public void cycleArrowMode(VirtualComponentPosition pos) {
        VirtualComponentBehaviour behaviour = components.get(pos);
        if (behaviour != null) behaviour.cycleArrowMode();
    }

    // ── Rename ───────────────────────────────────────────────────────────────

    /** Game time of the last server tick; -1 before the first. */
    private long lastTickTime = -1;

    public boolean isTicking() {
        // Slack of 2: the checking player may tick before this level's block entities in the same server tick
        return level != null && lastTickTime >= 0 && level.getGameTime() - lastTickTime <= 2;
    }

    /** Sets the controller's custom name (blank clears it). Clamped to {@link #MAX_NAME_LENGTH}. */
    public void setCustomName(String name) {
        String trimmed = name == null ? "" : name.strip();
        if (trimmed.length() > MAX_NAME_LENGTH) trimmed = trimmed.substring(0, MAX_NAME_LENGTH);
        if (trimmed.equals(customName)) return;
        customName = trimmed;
        setChanged();
        syncHeader();
        // Refresh the world BE copy so a terminal HUD looking at this controller shows the new name.
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(getBlockPos(), state, state, Block.UPDATE_CLIENTS);
        }
    }

    // ── Sounds ──────────────────────────────────────────────────────────────

    private final ControllerSounds sounds = new ControllerSounds();

    public ControllerSounds sounds() { return sounds; }

    // ── Bulb flash ──────────────────────────────────────────────────────────

    private static final int FLASH_BULB_EVENT = 1;

    /** Client only: glow of the block's bulb, fading at the same rate as Create's gauge bulb. */
    public final LerpedFloat bulb = LerpedFloat.linear().startWithValue(0).chase(0, 0.175, LerpedFloat.Chaser.EXP);

    public void flashBulb() {
        if (level != null) level.blockEvent(getBlockPos(), getBlockState().getBlock(), FLASH_BULB_EVENT, 0);
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id != FLASH_BULB_EVENT) return super.triggerEvent(id, param);
        if (level != null && level.isClientSide()) bulb.setValue(1);
        return true;
    }

    // ── Live menu sync ─────────────────────────────────────────────────────

    /** Vanilla BE chunk update (carries no board, see write()) + fall back to a full menu snapshot on the
     *  next flush. Precisely-marked paths call the {@code sync*} methods instead; anything still calling
     *  this stays correct — it just ships the whole board like before the delta protocol. */
    @Override
    public void sendData() {
        super.sendData();
        deltaTracker.everything();
    }

    /** Every player with this controller open, at the block or through a terminal. */
    private List<ServerPlayer> viewers() {
        List<ServerPlayer> viewers = new ArrayList<>();
        for (ServerPlayer player : ((ServerLevel) level).getServer().getPlayerList().getPlayers())
            if (player.containerMenu instanceof FactoryControllerMenu menu
                    && menu.activeControllerPos().equals(getBlockPos())
                    && level.dimension().equals(menu.activeControllerDimension()))
                viewers.add(player);
        return viewers;
    }

    /** Ships this tick's accumulated changes to every player with this controller's menu open: the full
     *  snapshot when escalated (or requested via resync), else one delta. Bumps {@link #syncRevision} only
     *  when something is actually sent. */
    private void syncMenuToPlayers() {
        if (level == null || level.isClientSide()) return;
        List<ServerPlayer> viewers = viewers();
        if (viewers.isEmpty()) {
            deltaTracker.clear();
            return;
        }

        syncRevision++;
        CustomPacketPayload packet = deltaTracker.isEverything() ? buildFullSnapshot() : buildDelta();
        deltaTracker.clear();
        for (ServerPlayer player : viewers)
            PacketDistributor.sendToPlayer(player, packet);
    }

    /** The authoritative whole-board packet — sent on escalation/resync; also what a menu open embeds. */
    private SyncPanelStatePacket buildFullSnapshot() {
        List<VirtualComponentBehaviour> comps = new ArrayList<>(components.values());
        List<Connection> conns = connectionGraph.connections();
        return new SyncPanelStatePacket(getBlockPos(), syncEpoch, syncRevision,
                comps, conns, currentNetworkSettings(), missingLinkStatuses, customName, redstonePowered,
                useAdjacentContainers);
    }

    /** Builds this flush's delta from the tracker marks. Bodies are captured to bytes here, on the server
     *  thread — see {@link io.github.nbcss.createfactorycontroller.content.component.SyncCodecs#capture}. */
    private SyncPanelDeltaPacket buildDelta() {
        var registries = level.registryAccess();

        List<VirtualComponentPosition> removals = new ArrayList<>(deltaTracker.removedComponents());
        List<SyncPanelDeltaPacket.ComponentUpsert> upserts = new ArrayList<>();
        for (Map.Entry<VirtualComponentPosition, PanelDeltaTracker.Level> e : deltaTracker.components().entrySet()) {
            VirtualComponentBehaviour component = components.get(e.getKey());
            if (component == null) {
                removals.add(e.getKey());
                continue;
            }
            boolean full = e.getValue() == PanelDeltaTracker.Level.FULL;
            byte[] body = SyncCodecs.capture(registries, buf -> {
                if (full) {
                    ComponentRegistry.writeComponent(buf, component);
                } else {
                    SyncCodecs.writePos(buf, component.position());
                    component.writeClientState(buf);
                }
            });
            upserts.add(new SyncPanelDeltaPacket.ComponentUpsert(full, body));
        }

        // Same downgrade for wires: a marked edge the graph no longer holds becomes a removal.
        List<ConnectionKey> connRemovals = new ArrayList<>(deltaTracker.removedConnections());
        List<byte[]> connUpserts = new ArrayList<>();
        for (ConnectionKey key : deltaTracker.connections()) {
            Connection conn = key.type() == null ? null : connectionGraph.get(key.from(), key.to(), key.type());
            if (conn == null) connRemovals.add(key);
            else connUpserts.add(SyncCodecs.capture(registries, conn::writeClient));
        }

        List<NetworkSettings> netList = deltaTracker.isNetworksDirty() ? currentNetworkSettings() : null;
        List<MissingLinkStatus> missingLinks = deltaTracker.isMissingLinksDirty() ? missingLinkStatuses : null;
        SyncPanelDeltaPacket.HeaderState header = deltaTracker.isHeaderDirty()
                ? new SyncPanelDeltaPacket.HeaderState(customName, redstonePowered, useAdjacentContainers) : null;

        return new SyncPanelDeltaPacket(getBlockPos(), syncEpoch, syncRevision - 1, syncRevision,
                removals, connRemovals, upserts, connUpserts, netList, missingLinks, header);
    }

    /** The synced network-settings list: one entry per known network, defaults where nothing is stored. */
    private List<NetworkSettings> currentNetworkSettings() {
        NetworkSettingsStore settingsStore = NetworkSettingsStore.get(level);
        List<NetworkSettings> netList = new ArrayList<>(networks.size());
        for (UUID id : networks)
            netList.add(settingsStore != null ? settingsStore.get(id) : NetworkSettings.defaultFor(id));
        return netList;
    }

    /** Re-syncs every open controller that uses {@code network} — called after its shared settings change,
     *  since one edit is visible to every controller on that network. */
    public static void resyncNetworkViewers(net.minecraft.server.MinecraftServer server, UUID network) {
        if (server == null) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers())
            if (player.containerMenu instanceof FactoryControllerMenu menu
                    && ControllerAccessor.getBlockEntity(player, menu.activeControllerPos())
                       instanceof FactoryControllerBlockEntity be
                    && be.networks.contains(network))
                be.syncNetworks();
    }

    // ── MenuProvider ───────────────────────────────────────────────────────

    @Override
    public @NotNull Component getDisplayName() {
        return customName.isBlank()
            ? Component.translatable("block.createfactorycontroller.factory_controller")
            : Component.literal(customName);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int syncId, @NotNull Inventory inventory, @NotNull Player player) {
        return new FactoryControllerMenu(syncId, inventory, this);
    }

    // ── NBT ────────────────────────────────────────────────────────────────

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);

        if (clientPacket) {
            // for controller hover name with terminal item
            if (!customName.isBlank()) tag.putString("CustomName", customName);
            return;
        }

        tag.putInt("Ver", DATA_VERSION);
        if (!customName.isBlank()) tag.putString("CustomName", customName);
        if (useAdjacentContainers) tag.putBoolean("UseAdjacentContainers", true);

        ListTag gaugeList = new ListTag();
        for (VirtualComponentBehaviour b : components.values())
            gaugeList.add(b.toNBT(registries, VirtualComponentBehaviour.NbtProfile.SERVER));
        tag.put("Components", gaugeList);
        tag.put("Connections", connectionGraph.toNBT());   // central edge list (Phase 2)

        ListTag networkList = new ListTag();
        for (UUID id : networks) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", id);
            networkList.add(entry);
        }
        tag.put("Networks", networkList);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        clearCopiedSetupComponent();
        tag = ControllerDataFixer.fixControllerBE(tag);

        customName = tag.getString("CustomName");   // "" when absent
        useAdjacentContainers = tag.getBoolean("UseAdjacentContainers");

        components.clear();
        ListTag componentList = tag.getList("Components", Tag.TAG_COMPOUND);
        for (int i = 0; i < componentList.size(); i++) {
            VirtualComponentBehaviour b = ComponentRegistry.fromNBT(this, componentList.getCompound(i), registries);
            if (b != null) components.put(b.position(), b);
        }
        readConnections(tag);

        networks.clear();
        ListTag networkList = tag.getList("Networks", Tag.TAG_COMPOUND);
        for (int i = 0; i < networkList.size(); i++) {
            UUID id = networkList.getCompound(i).getUUID("Id");
            networks.add(id);
        }

        markOrderableDirty();   // republish to the registry on the next server tick (level is set by then)
    }

    /**
     * Older placed controllers could keep the item-only setup payload in the block entity's component map.
     * Drop it on load so future saves/drops don't duplicate the controller setup data.
     */
    private void clearCopiedSetupComponent() {
        if (components().has(CreateFactoryController.CONTROLLER_SETUP.get()))
            setComponents(components().filter(type -> !type.equals(CreateFactoryController.CONTROLLER_SETUP.get())));
    }

    /** Loads the central connection graph from {@code tag}'s {@code "Connections"} edge list (old saves are upgraded to
     *  that format by {@link ControllerDataFixer} before read). Call after components load. */
    private void readConnections(CompoundTag tag) {
        connectionGraph.clear();
        ListTag connections = tag.getList("Connections", Tag.TAG_COMPOUND);
        for (int i = 0; i < connections.size(); i++) {
            Connection conn = Connection.fromNBT(connections.getCompound(i));
            if (conn != null && components.containsKey(conn.from) && components.containsKey(conn.to))
                connectionGraph.add(conn);
        }
        bindConnectionHooks();
    }

    /** Aborts the open production tasks of every orderable gauge (called when the controller is destroyed —
     *  whether the board is dropped as items or preserved on the controller item). */
    public void abortAllTasks() {
        if (level == null || level.isClientSide()) return;
        for (VirtualComponentBehaviour b : components.values())
            if (b instanceof VirtualGaugeBehaviour g && g.gaugeId != null)
                ProductionOrderManager.invalidateTasksFor(level, g.networkId, g.gaugeId);
    }

    // ── Setup preservation (controller item carries the board on break) ─────────

    /** True when there is any configured board state worth carrying on the dropped item. */
    public boolean hasSetup() {
        return !components.isEmpty() || !networks.isEmpty() || !customName.isBlank() || useAdjacentContainers;
    }

    /**
     * The minimal board setup to persist on a dropped controller item: each component's config with the
     * runtime/bulb state and the runtime-minted gauge id stripped, plus the tuned networks and name.
     */
    public CompoundTag writeSetup(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Ver", DATA_VERSION);
        if (!customName.isBlank()) tag.putString("CustomName", customName);
        if (useAdjacentContainers) tag.putBoolean("UseAdjacentContainers", true);

        ListTag components = new ListTag();
        for (VirtualComponentBehaviour b : this.components.values()) {
            components.add(b.toNBT(registries, VirtualComponentBehaviour.NbtProfile.PRESERVE));
        }
        tag.put("Components", components);
        tag.put("Connections", connectionGraph.toNBT());   // central edge list carried on the item

        ListTag networkList = new ListTag();
        for (UUID id : networks) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", id);
            networkList.add(entry);
        }
        tag.put("Networks", networkList);
        return tag;
    }

    /** Restores a board from {@link #writeSetup} onto a freshly placed controller (server side). */
    public void applySetup(CompoundTag tag, HolderLookup.Provider registries) {
        if (level == null || level.isClientSide()) return;
        tag = unwrapSetup(tag);
        tag = ControllerDataFixer.fixControllerBE(tag);

        customName = tag.getString("CustomName");
        useAdjacentContainers = tag.getBoolean("UseAdjacentContainers");
        invalidateComponentSupplyStock();

        components.clear();
        ListTag componentList = tag.getList("Components", Tag.TAG_COMPOUND);
        for (int i = 0; i < componentList.size(); i++) {
            VirtualComponentBehaviour b = ComponentRegistry.fromNBT(this, componentList.getCompound(i), registries);
            if (b != null) {
                components.put(b.position(), b);
                if (b instanceof VirtualGaugeBehaviour gauge && gauge.requestMode.allowsOrder())
                    updateGaugeOrderable(gauge);
            }
        }
        readConnections(tag);

        networks.clear();
        ListTag networkList = tag.getList("Networks", Tag.TAG_COMPOUND);
        for (int i = 0; i < networkList.size(); i++) {
            UUID id = networkList.getCompound(i).getUUID("Id");
            networks.add(id);
        }
        reinitSignalGraph();
        setChanged();
        sendData();
        markOrderableDirty();
    }

    /**
     * Re-derives the whole redstone signal graph from a clean baseline after a setup restore. The imported edges still
     * carry the pre-break signal snapshot (edge {@code State} is serialized unconditionally), but the EXPORT profile
     * stripped every component's runtime power — so a source whose power reset to its default while its edge kept the
     * opposite value can never reconcile: its change-detected publish/commit sees no change and the stale edge sticks
     * (a RECEIVE link or logic tube frozen powered, gating gauges that shouldn't be). Unlike a world reload — where the
     * full save profile keeps edges and components consistent — an export snapshot must be re-derived, not trusted.
     */
    private void reinitSignalGraph() {
        for (VirtualComponentBehaviour c : components.values())
            for (Connection.Type type : Connection.Type.values())
                if (type.parent() == null) c.publish(type);   // overwrite stale imported edges; a root covers its subtypes
        for (VirtualComponentBehaviour c : components.values())
            c.onAdded();
        settleConnections();
    }

    /** Stamps the controller's setup onto {@code stack} (if any) — used when it's dropped on break. */
    public void writeSetupToItem(ItemStack stack) {
        if (level == null || !hasSetup()) return;
        stack.set(CreateFactoryController.CONTROLLER_SETUP.get(),
                wrapSetup(writeSetup(level.registryAccess())));
    }

    private CompoundTag wrapSetup(CompoundTag board) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            NbtIo.writeCompressed(board, out);
            CompoundTag wrapper = new CompoundTag();
            wrapper.putByteArray("Blob", out.toByteArray());
            wrapper.putInt("Count", components.size());
            return wrapper;
        } catch (IOException e) {
            return board;
        }
    }

    private static CompoundTag unwrapSetup(CompoundTag payload) {
        // for legacy
        if (!payload.contains("Blob", Tag.TAG_BYTE_ARRAY)) return payload;
        try {
            return readCompressedBoard(payload.getByteArray("Blob"));
        } catch (IOException | RuntimeException ignored) {
            return new CompoundTag();
        }
    }

    @Override
    public void saveToItem(@NotNull ItemStack stack, HolderLookup.@NotNull Provider registries) {
        // intentionally empty
    }
}
