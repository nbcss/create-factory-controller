package io.github.nbcss.createfactorycontroller.mixin;

import dev.emi.emi.EmiPort;
import dev.emi.emi.screen.EmiScreenManager;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


@Mixin(value = EmiScreenManager.class, remap = false)
public class EmiScreenManagerMixin {

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private static void createfactorycontroller$boardKeyFirst(int keyCode, int scanCode, int modifiers,
                                                              CallbackInfoReturnable<Boolean> cir) {
        if (!(Minecraft.getInstance().screen instanceof FactoryControllerScreen board) || !board.onKeyPressedPre(keyCode)) return;
        EmiPort.focus(EmiScreenManager.search, false);
        cir.setReturnValue(true);
    }
}
