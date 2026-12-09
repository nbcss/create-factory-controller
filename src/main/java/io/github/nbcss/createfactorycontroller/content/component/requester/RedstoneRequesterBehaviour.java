package io.github.nbcss.createfactorycontroller.content.component.requester;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour.RequestType;
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager;
import com.simibubi.create.content.logistics.redstoneRequester.AutoRequestData;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.api.ResourceType;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.component.AbstractVirtualComponent;
import io.github.nbcss.createfactorycontroller.content.component.SyncCodecs;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionCapability;
import io.github.nbcss.createfactorycontroller.content.logistics.ItemLogisticsBackend;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionValue;
import io.github.nbcss.createfactorycontroller.content.component.connection.RedstoneConnection;
import io.github.nbcss.createfactorycontroller.content.component.connection.ValidationResult;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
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
            if (tag.contains("Request"))
                requester.request = sanitize(BigItemStack.CODEC.listOf()
                        .parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("Request"))
                        .result().orElse(List.of()));
            requester.address = tag.getString("Address");
            requester.allowPartial = tag.getBoolean("AllowPartial");
            requester.inputPowered = tag.getBoolean("Powered");
            requester.lastRequestSucceeded = tag.getBoolean("Success");
            return requester;
        }

        @Override
        public VirtualComponentBehaviour fromClient(RegistryFriendlyByteBuf buf) {
            VirtualComponentPosition pos = SyncCodecs.readPos(buf);
            Item item = BuiltInRegistries.ITEM.get(buf.readResourceLocation());
            RedstoneRequesterBehaviour requester = new RedstoneRequesterBehaviour(null, pos, item, buf.readUUID());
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
        this.address = address;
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
        request = sanitize(data.encodedRequest().stacks());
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
        InventorySummary summary = LogisticsManager.getSummaryOfNetwork(networkId, true);
        boolean anySucceeded = false;
        for (BigItemStack entry : requestTotals()) {
            if (summary.getCountOf(entry.stack) >= entry.count) anySucceeded = true;
            else if (!allowPartial) { playEffect(false); return; }
        }
        // Fresh copies: the stored stacks are shared with the client sync and NBT.
        List<BigItemStack> order = new ArrayList<>(request.size());
        for (BigItemStack b : request) order.add(new BigItemStack(b.stack.copy(), b.count));
        ItemLogisticsBackend.INSTANCE.broadcast(networkId, RequestType.REDSTONE, PackageOrderWithCrafts.simple(order),
                address);
        playEffect(anySucceeded);
        if (inputPowered) setOutput(true);
    }

    private void playEffect(boolean success) {
        Level level = controller.getLevel();
        if (level == null) return;
        BlockPos pos = controller.getBlockPos();
        if (success) {
            AllSoundEvents.CONFIRM.playOnServer(level, pos, 0.25f, 1.5f);
            AllSoundEvents.STOCK_LINK.playOnServer(level, pos, 0.5f, 1f);
        } else {
            AllSoundEvents.DENY.playOnServer(level, pos, 0.25f, 1f);
        }
    }

    private void setOutput(boolean on) {
        if (lastRequestSucceeded == on) return;
        lastRequestSucceeded = on;
        publish(RedstoneConnection.TYPE);
        controller.setChanged();
        controller.syncComponentState(position);
    }

    // ── Connections: REDSTONE, BOTH role ────────────────────────────────────────

    @Override
    public List<ConnectionCapability> ports() {
        return List.of(new ConnectionCapability(RedstoneConnection.TYPE, ConnectionCapability.Role.BOTH, 1.0));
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
        if (controller == null || !RedstoneConnection.TYPE.equals(type)) return;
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

    // ── Client sync ─────────────────────────────────────────────────────────────

    @Override
    public void writeClient(RegistryFriendlyByteBuf buf) {
        SyncCodecs.writePos(buf, position);
        buf.writeResourceLocation(getItemId());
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
        CompoundTag tag = new CompoundTag();
        tag.putString("Type", typeId());
        tag.put("Pos", position.toNBT());
        tag.putString("Item", getItemId().toString());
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
}
