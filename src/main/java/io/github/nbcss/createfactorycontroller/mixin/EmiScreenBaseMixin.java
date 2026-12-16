package io.github.nbcss.createfactorycontroller.mixin;

import dev.emi.emi.screen.EmiScreenBase;
import io.github.nbcss.createfactorycontroller.content.ponder.PonderControllerMenu;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = EmiScreenBase.class, remap = false)
public class EmiScreenBaseMixin {

    /** EMI draws its panels over any container screen that is current, which a ponder's demo screen is while it renders. */
    @ModifyVariable(method = "of", at = @At("HEAD"), argsOnly = true)
    private static Screen createfactorycontroller$skipPonderDemo(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> container && container.getMenu() instanceof PonderControllerMenu
            ? null : screen;
    }
}
