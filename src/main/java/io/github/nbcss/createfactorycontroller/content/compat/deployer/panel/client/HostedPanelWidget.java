package io.github.nbcss.createfactorycontroller.content.compat.deployer.panel.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerMenu;
import io.github.nbcss.createfactorycontroller.content.compat.deployer.panel.HostedPanelBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import io.github.nbcss.createfactorycontroller.content.gui.widget.VirtualComponentWidget;
import io.github.nbcss.createfactorycontroller.content.helper.TooltipBuilder;
import io.github.nbcss.createfactorycontroller.content.packet.HostedPanelSetItemPacket;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.CachedBuffers;
import net.liukrast.deployer.lib.helper.ClientRegisterHelpers;
import net.liukrast.deployer.lib.logistics.board.AbstractPanelBehaviour;
import net.liukrast.deployer.lib.logistics.board.ScrollOptionPanelBehaviour;
import net.liukrast.deployer.lib.registry.DeployerPanelConnections;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

@OnlyIn(Dist.CLIENT)
public record HostedPanelWidget(HostedPanelBehaviour behaviour) implements VirtualComponentWidget {
    private static final int CELL = 16;
    private static final float SCALE = CELL * 2;
    private static final float DEPTH = 8;
    private static final Vector3f LIGHT = new Vector3f(0, 0, 1);
    private static final float ICON_SCALE = 0.45f;
    private static final float LABEL_SCALE = 0.4f;
    private static final float LABEL_WIDTH = 14;

    @Override
    public VirtualComponentPosition position() {
        return behaviour.position();
    }

    @Override
    public void tick() {
        behaviour.clientTick();
    }

    @Override
    public void renderBack(RenderingParameters params) {}

    @Override
    public void renderFront(RenderingParameters params) {
        GuiGraphics gfx = params.graphics();
        PoseStack ms = gfx.pose();
        AbstractPanelBehaviour panel = behaviour.panel();
        ms.pushPose();
        ms.translate(position().x() * CELL, position().y() * CELL, 0);
        ms.pushPose();
        ms.mulPose(new Matrix4f(
                SCALE, 0, 0, 0,
                0, 0, DEPTH, 0,
                0, SCALE, 0, 0,
                -SCALE / 2, -SCALE / 2, 0, 1));
        ms.last().normal().set(1, 0, 0, 0, 0, 1, 0, 1, 0);
        gfx.flush();
        RenderSystem.setShaderLights(LIGHT, LIGHT);
        MultiBufferSource buffer = gfx.bufferSource();
        renderPanel(panel, ms, type -> buffer.getBuffer(guiType(type)));
        gfx.flush();
        Lighting.setupFor3DItems();
        ms.popPose();
        if (panel instanceof ScrollOptionPanelBehaviour<?> options && options.hasValueBox()) {
            ms.translate(CELL * (1 - ICON_SCALE) / 2, CELL * (1 - ICON_SCALE) / 2, DEPTH / 2);
            ms.scale(ICON_SCALE, ICON_SCALE, 1);
            options.getIconForSelected().getIcon().render(gfx, 0, 0);
        } else if (behaviour.acceptsItem() && !panel.getFilter().isEmpty()) {
            ms.translate(CELL / 4f, CELL / 4f, DEPTH / 2);
            ms.scale(0.5f, 0.5f, 0.5f);
            params.addBatchRenderedItem(panel.getFilter(), 0, 0);
        }
        ms.popPose();
    }

    private static RenderType guiType(RenderType type) {
        if (type == RenderType.translucent()) return RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS);
        return type == RenderType.cutoutMipped() || type == RenderType.cutout() || type == RenderType.solid()
                ? RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS) : type;
    }

    private static void renderPanel(AbstractPanelBehaviour panel, PoseStack ms, MultiBufferSource buffer) {
        float partialTicks = AnimationTickHolder.getPartialTicksUI();
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        BlockState state = panel.blockEntity.getBlockState();
        PartialModel model = panel.getModel(FactoryPanelBlock.PanelState.ACTIVE, FactoryPanelBlock.PanelType.NETWORK);
        CachedBuffers.partial(model == null ? AllPartialModels.FACTORY_PANEL : model, state)
                .rotateCentered(Mth.PI, Direction.UP)
                .light(light)
                .overlay(overlay)
                .renderInto(ms, buffer.getBuffer(RenderType.cutoutMipped()));
        ClientRegisterHelpers.getPanelRenderers().forEach(renderer ->
                renderer.render(panel, partialTicks, ms, buffer, light, overlay));
        if (panel.getBulbState() != AbstractPanelBehaviour.BulbState.DISABLED)
            FactoryPanelRenderer.renderBulb(panel, partialTicks, ms, buffer, light, overlay);
    }

    @Override
    public void renderOverlay(RenderingParameters params) {
        AbstractPanelBehaviour panel = behaviour.panel();
        if (!params.renderOverlay() || !panel.getOutputConnections().contains(DeployerPanelConnections.NUMBERS.get())) return;
        Component label = panel.getDisplayLinkComponent(true);
        Font font = Minecraft.getInstance().font;
        String text = font.plainSubstrByWidth(label.getString(), (int) (LABEL_WIDTH / LABEL_SCALE));
        if (text.isEmpty()) return;
        PoseStack ms = params.graphics().pose();
        ms.pushPose();
        ms.translate((position().x() + 1) * CELL - 1, (position().y() + 1) * CELL - 1, 200);
        ms.scale(LABEL_SCALE, LABEL_SCALE, 1);
        params.addBatchRenderedLabel8xOutline(Component.literal(text).getVisualOrderText(),
                -font.width(text), -font.lineHeight, 0xFFFFFFFF, 0x000000);
        ms.popPose();
    }

    @Override
    public List<FormattedCharSequence> getTooltip(FactoryControllerMenu menu, boolean selected) {
        TooltipBuilder tooltip = TooltipBuilder.of(Minecraft.getInstance().font)
                .line(behaviour.getName().copy().withColor(behaviour.getColor()))
                .lines(behaviour.infoTooltip());
        if (selected) {
            tooltip.line(hint("drag_to_relocate", ChatFormatting.GRAY));
        } else {
            tooltip.line(hint("action_configure", ChatFormatting.GRAY));
            if (behaviour.acceptsItem()) tooltip.line(hint("set_item.filter_tip", ChatFormatting.GRAY));
            if (HostedPanelClient.valueBoard(behaviour) != null)
                tooltip.line(hint("action_right_click_set_value", ChatFormatting.GRAY));
        }
        return tooltip.line(hint("action_remove_component", ChatFormatting.DARK_GRAY)).build();
    }

    private static Component hint(String key, ChatFormatting style) {
        return Component.translatable("createfactorycontroller.gui." + key).withStyle(style);
    }

    @Override
    public boolean onClick(FactoryControllerScreen screen, ItemStack carried, double mouseX, double mouseY, int button) {
        if (!carried.isEmpty()) {
            if (!behaviour.acceptsItem()) return false;
            FactoryControllerMenu menu = screen.getMenu();
            menu.send(new HostedPanelSetItemPacket(menu.controllerPos, position()));
            return true;
        }
        screen.clearSelection();
        if (button != 1 || !HostedPanelClient.openValueSettings(screen, behaviour))
            HostedPanelClient.openScreen(screen, behaviour);
        return true;
    }

    @Override
    public void remove(FactoryControllerScreen screen) {
        screen.sendRemoveComponent(position());
    }
}
