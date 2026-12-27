package io.github.nbcss.createfactorycontroller.mixin.panel;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelPosition;
import io.github.nbcss.createfactorycontroller.content.compat.deployer.panel.PhantomPositions;
import io.github.nbcss.createfactorycontroller.content.compat.deployer.panel.client.HostedPanelClient;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FactoryPanelBehaviour.class, remap = false)
public abstract class FactoryPanelBehaviourMixin {

    @Inject(method = "at(Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelPosition;)Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelBehaviour;",
            at = @At("HEAD"), cancellable = true)
    private static void createfactorycontroller$resolveBoardSource(BlockAndTintGetter world, FactoryPanelPosition pos,
                                                                   CallbackInfoReturnable<FactoryPanelBehaviour> cir) {
        if (PhantomPositions.isPhantom(pos.pos()) && world instanceof Level level && level.isClientSide())
            cir.setReturnValue(HostedPanelClient.sourceAt(PhantomPositions.cellOf(pos.pos())));
    }
}
