package io.github.nbcss.createfactorycontroller.content.gui.screen.controller;

import io.github.nbcss.createfactorycontroller.content.gui.widget.GraphicButton;
import io.github.nbcss.createfactorycontroller.content.gui.widget.ControllerScreenElement;
import io.github.nbcss.createfactorycontroller.content.render.TiledSpriteRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;

import java.util.List;

import static io.github.nbcss.createfactorycontroller.content.gui.widget.GraphicButton.*;

public class ControllerToolbar implements ControllerScreenElement {
    private static final int BUTTON_W = 21, BUTTON_H = 22;

    private static final ResourceLocation BASE_SPRITE = ResourceLocation.fromNamespaceAndPath(
            "createfactorycontroller", "factory_controller/tool_bar/button_base");
    private static final ResourceLocation BASE_SPRITE_HOVERED = BASE_SPRITE.withSuffix("_hovered");
    private static final ResourceLocation BASE_SPRITE_PRESSED = BASE_SPRITE.withSuffix("_pressed");

    private final GraphicButton settings, load, save;
    private final List<GraphicButton> buttons;

    public ControllerToolbar(Runnable openSettings, Runnable openLibrary, Runnable openSave) {
        settings = button("settings", "createfactorycontroller.gui.controller_settings", openSettings);
        load = button("bp_open", "createfactorycontroller.gui.blueprint.load_blueprint", openLibrary);
        save = button("bp_save", "createfactorycontroller.gui.blueprint.save_blueprint", openSave);
        buttons = List.of(settings, load, save);
    }

    private static GraphicButton button(String sprite, String tooltip, Runnable action) {
        ResourceLocation icon = ResourceLocation.fromNamespaceAndPath(
                "createfactorycontroller", "factory_controller/tool_bar/" + sprite);
        return new GraphicButton(0, 0, BUTTON_W, BUTTON_H, () -> {
            action.run();
            return true;
        })
                .enableClickSound(true)
                .addGraphic(DISPLAY_NORMAL, (gfx, mouseX, mouseY, partialTick) ->
                        TiledSpriteRenderer.create(BASE_SPRITE).render(gfx, 0, 0, BUTTON_W, BUTTON_H))
                .addGraphic(DISPLAY_HOVER, (gfx, mouseX, mouseY, partialTick) ->
                        TiledSpriteRenderer.create(BASE_SPRITE_HOVERED).render(gfx, 0, 0, BUTTON_W, BUTTON_H))
                .addGraphic(DISPLAY_PRESS, (gfx, mouseX, mouseY, partialTick) ->
                        TiledSpriteRenderer.create(BASE_SPRITE_PRESSED).render(gfx, 0, 0, BUTTON_W, BUTTON_H))
                .addGraphic(DISPLAY_NORMAL, icon, 2, 2, 16, 16)
                .addGraphic(DISPLAY_HOVER | DISPLAY_PRESS, icon.withSuffix("_hovered"), 2, 2, 16, 16)
                .addTooltip(Component.translatable(tooltip));
    }

    /** Places the column with its right edge at {@code rightX}. */
    public void layout(int rightX, int y) {
        settings.setPosition(rightX - BUTTON_W, y);
        load.setPosition(rightX - BUTTON_W, y + BUTTON_H);
        save.setPosition(rightX - BUTTON_W, y + BUTTON_H);
    }

    public int x() {
        return settings.getX();
    }

    public int y() {
        return settings.getY();
    }

    /** The buttons, for the screen to register as widgets (they take their own clicks). */
    public List<GraphicButton> buttons() {
        return buttons;
    }

    public LayoutElement getBlueprintButton() {
        return save.visible ? save : load;
    }

    public void setSelecting(boolean selecting) {
        load.visible = !selecting;
        save.visible = selecting;
    }

    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        for (GraphicButton button : buttons) button.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isMouseOver(double x, double y) {
        return buttons.stream().anyMatch(button -> button.isMouseOver(x, y));
    }

    @Override
    public List<FormattedCharSequence> tooltipAt(double x, double y) {
        return buttons.stream().filter(button -> button.isMouseOver(x, y)).findFirst()
                .map(button -> button.tooltipAt(x, y)).orElse(List.of());
    }
}
