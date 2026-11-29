package io.github.nbcss.createfactorycontroller.content.packet;

import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.helper.ControllerAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.UUID;

/**
 * C2S: network stock of {@code items} on the network of the networked component at {@code component},
 * replied with a {@link StockPacket}.
 */
public record RequestStockPacket(BlockPos pos, VirtualComponentPosition component, List<ItemStack> items)
    implements CustomPacketPayload {

    public static final int MAX_ITEMS = 64;

    public static final Type<RequestStockPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "request_stock"));

    private static final StreamCodec<RegistryFriendlyByteBuf, VirtualComponentPosition> POS_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.INT, VirtualComponentPosition::x,
            ByteBufCodecs.INT, VirtualComponentPosition::y,
            VirtualComponentPosition::new
        );

    public static final StreamCodec<RegistryFriendlyByteBuf, RequestStockPacket> STREAM_CODEC =
        StreamCodec.composite(
            BlockPos.STREAM_CODEC, RequestStockPacket::pos,
            POS_CODEC, RequestStockPacket::component,
            ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ITEMS)), RequestStockPacket::items,
            RequestStockPacket::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(RequestStockPacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!(ControllerAccessor.getBlockEntity(player, packet.pos()) instanceof FactoryControllerBlockEntity be)) return;
            VirtualComponentBehaviour component = be.componentAt(packet.component());
            UUID networkId = component == null ? null : component.networkId();
            if (networkId == null) return;
            InventorySummary summary = LogisticsManager.getSummaryOfNetwork(networkId, false);
            List<BigItemStack> stock = packet.items().stream()
                    .map(s -> new BigItemStack(s, summary.getCountOf(s))).toList();
            PacketDistributor.sendToPlayer(player, new StockPacket(packet.component(), stock));
        });
    }
}
