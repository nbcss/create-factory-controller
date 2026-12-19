package io.github.nbcss.createfactorycontroller.content.gui.screen;

import com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerMenu;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import io.github.nbcss.createfactorycontroller.content.gui.widget.PlayerInventoryWidget;
import io.github.nbcss.createfactorycontroller.content.gui.widget.TooltipIconButton;
import net.createmod.catnip.gui.element.ScreenElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

/** A panel opened over the controller board, which stays visible (and animated) behind it. */
@OnlyIn(Dist.CLIENT)
public abstract class ControllerOverlayScreen extends AbstractSimiContainerScreen<FactoryControllerMenu>
        implements PanelSyncListener {

    protected final FactoryControllerScreen controller;
    protected int panelX, panelY;

    protected ControllerOverlayScreen(FactoryControllerScreen controller, Component title) {
        super(controller.getMenu(), controller.getMenu().playerInventory(), title);
        this.controller = controller;
    }

    @Override
    protected void init() {
        setWindowSize(controller.guiWidth(), controller.guiHeight());
        setWindowOffset(0, 0);
        super.init();
        menu.hideSlots();
    }

    protected void centerPanel(int panelWidth, int panelHeight) {
        panelX = leftPos + (imageWidth - panelWidth) / 2;
        panelY = topPos + (imageHeight - panelHeight) / 2;
    }

    /** Shows the player inventory at the given position, slots included. */
    protected void addPlayerInventory(int x, int y) {
        addRenderableOnly(new PlayerInventoryWidget(x, y, font, playerInventoryTitle));
        menu.repositionSlots(x + PlayerInventoryWidget.SLOT_LEFT - leftPos,
                y + PlayerInventoryWidget.HOTBAR_Y - topPos, true);
    }

    protected TooltipIconButton addIconButton(int x, int y, ScreenElement icon, Runnable onClick) {
        TooltipIconButton button = new TooltipIconButton(x, y, icon);
        button.withCallback(onClick);
        return addRenderableWidget(button);
    }

    @Override
    protected final void renderBg(@NotNull GuiGraphics gfx, float partialTick, int mouseX, int mouseY) {
        controller.renderBoard(gfx, -1, -1, partialTick, true);
        renderPanel(gfx, partialTick, mouseX, mouseY);
    }

    /** Draws everything beneath the registered widgets, and updates their state for this frame. */
    protected abstract void renderPanel(@NotNull GuiGraphics gfx, float partialTick, int mouseX, int mouseY);

    protected void drawTitle(GuiGraphics gfx, Component title, int centerX, int color) {
        gfx.drawString(font, title, centerX - font.width(title) / 2, panelY + 4, color, false);
    }

    /** Vanilla's container screen never passes drags on to its widgets. */
    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0 && isDragging() && getFocused() != null
                && getFocused().mouseDragged(mouseX, mouseY, button, dragX, dragY)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public void onPanelSync() {
        controller.onPanelSync();
    }

    @Override
    public FactoryControllerScreen boardScreen() {
        return controller;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        controller.tickComponentWidgets();
    }

    @Override
    public void resize(@NotNull Minecraft minecraft, int width, int height) {
        controller.resize(minecraft, width, height);
        super.resize(minecraft, width, height);
    }

    /** Returns to the board without closing the shared container. */
    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(controller);
    }
}
