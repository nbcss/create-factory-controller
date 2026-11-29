package io.github.nbcss.createfactorycontroller.content.packet;

import com.simibubi.create.content.logistics.BigItemStack;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.requester.RedstoneRequesterBehaviour;
import io.github.nbcss.createfactorycontroller.content.helper.ControllerAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Redstone requester settings screen commit. */
public record ConfigureRedstoneRequesterPacket(BlockPos pos, VirtualComponentPosition requester,
                                               List<BigItemStack> request, String address, boolean allowPartial)
    implements CustomPacketPayload {

    public static final Type<ConfigureRedstoneRequesterPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "configure_redstone_requester"));

    private static final StreamCodec<RegistryFriendlyByteBuf, VirtualComponentPosition> POS_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.INT, VirtualComponentPosition::x,
            ByteBufCodecs.INT, VirtualComponentPosition::y,
            VirtualComponentPosition::new
        );

    public static final StreamCodec<RegistryFriendlyByteBuf, ConfigureRedstoneRequesterPacket> STREAM_CODEC =
        StreamCodec.composite(
            BlockPos.STREAM_CODEC, ConfigureRedstoneRequesterPacket::pos,
            POS_CODEC, ConfigureRedstoneRequesterPacket::requester,
            RedstoneRequesterBehaviour.REQUEST_STREAM_CODEC, ConfigureRedstoneRequesterPacket::request,
            ByteBufCodecs.STRING_UTF8, ConfigureRedstoneRequesterPacket::address,
            ByteBufCodecs.BOOL, ConfigureRedstoneRequesterPacket::allowPartial,
            ConfigureRedstoneRequesterPacket::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ConfigureRedstoneRequesterPacket packet, net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!(ControllerAccessor.getBlockEntity(player, packet.pos()) instanceof FactoryControllerBlockEntity be)) return;
            if (be.componentAt(packet.requester()) instanceof RedstoneRequesterBehaviour requester)
                requester.configure(packet.request(), packet.address(), packet.allowPartial());
        });
    }
}
