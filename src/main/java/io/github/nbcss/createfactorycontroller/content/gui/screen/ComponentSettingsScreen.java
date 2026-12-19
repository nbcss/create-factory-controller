package io.github.nbcss.createfactorycontroller.content.gui.screen;

import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import io.github.nbcss.createfactorycontroller.content.gui.widget.TooltipIconButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Settings of one board component; returns to the board once that component is gone. */
@OnlyIn(Dist.CLIENT)
public abstract class ComponentSettingsScreen<T extends VirtualComponentBehaviour> extends ControllerOverlayScreen {

    protected final VirtualComponentPosition componentPos;
    private final Class<T> componentType;

    protected ComponentSettingsScreen(FactoryControllerScreen controller, VirtualComponentPosition componentPos,
                                      Class<T> componentType, Component title) {
        super(controller, title);
        this.componentPos = componentPos;
        this.componentType = componentType;
        ScreenSounds.panelOpen();
    }

    /** The live component: each sync may replace the instance. */
    @Nullable
    protected T component() {
        VirtualComponentBehaviour component = menu.componentAt(componentPos);
        return componentType.isInstance(component) ? componentType.cast(component) : null;
    }

    /** Sends the staged edits; called whenever the player leaves through a button or Escape. */
    protected void commit() {}

    protected TooltipIconButton addRelocateButton(int x, int y) {
        TooltipIconButton button = addIconButton(x, y, AllIcons.I_MOVE_GAUGE, () -> {
            commit();
            controller.beginRelocateMode(componentPos);
            Minecraft.getInstance().setScreen(controller);
        });
        button.setToolTip(Component.translatable("createfactorycontroller.gui.action_relocate"));
        return button;
    }

    protected TooltipIconButton addConnectionButton(int x, int y) {
        TooltipIconButton button = addIconButton(x, y, AllIcons.I_ADD, () -> {
            commit();
            controller.beginConnectionMode(componentPos);
            Minecraft.getInstance().setScreen(controller);
        });
        button.setToolTip(CreateLang.translate("gui.factory_panel.connect_input").component());
        return button;
    }

    protected TooltipIconButton addConfirmButton(int x, int y) {
        TooltipIconButton button = addIconButton(x, y, AllIcons.I_CONFIRM, this::onClose);
        button.setToolTip(CreateLang.translate("gui.factory_panel.save_and_close").component());
        return button;
    }

    @Override
    protected final void renderPanel(@NotNull GuiGraphics gfx, float partialTick, int mouseX, int mouseY) {
        T component = component();
        if (component != null) renderPanel(gfx, component, mouseX, mouseY);
    }

    protected abstract void renderPanel(@NotNull GuiGraphics gfx, T component, int mouseX, int mouseY);

    @Override
    protected void containerTick() {
        super.containerTick();
        if (component() == null) Minecraft.getInstance().setScreen(controller);
    }

    @Override
    public void onClose() {
        commit();
        super.onClose();
    }

    @Override
    public void removed() {
        ScreenSounds.panelClose();
        super.removed();
    }
}
