package io.github.nbcss.createfactorycontroller.content.packet;

import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.compat.DeployerCompat;
import io.github.nbcss.createfactorycontroller.content.compat.deployer.panel.HostedPanelBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record HostedPanelSetItemPacket(BlockPos pos, VirtualComponentPosition cell) implements CustomPacketPayload {

    public static final Type<HostedPanelSetItemPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "hosted_panel_set_item"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HostedPanelSetItemPacket> STREAM_CODEC =
        StreamCodec.composite(
            BlockPos.STREAM_CODEC, HostedPanelSetItemPacket::pos,
            StreamCodec.composite(
                ByteBufCodecs.INT, VirtualComponentPosition::x,
                ByteBufCodecs.INT, VirtualComponentPosition::y,
                VirtualComponentPosition::new
            ), HostedPanelSetItemPacket::cell,
            HostedPanelSetItemPacket::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(HostedPanelSetItemPacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (DeployerCompat.isLoaded() && ctx.player() instanceof ServerPlayer player)
                HostedPanelBehaviour.setItem(player, packet.pos(), packet.cell());
        });
    }
}
