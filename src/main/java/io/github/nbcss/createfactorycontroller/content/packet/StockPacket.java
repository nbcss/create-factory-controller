package io.github.nbcss.createfactorycontroller.content.packet;

import com.simibubi.create.content.logistics.BigItemStack;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.gui.screen.RedstoneRequesterSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/** S2C reply to {@link RequestStockPacket}: each requested item with its network stock as the count. */
public record StockPacket(VirtualComponentPosition component, List<BigItemStack> stock)
    implements CustomPacketPayload {

    public static final Type<StockPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "stock"));

    private static final StreamCodec<RegistryFriendlyByteBuf, VirtualComponentPosition> POS_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.INT, VirtualComponentPosition::x,
            ByteBufCodecs.INT, VirtualComponentPosition::y,
            VirtualComponentPosition::new
        );

    public static final StreamCodec<RegistryFriendlyByteBuf, StockPacket> STREAM_CODEC =
        StreamCodec.composite(
            POS_CODEC, StockPacket::component,
            BigItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(RequestStockPacket.MAX_ITEMS)), StockPacket::stock,
            StockPacket::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(StockPacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (Minecraft.getInstance().screen instanceof RedstoneRequesterSettingsScreen screen)
                screen.onStock(packet.component(), packet.stock());
        });
    }
}
