package io.github.nbcss.createfactorycontroller.content.gui.widget;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.nbcss.createfactorycontroller.content.helper.TooltipBuilder;
import io.github.nbcss.createfactorycontroller.content.render.TiledSpriteRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * A button with custom graphics: Each graphic layer a sprite or a solid color, drawn on normal state or hover.
 * Each layer on top of previous layers.
 */
@OnlyIn(Dist.CLIENT)
public class GraphicButton extends AbstractWidget implements ControllerScreenElement {

    public static final int DISPLAY_NORMAL = 0b001;
    public static final int DISPLAY_HOVER = 0b010;
    public static final int DISPLAY_PRESS = 0b100;
    public static final int DISPLAY_ALL = 0b111;

    private record GraphicLayer(
            int displayedState,
            Renderable renderable
    ) {}

    private final ArrayList<GraphicLayer> graphicLayers = new ArrayList<>();
    private final Supplier<Boolean> onClick;
    private boolean clickSoundEnabled;
    protected final TooltipBuilder tooltip;

    public GraphicButton(int x, int y, int width, int height, Supplier<Boolean> onClick) {
        super(x, y, width, height, Component.empty());
        this.onClick = onClick;
        tooltip = TooltipBuilder.of(Minecraft.getInstance().font);
    }

    public GraphicButton addTooltip(@Nullable Component tooltip) {
        this.tooltip.line(tooltip);
        return this;
    }

    @Override
    public List<FormattedCharSequence> tooltipAt(double x, double y) {
        return tooltip.build();
    }

    public GraphicButton addGraphic(int displayedState, Renderable renderable) {
        graphicLayers.add(new GraphicLayer(displayedState, renderable));
        return this;
    }

    public GraphicButton addGraphic(int displayedState, ResourceLocation resource, int color, int x, int y, int w, int h) {
        int wrappedColor = wrapOpaqueColor(color);
        return addGraphic(displayedState, (@NotNull GuiGraphics gfx, int mouseX, int mouseY, float partialTick) -> {
            if (wrappedColor != 0xFFFFFFFF)
                gfx.setColor(
                        ((wrappedColor >> 16) & 0xFF) / 255f,
                        ((wrappedColor >> 8) & 0xFF) / 255f,
                        (wrappedColor & 0xFF) / 255f,
                        ((wrappedColor >> 24) & 0xFF) / 255f);
            gfx.blitSprite(resource, x, y, w, h);
            gfx.setColor(1f, 1f, 1f, 1f);
        });
    }
    public GraphicButton addGraphic(int displayedState, ResourceLocation resource, int x, int y, int w, int h) {
        return addGraphic(displayedState, resource, 0xFFFFFFFF, x, y, w, h);
    }
    public GraphicButton addGraphic(int displayedState, int color, int x, int y, int w, int h) {
        int wrappedColor = wrapOpaqueColor(color);
        return addGraphic(displayedState, (@NotNull GuiGraphics gfx, int mouseX, int mouseY, float partialTick) -> {
            gfx.fill(
                    x, y,
                    x + w, y + h,
                    wrappedColor);
        });
    }
    public GraphicButton addGraphic(int displayedState, ResourceLocation resource, int color) {
        return addGraphic(displayedState, resource, color, 0, 0, this.width, this.height);
    }
    public GraphicButton addGraphic(int displayedState, ResourceLocation resource) {
        return addGraphic(displayedState, resource, 0xFFFFFFFF, 0, 0, this.width, this.height);
    }
    public GraphicButton addGraphic(int displayedState, int color) {
        return addGraphic(displayedState, null, color, 0, 0, this.width, this.height);
    }

    public GraphicButton enableClickSound(boolean enabled) {
        clickSoundEnabled = enabled;
        return this;
    }

    private int wrapOpaqueColor(int color) {
        return color < (1 << 24) ? (0xFF << 24) | color : color;
    }

    @Override
    protected void renderWidget(@NotNull GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        var window = Minecraft.getInstance().getWindow().getWindow();
        boolean mousePressed = IntStream.rangeClosed(0, GLFW.GLFW_MOUSE_BUTTON_LAST)
                .filter(this::isValidClickButton)
                .anyMatch(button -> GLFW.glfwGetMouseButton(window, button) == GLFW.GLFW_PRESS);
        int currentState =
                mousePressed && clicked(mouseX, mouseY) ? DISPLAY_PRESS :
                isHovered() ? DISPLAY_HOVER : DISPLAY_NORMAL;
        RenderSystem.enableBlend();
        for (var layer : graphicLayers) {
            gfx.pose().pushPose();
            gfx.pose().translate(getX(), getY(), 0);
            if ((layer.displayedState & currentState) != 0) {
                layer.renderable.render(gfx, mouseX, mouseY, partialTick);
            }
            gfx.pose().popPose();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isValidClickButton(button) || !clicked(mouseX, mouseY)) return false;
        boolean handled = onClick.get();
        if (handled && clickSoundEnabled) playDownSound(Minecraft.getInstance().getSoundManager());
        return handled;
    }

    @Override
    protected void updateWidgetNarration(@NotNull NarrationElementOutput output) {}
}
