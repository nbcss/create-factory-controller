package io.github.nbcss.createfactorycontroller.mixin.panel;

import io.github.nbcss.createfactorycontroller.content.compat.deployer.panel.client.HostedPanelClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen createfactorycontroller$returnToController(Screen screen) {
        return HostedPanelClient.redirect(((Minecraft) (Object) this).screen, screen);
    }
}
