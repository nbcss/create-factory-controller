package io.github.nbcss.createfactorycontroller.mixin.panel;

import com.simibubi.create.foundation.blockEntity.SyncedBlockEntity;
import com.simibubi.create.foundation.networking.BlockEntityConfigurationPacket;
import com.simibubi.create.foundation.utility.AdventureUtil;
import io.github.nbcss.createfactorycontroller.content.compat.deployer.panel.HostedPanelBehaviour;
import io.github.nbcss.createfactorycontroller.content.compat.deployer.panel.PhantomPositions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlockEntityConfigurationPacket.class, remap = false)
public abstract class BlockEntityConfigurationPacketMixin<BE extends SyncedBlockEntity> {
    @Shadow @Final protected BlockPos pos;

    @Shadow protected abstract void applySettings(ServerPlayer player, BE be);

    @SuppressWarnings("unchecked")
    @Inject(method = "handle", at = @At("HEAD"), cancellable = true)
    private void createfactorycontroller$configureHostedPanel(ServerPlayer player, CallbackInfo ci) {
        if (!PhantomPositions.isPhantom(pos)) return;
        ci.cancel();
        if (player == null || player.isSpectator() || AdventureUtil.isAdventure(player)) return;
        HostedPanelBehaviour hosted = PhantomPositions.resolve(player, pos);
        if (hosted == null) return;
        applySettings(player, (BE) hosted.blockEntity());
        hosted.onConfigured();
    }
}
