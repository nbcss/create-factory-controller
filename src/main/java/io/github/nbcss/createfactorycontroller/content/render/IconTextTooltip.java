package io.github.nbcss.createfactorycontroller.content.render;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.jspecify.annotations.NonNull;

/** Tooltip row of an item icon followed by a text. */
@OnlyIn(Dist.CLIENT)
public record IconTextTooltip(ItemStack icon, Component text) implements ClientTooltipComponent {

    private static final int HEIGHT = 18;
    private static final int TEXT_X = 19, TEXT_Y = 4;

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public int getWidth(@NonNull Font font) {
        return TEXT_X + font.width(text);
    }

    @Override
    public void renderText(@NonNull Font font, int x, int y, @NonNull Matrix4f matrix,
                           MultiBufferSource.@NonNull BufferSource bufferSource) {
        font.drawInBatch(text, x + TEXT_X, y + TEXT_Y, 0xFFFFFFFF, true, matrix, bufferSource,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
    }

    @Override
    public void renderImage(@NonNull Font font, int x, int y, @NonNull GuiGraphics gfx) {
        gfx.renderItem(icon, x, y);
    }
}
