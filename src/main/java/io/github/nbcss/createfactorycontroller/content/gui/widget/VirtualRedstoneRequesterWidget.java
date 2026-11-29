package io.github.nbcss.createfactorycontroller.content.gui.widget;

import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerMenu;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.requester.RedstoneRequesterBehaviour;
import io.github.nbcss.createfactorycontroller.content.gui.screen.RedstoneRequesterSettingsScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import io.github.nbcss.createfactorycontroller.content.helper.TooltipBuilder;
import io.github.nbcss.createfactorycontroller.content.render.BatchedBlitter;
import io.github.nbcss.createfactorycontroller.content.render.ItemGridTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public record VirtualRedstoneRequesterWidget(RedstoneRequesterBehaviour behaviour) implements VirtualComponentWidget {

    private static final int CELL = 16;

    @Override
    public VirtualComponentPosition position() {
        return behaviour.position();
    }

    private void blit(GuiGraphics gfx, String sprite) {
        BatchedBlitter.forSprite(behaviour.getTexture().withSuffix("/" + sprite))
                .blit(gfx.bufferSource(), gfx.pose(), position().x() * CELL, position().y() * CELL, CELL, CELL);
    }

    @Override
    public void renderBack(RenderingParameters params) {
        blit(params.graphics(), "back");
    }

    @Override
    public void renderFront(RenderingParameters params) {
        blit(params.graphics(), "front");
        if (behaviour.isPowered()) blit(params.graphics(), "power");
    }

    @Override
    public List<FormattedCharSequence> getTooltip(FactoryControllerMenu menu, boolean selected) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(title());
        lines.addAll(footer(selected));
        return lines;
    }

    @Override
    public List<ClientTooltipComponent> getTooltipComponents(FactoryControllerMenu menu, boolean selected) {
        List<ClientTooltipComponent> components = new ArrayList<>();
        components.add(ClientTooltipComponent.create(title()));
        if (!behaviour.getRequest().isEmpty()) components.add(new ItemGridTooltip(behaviour.getRequest()));
        footer(selected).forEach(line -> components.add(ClientTooltipComponent.create(line)));
        return components;
    }

    private FormattedCharSequence title() {
        return behaviour.getName().copy().withColor(behaviour.getColor()).getVisualOrderText();
    }

    private List<FormattedCharSequence> footer(boolean selected) {
        TooltipBuilder tooltip = TooltipBuilder.of(Minecraft.getInstance().font);
        for (Component line : behaviour.infoTooltip()) tooltip.line(line);
        return tooltip
                .line(selected
                        ? Component.translatable("createfactorycontroller.gui.drag_to_relocate").withStyle(ChatFormatting.GRAY)
                        : Component.translatable("createfactorycontroller.gui.action_configure").withStyle(ChatFormatting.GRAY))
                .line(Component.translatable("createfactorycontroller.gui.action_remove_component")
                        .withStyle(ChatFormatting.DARK_GRAY))
                .build();
    }

    @Override
    public boolean onClick(FactoryControllerScreen screen, ItemStack carried, double mouseX, double mouseY, int button) {
        if (!carried.isEmpty()) return false;
        screen.clearSelection();
        Minecraft.getInstance().setScreen(new RedstoneRequesterSettingsScreen(screen, behaviour.position()));
        return true;
    }

    @Override
    public void remove(FactoryControllerScreen screen) {
        screen.sendRemoveComponent(behaviour.position());
    }
}
