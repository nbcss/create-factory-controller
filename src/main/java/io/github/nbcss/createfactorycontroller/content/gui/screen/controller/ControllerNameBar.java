package io.github.nbcss.createfactorycontroller.content.gui.screen.controller;

import com.simibubi.create.content.trains.station.NoShadowFontWrapper;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerMenu;
import io.github.nbcss.createfactorycontroller.content.gui.widget.ControllerScreenElement;
import io.github.nbcss.createfactorycontroller.content.helper.Rect2i;
import io.github.nbcss.createfactorycontroller.content.packet.RenameControllerPacket;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/** The board title: the controller's name, renamed in place by clicking it. */
public class ControllerNameBar implements ControllerScreenElement {
    // Edit-name cue drawn after the name when idle (indicator only).
    private static final ResourceLocation RENAME_ICON = ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/rename_button");
    private static final int RENAME_ICON_SIZE = 9;
    private static final int COLOR = 0x582424;

    private final FactoryControllerMenu menu;
    private final Consumer<EditBox> focus;
    @Nullable private EditBox box;
    @Nullable private Rect2i bounds;

    public ControllerNameBar(FactoryControllerMenu menu, Consumer<EditBox> focus) {
        this.menu = menu;
        this.focus = focus;
    }

    /** Rebuilds the field for the screen's new layout, keeping an in-progress edit. */
    public EditBox layout(Font font, int left, int top, int width) {
        String value = box != null ? box.getValue() : menu.controllerName;
        boolean focused = isFocused();
        box = new EditBox(new NoShadowFontWrapper(font), left + 10, top + 4, width - 20, 10, Component.empty());
        box.setMaxLength(FactoryControllerBlockEntity.MAX_NAME_LENGTH);
        box.setBordered(false);
        box.setTextColor(COLOR);
        box.setValue(value);
        box.setFocused(focused);
        return box;
    }

    public boolean isFocused() {
        return box != null && box.isFocused();
    }

    public void setAvailable(boolean available) {
        if (box == null) return;
        box.visible = box.active = available;
        if (!available) box.setFocused(false);
    }

    /** Drops any edit and shows the menu's name (the menu now describes another controller). */
    public void reset() {
        if (box == null) return;
        box.setFocused(false);
        box.setValue(menu.controllerName);
    }

    /** Sends the edited name to the server (if changed) and leaves edit mode. */
    public void commit() {
        if (box == null) return;
        box.setFocused(false);
        collapseSelection();
        String value = box.getValue().strip();
        if (value.equals(menu.controllerName)) return;
        menu.controllerName = value;
        PacketDistributor.sendToServer(new RenameControllerPacket(menu.controllerPos, value));
    }

    public void tick() {
        if (box != null && !box.isFocused()) collapseSelection();
    }

    private void collapseSelection() {
        box.setCursorPosition(box.getValue().length());
        box.setHighlightPos(box.getCursorPosition());
    }

    /** Draws the name centred in the title row; without a signal, the terminal's own name instead. */
    public void render(GuiGraphics graphics, Font font, int left, int top, int width, int mouseX, int mouseY,
                       float partialTick, boolean inOverlay) {
        if (!menu.hasSignal()) {
            bounds = null;
            Component title = Component.translatable("item.createfactorycontroller.controller_remote");
            graphics.drawString(font, title, left + width / 2 - font.width(title) / 2, top + 4, COLOR, false);
            return;
        }
        if (box == null) return;
        boolean blank = box.getValue().isBlank();
        String shown = !box.isFocused() && blank ? menu.controllerDisplayName().getString() : box.getValue();
        int textW = font.width(shown);
        int x = left + width / 2 - (textW + 10) / 2;
        box.setX(x);
        box.setWidth(Math.max(textW + (box.isFocused() ? 6 : 0), 1));
        bounds = Rect2i.fromXYWH(x, top, textW + 5 + RENAME_ICON_SIZE, 14);
        if (!box.isFocused()) box.moveCursorToStart(false);
        box.render(graphics, mouseX, mouseY, partialTick);
        if (box.isFocused()) return;
        if (blank) graphics.drawString(font, menu.controllerDisplayName(), x, box.getY(), COLOR, false);
        if (!inOverlay)
            graphics.blitSprite(RENAME_ICON, x + textW + 5, box.getY() + (font.lineHeight - RENAME_ICON_SIZE) / 2 - 1,
                    RENAME_ICON_SIZE, RENAME_ICON_SIZE);
    }

    @Override
    public boolean isMouseOver(double x, double y) {
        return bounds != null && bounds.contains((int) x, (int) y, Rect2i.Boundary.HALF_OPEN);
    }

    /** Clicking the name starts editing it with all text selected. */
    @Override
    public boolean clickAt(double x, double y, int button) {
        if (box == null) return false;
        boolean over = isMouseOver(x, y);
        if (!box.isFocused() && over) {
            box.setFocused(true);
            box.setCursorPosition(box.getValue().length());
            box.setHighlightPos(0);
            focus.accept(box);
            return true;
        }
        if (box.isFocused() && !over) commit();
        return false;
    }

    /** While editing: Enter commits, Escape reverts, and the field takes every other key. */
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!isFocused()) return false;
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            commit();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            box.setValue(menu.controllerName);
            box.setFocused(false);
            collapseSelection();
            return true;
        }
        return box.keyPressed(keyCode, scanCode, modifiers) || box.canConsumeInput();
    }
}
