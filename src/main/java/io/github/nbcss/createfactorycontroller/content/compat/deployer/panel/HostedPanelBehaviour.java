package io.github.nbcss.createfactorycontroller.content.compat.deployer.panel;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelConnection;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.component.AbstractVirtualComponent;
import io.github.nbcss.createfactorycontroller.content.component.SyncCodecs;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionCapability;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionValue;
import io.github.nbcss.createfactorycontroller.content.component.connection.ValidationResult;
import io.github.nbcss.createfactorycontroller.content.helper.ControllerAccessor;
import net.liukrast.deployer.lib.logistics.board.AbstractPanelBehaviour;
import net.liukrast.deployer.lib.logistics.board.RenderFilterSlot;
import net.liukrast.deployer.lib.logistics.board.ScrollOptionPanelBehaviour;
import net.liukrast.deployer.lib.logistics.board.connection.PanelConnection;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

public class HostedPanelBehaviour extends AbstractVirtualComponent {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "components/factory_gauge");
    private static Supplier<Level> clientLevel = () -> null;

    private record InputKey(VirtualComponentPosition from, Connection.Type type) {}

    private final HostedPanelType type;
    private final HostedPanelBlockEntity blockEntity;
    private final AbstractPanelBehaviour panel;
    private final Map<InputKey, FactoryPanelConnection> inputs = new LinkedHashMap<>();
    private boolean initialized;
    private boolean inputsDirty;
    private boolean outputsDirty;

    HostedPanelBehaviour(HostedPanelType type, @Nullable FactoryControllerBlockEntity controller,
                         VirtualComponentPosition position, Item item) {
        super(controller, position, item);
        this.type = type;
        blockEntity = new HostedPanelBlockEntity(this, type.panelType());
        panel = blockEntity.panel();
    }

    public static void setClientLevel(Supplier<Level> level) {
        clientLevel = level;
    }

    @Nullable
    public static HostedPanelBehaviour of(FactoryPanelBehaviour panel) {
        return panel.blockEntity instanceof HostedPanelBlockEntity hosted ? hosted.host() : null;
    }

    public AbstractPanelBehaviour panel() {
        return panel;
    }

    public HostedPanelBlockEntity blockEntity() {
        return blockEntity;
    }

    @Nullable
    Level level() {
        return controller == null ? clientLevel.get() : controller.getLevel();
    }

    void onPanelChanged(boolean sync) {
        if (controller == null || level() == null) return;
        outputsDirty = true;
        controller.setChanged();
        if (sync) controller.syncComponentState(position);
    }

    public void markInputsDirty() {
        inputsDirty = true;
    }

    public void onConfigured() {
        syncInputs();
        inputsDirty = true;
        onPanelChanged(true);
        publishOutputs();
        controller.settleConnections();
    }

    public void publishOutputs() {
        if (controller == null || level() == null) return;
        outputsDirty = false;
        for (PanelConnection<?> output : panel.getOutputConnections()) {
            Connection.Type outputType = PanelSignals.typeOf(output);
            if (outputType != null && outputType.sourceType().equals(outputType)) publish(outputType);
        }
    }

    public <T> List<AbstractPanelBehaviour.ConnectionValue<T>> collect(PanelConnection<T> connection) {
        List<AbstractPanelBehaviour.ConnectionValue<T>> values = new ArrayList<>();
        Connection.Type inputType = PanelSignals.typeOf(connection);
        if (inputType == null || graph() == null) return values;
        inputs.forEach((key, input) -> {
            if (!key.type().equals(inputType)) return;
            Connection edge = incomingConnection(key.from(), inputType);
            if (edge == null) return;
            PanelSignals.read(connection, edge.value())
                    .ifPresent(value -> values.add(new AbstractPanelBehaviour.ConnectionValue<>(input, value)));
        });
        return values;
    }

    private boolean isInput(Connection.Type candidate) {
        PanelConnection<?> connection = PanelSignals.connectionOf(candidate);
        return connection != null && panel.getInputConnections().contains(connection);
    }

    private void syncInputs() {
        inputs.keySet().removeIf(key -> incomingConnection(key.from(), key.type()) == null);
        rebuildTargets();
        for (Connection edge : incomingConnections()) {
            InputKey key = new InputKey(edge.from, edge.type);
            if (inputs.containsKey(key) || !isInput(edge.type)) continue;
            FactoryPanelConnection input = new FactoryPanelConnection(
                    PhantomPositions.source(edge.from, edge.type), panel.getDefaultConnectionAmount());
            inputs.put(key, input);
            panel.targetedBy.put(input.from, input);
            if (level() != null) panel.onConnectionAdded(input);
        }
    }

    private void rebuildTargets() {
        panel.targetedBy.clear();
        inputs.values().forEach(input -> panel.targetedBy.put(input.from, input));
    }

    @Override
    @Nullable
    public UUID networkId() {
        return type.isRequireNetwork() ? panel.network : null;
    }

    public boolean acceptsItem() {
        return panel instanceof RenderFilterSlot;
    }

    public static void setItem(ServerPlayer player, BlockPos controllerPos, VirtualComponentPosition cell) {
        FactoryControllerBlockEntity controller = ControllerAccessor.getBlockEntity(player, controllerPos);
        ItemStack carried = player.containerMenu.getCarried();
        if (controller == null || carried.isEmpty()) return;
        if (controller.componentAt(cell) instanceof HostedPanelBehaviour hosted && hosted.acceptsItem())
            hosted.interact(player, carried.copy());
    }

    private void interact(ServerPlayer player, ItemStack stack) {
        ItemStack held = player.getMainHandItem();
        boolean sneaking = player.isShiftKeyDown();
        BlockPos pos = panel.getPos();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setShiftKeyDown(true);
        try {
            panel.onShortInteract(player, InteractionHand.MAIN_HAND, Direction.UP,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false), false);
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
            player.setShiftKeyDown(sneaking);
        }
        onConfigured();
    }

    @Override
    public String typeId() {
        return type.id();
    }

    @Override
    public ResourceLocation getTexture() {
        return TEXTURE;
    }

    @Override
    public int getColor() {
        return type.color();
    }

    @Override
    public Component getName() {
        return panel.hasCustomName() ? panel.getPanelName() : super.getName();
    }

    @Override
    public List<Component> infoTooltip() {
        if (level() == null) return List.of();
        List<MutableComponent> lines = new ArrayList<>();
        panel.addHoverInformation(lines);
        MutableComponent value = panel.getDisplayLinkComponent(false);
        if (!value.getString().isEmpty() && lines.stream().noneMatch(line -> line.getString().contains(value.getString())))
            lines.add(value);
        return lines.stream().map(line -> (Component) line.withStyle(ChatFormatting.GRAY)).toList();
    }

    @Override
    public void preTick() {
        if (level() == null) return;
        if (!initialized) {
            initialized = true;
            panel.initialize();
            for (Connection edge : incomingConnections()) {
                VirtualComponentBehaviour source = edge.value() == null ? siblingAt(edge.from) : null;
                if (source != null) source.publish(edge.type);
            }
        }
        if (!inputsDirty) return;
        inputsDirty = false;
        syncInputs();
        panel.notifiedFromInput();
    }

    @Override
    public void tick() {
        if (level() == null) return;
        panel.tick();
        if (outputsDirty) publishOutputs();
    }

    public void clientTick() {
        if (level() != null) panel.tick();
    }

    @Override
    public void lazyTick() {
        publishOutputs();
    }

    @Override
    public void onAdded() {
        inputsDirty = true;
        publishOutputs();
    }

    @Override
    public void onComponentsRelocated(UnaryOperator<VirtualComponentPosition> remap) {
        Map<InputKey, FactoryPanelConnection> moved = new LinkedHashMap<>();
        inputs.forEach((key, input) -> {
            VirtualComponentPosition from = remap.apply(key.from());
            if (from == null) return;
            input.from = PhantomPositions.source(from, key.type());
            moved.put(new InputKey(from, key.type()), input);
        });
        inputs.clear();
        inputs.putAll(moved);
        rebuildTargets();
    }

    @Override
    public boolean onConnectionSetChanged(Connection.Type changed) {
        if (!isInput(changed)) return false;
        syncInputs();
        inputsDirty = true;
        return true;
    }

    @Override
    public List<ConnectionCapability> ports() {
        return type.ports();
    }

    @Override
    public ValidationResult validateAsSource(Connection.Type connection, VirtualComponentBehaviour sink) {
        return ValidationResult.SUCCESS;
    }

    @Override
    public ValidationResult validateAsSink(Connection.Type connection, VirtualComponentBehaviour source) {
        return ValidationResult.SUCCESS;
    }

    @Override
    @Nullable
    public ConnectionValue outputValue(Connection.Type output) {
        PanelConnection<?> connection = PanelSignals.connectionOf(output);
        if (connection == null || level() == null || !panel.getOutputConnections().contains(connection)) return null;
        return PanelSignals.encode(connection, panel.getConnectionValue(connection).orElse(null));
    }

    @Override
    public void onInputChanged(Connection.Type changed) {
        inputsDirty = true;
    }

    @Override
    public void cycleOperationMode() {
        if (controller == null || !(panel instanceof ScrollOptionPanelBehaviour<?> options) || !options.hasValueBox()) return;
        int current = options.getValue();
        options.setValue(current + 1);
        if (options.getValue() == current) options.setValue(0);
        onConfigured();
    }

    private void writePanel(CompoundTag tag, HolderLookup.Provider registries, boolean config, boolean client) {
        CompoundTag panelTag = new CompoundTag();
        if (config) panel.writeSafe(panelTag, registries);
        else panel.write(panelTag, registries, client);
        if (networkId() != null) {
            tag.putUUID("Network", networkId());
            for (String key : panelTag.getAllKeys())
                if (panelTag.get(key) instanceof CompoundTag slot) slot.remove("Freq");
        }
        tag.put("Panel", panelTag);
        ListTag list = new ListTag();
        inputs.forEach((key, input) -> {
            CompoundTag entry = new CompoundTag();
            entry.put("From", key.from().toNBT());
            entry.putString("Type", key.type().name());
            entry.putInt("Amount", input.amount);
            list.add(entry);
        });
        tag.put("Inputs", list);
    }

    private void readPanel(CompoundTag tag, HolderLookup.Provider registries, boolean client) {
        panel.read(tag.getCompound("Panel"), registries, client);
        if (type.isRequireNetwork() && tag.hasUUID("Network")) panel.network = tag.getUUID("Network");
        panel.active = true;
        panel.targeting.clear();
        inputs.clear();
        ListTag list = tag.getList("Inputs", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            Connection.Type inputType = Connection.Type.get(entry.getString("Type"));
            if (inputType == null || !isInput(inputType)) continue;
            VirtualComponentPosition from = VirtualComponentPosition.fromNBT(entry.getCompound("From"));
            inputs.put(new InputKey(from, inputType),
                    new FactoryPanelConnection(PhantomPositions.source(from, inputType), entry.getInt("Amount")));
        }
        rebuildTargets();
    }

    @Override
    public CompoundTag toNBT(HolderLookup.Provider registries, NbtProfile profile) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Type", type.id());
        tag.put("Pos", position.toNBT());
        tag.putString("Item", getItemId().toString());
        writePanel(tag, registries, !profile.includesRuntime(), false);
        return tag;
    }

    static HostedPanelBehaviour fromNBT(HostedPanelType type, FactoryControllerBlockEntity controller,
                                        CompoundTag tag, HolderLookup.Provider registries) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(tag.getString("Item")));
        HostedPanelBehaviour hosted = new HostedPanelBehaviour(type, controller,
                VirtualComponentPosition.fromNBT(tag.getCompound("Pos")), item);
        hosted.readPanel(tag, registries, false);
        return hosted;
    }

    @Override
    public void writeClient(RegistryFriendlyByteBuf buf) {
        SyncCodecs.writePos(buf, position);
        buf.writeResourceLocation(getItemId());
        writeClientState(buf);
    }

    static HostedPanelBehaviour fromClient(HostedPanelType type, RegistryFriendlyByteBuf buf) {
        VirtualComponentPosition pos = SyncCodecs.readPos(buf);
        HostedPanelBehaviour hosted = new HostedPanelBehaviour(type, null, pos,
                BuiltInRegistries.ITEM.get(buf.readResourceLocation()));
        hosted.readClientState(buf);
        return hosted;
    }

    @Override
    public void writeClientState(RegistryFriendlyByteBuf buf) {
        CompoundTag tag = new CompoundTag();
        writePanel(tag, buf.registryAccess(), false, true);
        buf.writeNbt(tag);
    }

    @Override
    public void readClientState(RegistryFriendlyByteBuf buf) {
        CompoundTag tag = buf.readNbt();
        if (tag != null) readPanel(tag, buf.registryAccess(), true);
    }
}
