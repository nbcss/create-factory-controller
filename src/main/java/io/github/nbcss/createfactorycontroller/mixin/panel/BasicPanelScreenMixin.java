package io.github.nbcss.createfactorycontroller.mixin.panel;

import io.github.nbcss.createfactorycontroller.content.compat.deployer.panel.HostedPanelBehaviour;
import net.liukrast.deployer.lib.logistics.board.AbstractPanelBehaviour;
import net.liukrast.deployer.lib.logistics.board.screen.BasicPanelScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BasicPanelScreen.class, remap = false)
public abstract class BasicPanelScreenMixin {
    @Shadow @Final @Mutable protected boolean canConnect;
    @Shadow @Final @Mutable protected boolean canMove;

    @Inject(method = "<init>(Lnet/minecraft/network/chat/Component;Lnet/liukrast/deployer/lib/logistics/board/AbstractPanelBehaviour;ZZ)V",
            at = @At("RETURN"))
    private void createfactorycontroller$hideWorldButtons(Component title, AbstractPanelBehaviour behaviour,
                                                          boolean connect, boolean move, CallbackInfo ci) {
        if (HostedPanelBehaviour.of(behaviour) == null) return;
        canConnect = false;
        canMove = false;
    }
}
