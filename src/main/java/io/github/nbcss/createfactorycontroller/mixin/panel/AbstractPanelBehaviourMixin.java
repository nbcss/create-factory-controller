package io.github.nbcss.createfactorycontroller.mixin.panel;

import io.github.nbcss.createfactorycontroller.content.compat.deployer.panel.HostedPanelBehaviour;
import net.liukrast.deployer.lib.logistics.board.AbstractPanelBehaviour;
import net.liukrast.deployer.lib.logistics.board.connection.PanelConnection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = AbstractPanelBehaviour.class, remap = false)
public abstract class AbstractPanelBehaviourMixin {

    @Unique
    private HostedPanelBehaviour createfactorycontroller$host() {
        return HostedPanelBehaviour.of((AbstractPanelBehaviour) (Object) this);
    }

    @Inject(method = "getAllValuesWithSource", at = @At("HEAD"), cancellable = true)
    private <T> void createfactorycontroller$readBoard(PanelConnection<T> connection,
            CallbackInfoReturnable<List<AbstractPanelBehaviour.ConnectionValue<T>>> cir) {
        HostedPanelBehaviour host = createfactorycontroller$host();
        if (host != null) cir.setReturnValue(host.collect(connection));
    }

    @Inject(method = "notifyOutputs(Z)V", at = @At("HEAD"), cancellable = true)
    private void createfactorycontroller$publishToBoard(boolean forced, CallbackInfo ci) {
        HostedPanelBehaviour host = createfactorycontroller$host();
        if (host == null) return;
        host.publishOutputs();
        ci.cancel();
    }

    @Inject(method = "checkForRedstoneInput", at = @At("HEAD"), cancellable = true)
    private void createfactorycontroller$queueInput(CallbackInfo ci) {
        HostedPanelBehaviour host = createfactorycontroller$host();
        if (host == null) return;
        host.markInputsDirty();
        ci.cancel();
    }
}
