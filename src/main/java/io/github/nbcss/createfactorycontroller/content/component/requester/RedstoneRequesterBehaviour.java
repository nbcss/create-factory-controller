package io.github.nbcss.createfactorycontroller.content.component.requester;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour.RequestType;
import com.simibubi.create.content.logistics.redstoneRequester.AutoRequestData;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.api.ResourceType;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.compat.DeployerCompat;
import io.github.nbcss.createfactorycontroller.content.compat.ResourceKeys;
import io.github.nbcss.createfactorycontroller.content.compat.deployer.DeployerBackend;
import io.github.nbcss.createfactorycontroller.content.compat.deployer.DeployerStock;
import io.github.nbcss.createfactorycontroller.content.component.AbstractVirtualComponent;
import io.github.nbcss.createfactorycontroller.content.component.SyncCodecs;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionCapability;
import io.github.nbcss.createfactorycontroller.content.logistics.ItemLogisticsBackend;
import io.github.nbcss.createfactorycontroller.content.logistics.LogisticsBackend;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionValue;
import io.github.nbcss.createfactorycontroller.content.component.connection.RedstoneConnection;
import io.github.nbcss.createfactorycontroller.content.component.connection.TextConnection;
import io.github.nbcss.createfactorycontroller.content.component.connection.ValidationResult;
import io.github.nbcss.createfactorycontroller.content.sound.BoardSound;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class RedstoneRequesterBehaviour extends AbstractVirtualComponent {

    public static final int MAX_SLOTS = 9;
    /** Per-slot cap as a multiple of the regular one (an item stack / a recipe's bulk ingredient cap). */
    public static final int SLOT_CAP_MULTIPLIER = 9;

    public static final StreamCodec<RegistryFriendlyByteBuf, List<BigItemStack>> REQUEST_STREAM_CODEC =
            BigItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_SLOTS));

    public static final Type TYPE = new Type() {
        @Override public String id() { return "REDSTONE_REQUESTER"; }
        @Override public String order() { return "fr"; }
        @Override public List<ResourceLocation> items() { return List.of(AllBlocks.REDSTONE_REQUESTER.getId()); }
        @Override public int color() { return 0x6C99DB; }
        @Override public boolean isRequireNetwork() { return true; }
        @Override public boolean isPreconfigured(ItemStack stack) {
            return stack.has(AllDataComponents.AUTO_REQUEST_DATA);
        }

        @Override
        public VirtualComponentBehaviour create(FactoryControllerBlockEntity controller, VirtualComponentPosition pos,
                                                Item item, UUID networkId) {
            return new RedstoneRequesterBehaviour(controller, pos, item, networkId);
        }

        @Override
        public VirtualComponentBehaviour fromNBT(FactoryControllerBlockEntity controller, CompoundTag tag,
                                                 HolderLookup.Provider registries) {
            RedstoneRequesterBehaviour requester = new RedstoneRequesterBehaviour(controller,
                    VirtualComponentPosition.fromNBT(tag.getCompound("Pos")),
                    BuiltInRegistries.ITEM.get(ResourceLocation.parse(tag.getString("Item"))),
                    tag.getUUID("Network"));
            requester.readNBT(tag, registries);
            return requester;
        }

        @Override
        public VirtualComponentBehaviour fromClient(RegistryFriendlyByteBuf buf) {
            VirtualComponentPosition pos = SyncCodecs.readPos(buf);
            Item item = BuiltInRegistries.ITEM.get(buf.readResourceLocation());
            String name = buf.readUtf();
            RedstoneRequesterBehaviour requester = new RedstoneRequesterBehaviour(null, pos, item, buf.readUUID());
            requester.setCustomName(name);
            requester.request = REQUEST_STREAM_CODEC.decode(buf);
            requester.address = buf.readUtf();
            requester.allowPartial = buf.readBoolean();
            requester.readClientState(buf);
            return requester;
        }
    };

    public static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "components/redstone_requester");

    private final UUID networkId;
    private List<BigItemStack> request = List.of();
    private String address = "";
    private boolean allowPartial;
    private boolean inputPowered;
    private boolean pendingTrigger;
    private boolean lastRequestSucceeded;

    public RedstoneRequesterBehaviour(FactoryControllerBlockEntity controller, VirtualComponentPosition position,
                                      Item item, UUID networkId) {
        super(controller, position, item);
        this.networkId = networkId;
    }

    @Override public String typeId() { return TYPE.id(); }
    @Override public ResourceLocation getTexture() { return TEXTURE; }
    @Override public int getColor() { return TYPE.color(); }
    @Override public UUID networkId() { return networkId; }

    public boolean isPowered() { return inputPowered; }
    /** Immutable; never mutate the stacks. */
    public List<BigItemStack> getRequest() { return request; }
    public String getAddress() { return address; }
    public boolean isAllowPartial() { return allowPartial; }

    public static int maxCount(ItemStack stack) {
        return SLOT_CAP_MULTIPLIER * ResourceType.of(stack).ingredientCap(stack);
    }

    /** Drops empty entries (closing gaps), caps at {@link #MAX_SLOTS} and clamps counts to 1..{@link #maxCount}. */
    public static List<BigItemStack> sanitize(List<BigItemStack> stacks) {
        List<BigItemStack> out = new ArrayList<>(MAX_SLOTS);
        for (BigItemStack b : stacks) {
            if (out.size() >= MAX_SLOTS) break;
            if (b == null || b.stack.isEmpty() || b.count <= 0) continue;
            out.add(new BigItemStack(b.stack.copyWithCount(1), Mth.clamp(b.count, 1, maxCount(b.stack))));
        }
        return List.copyOf(out);
    }

    public void configure(List<BigItemStack> stacks, String address, boolean allowPartial) {
        this.request = sanitize(stacks);
        if (!isAddressManaged()) this.address = address;
        this.allowPartial = allowPartial;
        if (controller != null) {
            controller.setChanged();
            controller.syncComponentFull(position);
        }
    }

    @Override
    public void onAddedByItem(ItemStack stack) {
        AutoRequestData data = stack.get(AllDataComponents.AUTO_REQUEST_DATA);
        if (data == null) return;
        List<BigItemStack> stacks = new ArrayList<>(data.encodedRequest().stacks());
        if (DeployerCompat.isLoaded()) stacks.addAll(DeployerStock.encodedFluids(stack));
        request = sanitize(stacks);
        address = data.encodedTargetAddress();
    }

    public List<BigItemStack> requestTotals() {
        List<BigItemStack> totals = new ArrayList<>();
        outer:
        for (BigItemStack b : request) {
            for (BigItemStack t : totals)
                if (ItemStack.isSameItemSameComponents(t.stack, b.stack)) { t.count += b.count; continue outer; }
            totals.add(new BigItemStack(b.stack, b.count));
        }
        return totals;
    }

    @Override
    public List<ItemStack> searchItems() {
        return request.stream().map(big -> big.stack).toList();
    }

    @Override
    public List<Component> infoTooltip() {
        if (address.isBlank()) return List.of();
        return List.of(Component.translatable("createfactorycontroller.gui.info.address",
                Component.literal(address).withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void tick() {
        if (!pendingTrigger) return;
        pendingTrigger = false;
        triggerRequest();
    }

    private void triggerRequest() {
        if (request.isEmpty()) return;
        boolean anySucceeded = false;
        boolean anyDeployerEntryAvailable = false;
        for (BigItemStack entry : requestTotals()) {
            LogisticsBackend backend = ResourceKeys.backendOf(entry.stack);
            if (backend.stock(networkId, entry.stack) >= entry.count) {
                anySucceeded = true;
                if (backend != ItemLogisticsBackend.INSTANCE) anyDeployerEntryAvailable = true;
            } else if (!allowPartial) { playEffect(false); return; }
        }

        List<BigItemStack> order = new ArrayList<>(request.size());
        for (BigItemStack b : request) order.add(new BigItemStack(b.stack.copy(), b.count));
        Map<LogisticsBackend, List<BigItemStack>> backed = ResourceKeys.byBackend(order);
        PackageOrderWithCrafts items = PackageOrderWithCrafts.simple(backed.remove(ItemLogisticsBackend.INSTANCE));
        if (anyDeployerEntryAvailable)
            DeployerBackend.broadcastOrder(networkId, RequestType.REDSTONE, items, backed, address);
        else
            ItemLogisticsBackend.INSTANCE.broadcast(networkId, RequestType.REDSTONE, items, address);
        playEffect(anySucceeded);
        if (inputPowered) setOutput(true);
    }

    private void playEffect(boolean success) {
        controller.sounds().playInWorld(success ? BoardSound.REQUEST_SENT : BoardSound.REQUEST_FAILED);
    }

    private void setOutput(boolean on) {
        if (lastRequestSucceeded == on) return;
        lastRequestSucceeded = on;
        publish(RedstoneConnection.TYPE);
        controller.setChanged();
        controller.syncComponentState(position);
    }

    // ── Connections: REDSTONE (BOTH), TEXT (sink: address) ────────────────────────────────────────

    @Override
    public List<ConnectionCapability> ports() {
        return List.of(new ConnectionCapability(RedstoneConnection.TYPE, ConnectionCapability.Role.BOTH, 1.0),
                       new ConnectionCapability(TextConnection.TYPE, ConnectionCapability.Role.SINK, 0.1));
    }

    @Override
    public ValidationResult validateAsSource(Connection.Type type, VirtualComponentBehaviour sink) {
        return ValidationResult.SUCCESS;
    }

    @Override
    public ConnectionValue outputValue(Connection.Type type) {
        if (!RedstoneConnection.TYPE.equals(type)) return null;
        return lastRequestSucceeded ? RedstoneConnection.State.POWERED : RedstoneConnection.State.UNPOWERED;
    }

    @Override
    public ValidationResult validateAsSink(Connection.Type type, VirtualComponentBehaviour source) {
        return ValidationResult.SUCCESS;
    }

    @Override
    public void onInputChanged(Connection.Type type) {
        if (controller == null) return;
        if (TextConnection.TYPE.equals(type)) onTextInputChanged();
        if (!RedstoneConnection.TYPE.equals(type)) return;
        boolean any = false;
        for (Connection c : graph().incomingConnections(position, RedstoneConnection.TYPE))
            if (c instanceof RedstoneConnection rc && rc.powered()) { any = true; break; }
        if (any == inputPowered) return;
        inputPowered = any;
        if (any) pendingTrigger = true;
        controller.setChanged();
        controller.syncComponentState(position);
        setOutput(false);   // any input change resets Create's lastRequestSucceeded
    }

    /** Whether incoming TEXT connections currently own the address. */
    public boolean isAddressManaged() {
        return !graph().incomingConnections(position, TextConnection.TYPE).isEmpty();
    }

    /** Re-join TEXT inputs into {@link #address}; unwiring the last one keeps the current address. */
    private void onTextInputChanged() {
        if (!isAddressManaged()) return;
        String next = TextConnection.join(graph().incomingConnections(position, TextConnection.TYPE), " ",
                FactoryControllerBlockEntity.MAX_ADDRESS_LENGTH);
        if (next.equals(address)) return;
        address = next;
        controller.setChanged();
        controller.syncComponentFull(position);
    }

    // ── Client sync ─────────────────────────────────────────────────────────────

    @Override
    public void writeClient(RegistryFriendlyByteBuf buf) {
        super.writeClient(buf);
        buf.writeUUID(networkId);
        REQUEST_STREAM_CODEC.encode(buf, request);
        buf.writeUtf(address);
        buf.writeBoolean(allowPartial);
        writeClientState(buf);
    }

    @Override
    public void writeClientState(RegistryFriendlyByteBuf buf) {
        buf.writeBoolean(inputPowered);
        buf.writeBoolean(lastRequestSucceeded);
    }

    @Override
    public void readClientState(RegistryFriendlyByteBuf buf) {
        inputPowered = buf.readBoolean();
        lastRequestSucceeded = buf.readBoolean();
    }

    // ── NBT ─────────────────────────────────────────────────────────────────────

    @Override
    public CompoundTag toNBT(HolderLookup.Provider registries, NbtProfile profile) {
        CompoundTag tag = super.toNBT(registries, profile);
        tag.putUUID("Network", networkId);
        if (!request.isEmpty())
            tag.put("Request", BigItemStack.CODEC.listOf()
                    .encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), request).getOrThrow());
        if (!address.isEmpty()) tag.putString("Address", address);
        if (allowPartial) tag.putBoolean("AllowPartial", true);
        if (profile.includesRuntime()) {
            if (inputPowered) tag.putBoolean("Powered", true);
            if (lastRequestSucceeded) tag.putBoolean("Success", true);
        }
        return tag;
    }

    @Override
    protected void readNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.readNBT(tag, registries);
        if (tag.contains("Request"))
            request = sanitize(BigItemStack.CODEC.listOf()
                    .parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("Request"))
                    .result().orElse(List.of()));
        address = tag.getString("Address");
        allowPartial = tag.getBoolean("AllowPartial");
        inputPowered = tag.getBoolean("Powered");
        lastRequestSucceeded = tag.getBoolean("Success");
    }
}
