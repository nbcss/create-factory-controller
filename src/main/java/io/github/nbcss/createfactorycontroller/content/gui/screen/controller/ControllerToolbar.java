package io.github.nbcss.createfactorycontroller.content.gui.screen.controller;

import io.github.nbcss.createfactorycontroller.content.gui.widget.GraphicButton;
import io.github.nbcss.createfactorycontroller.content.gui.widget.ControllerScreenElement;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

public class ControllerToolbar implements ControllerScreenElement {
    private static final int BUTTON_W = 23, BUTTON_H = 24;

    private final GraphicButton settings, load, save;
    private final List<GraphicButton> buttons;

    public ControllerToolbar(Runnable openSettings, Runnable openLibrary, Runnable openSave) {
        settings = button("settings", "createfactorycontroller.gui.controller_settings", openSettings);
        load = button("bp_open", "createfactorycontroller.gui.blueprint.load_blueprint", openLibrary);
        save = button("bp_save", "createfactorycontroller.gui.blueprint.save_blueprint", openSave);
        buttons = List.of(settings, load, save);
    }

    private static GraphicButton button(String sprite, String tooltip, Runnable action) {
        ResourceLocation normal = ResourceLocation.fromNamespaceAndPath("createfactorycontroller",
                "factory_controller/tool_bar/" + sprite);
        return new GraphicButton(0, 0, BUTTON_W, BUTTON_H, () -> {
            action.run();
            return true;
        })
                .enableClickSound(true)
                .addGraphic(GraphicButton.DISPLAY_NORMAL, normal)
                .addGraphic(GraphicButton.DISPLAY_HOVER | GraphicButton.DISPLAY_PRESS, normal.withSuffix("_hover"))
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
