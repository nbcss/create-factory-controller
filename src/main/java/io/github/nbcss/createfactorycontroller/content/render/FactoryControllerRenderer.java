package io.github.nbcss.createfactorycontroller.content.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.render.RenderTypes;
import io.github.nbcss.createfactorycontroller.CreateFactoryControllerClient;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlock;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;


public class FactoryControllerRenderer extends SafeBlockEntityRenderer<FactoryControllerBlockEntity> {
    private static final float MIN_GLOW = 0.125f;
    /** Slightly larger than the block model's bulb, which would otherwise z-fight and cover the flash. */
    private static final float SCALE = 1.03f;
    private static final float CENTER_X = 14 / 16f, CENTER_Y = 15 / 16f, CENTER_Z = 15 / 16f;

    @Override
    protected void renderSafe(FactoryControllerBlockEntity be, float partialTicks, PoseStack ms,
                              MultiBufferSource buffer, int light, int overlay) {
        float glow = be.bulb.getValue(partialTicks);
        if (glow < MIN_GLOW) return;
        bulb(be.getBlockState(), overlay).renderInto(ms, buffer.getBuffer(RenderType.translucent()));

        int color = (int) (200 * Mth.clamp(1 - 2 * Mth.square(glow - 0.75f), 0, 1));
        bulb(be.getBlockState(), overlay).color(color, color, color, 255)
                .renderInto(ms, buffer.getBuffer(RenderTypes.additive()));
    }

    private static SuperByteBuffer bulb(BlockState state, int overlay) {
        Direction facing = state.getValue(FactoryControllerBlock.FACING);
        return CachedBuffers.partial(CreateFactoryControllerClient.CONTROLLER_BULB, state)
                .rotateCentered(AngleHelper.rad(AngleHelper.horizontalAngle(facing.getOpposite())), Direction.UP)
                .translate(CENTER_X, CENTER_Y, CENTER_Z)
                .scale(SCALE)
                .translate(-CENTER_X, -CENTER_Y, -CENTER_Z)
                .light(LightTexture.FULL_BRIGHT)
                .overlay(overlay);
    }
}
