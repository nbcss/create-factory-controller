package io.github.nbcss.createfactorycontroller.content.gui.screen;

import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import io.github.nbcss.createfactorycontroller.content.gui.widget.TooltipIconButton;
import io.github.nbcss.createfactorycontroller.content.helper.Rect2i;
import io.github.nbcss.createfactorycontroller.content.packet.RenameComponentPacket;
import io.github.nbcss.createfactorycontroller.content.render.TinyButtonHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** Settings of one board component; returns to the board once that component is gone. */
@OnlyIn(Dist.CLIENT)
public abstract class ComponentSettingsScreen<T extends VirtualComponentBehaviour> extends ControllerOverlayScreen {

    /** TODO temp stop rename feature from activate in screen, I will enable it in 1.4.0 update */
    private static final boolean RENAME_ENABLED = false;
    private static final ResourceLocation PEN_SPRITE =
            ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "tiny_button/rename");
    private static final ResourceLocation PEN_HIGHLIGHT_SPRITE = PEN_SPRITE.withSuffix("_highlight");
    private static final int PEN_SIZE = 9, PEN_W = RENAME_ENABLED ? PEN_SIZE + 5 : 0;

    protected final VirtualComponentPosition componentPos;
    private final Class<T> componentType;

    /** x offsets are from {@link #panelX}, which some screens move while open. */
    private record ScreenTitle(int centerX, int left, int right, int color, String palette) {}

    @Nullable private ScreenTitle screenTitle;
    /** Live only while renaming: JEI finds this field by reflection, and focuses it whenever its own search closes. */
    @Nullable private EditBox renameBox;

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

    // ── Title ────────────────────────────────────────────────────────────────

    /** Adds the title that renames the component when clicked: centred on {@code centerX} unless that leaves
     *  [{@code left}, {@code right}), all relative to the panel. */
    protected void addRenameableTitle(int centerX, int left, int right, int color, String palette) {
        this.screenTitle = new ScreenTitle(centerX, left, right, color, palette);
    }

    private Component shownTitle(T component) {
        if (!component.getCustomName().isEmpty()) return Component.literal(component.getCustomName());
        return title.getString().isEmpty() ? component.getName() : title;
    }

    /** The title and pen's place for a text this wide. */
    private Rect2i titleBounds(ScreenTitle slot, int textWidth) {
        int width = Math.min(textWidth + PEN_W, slot.right - slot.left);
        int x = Math.clamp(slot.centerX - width / 2, slot.left, slot.right - width);
        return Rect2i.fromXYWH(panelX + x, panelY, width, 14);
    }

    @Override
    protected void renderForeground(@NotNull GuiGraphics gfx, int mouseX, int mouseY, float partialTicks) {
        T component = component();
        if (screenTitle != null && component != null) {
            if (renameBox != null) {
                placeRenameBox(screenTitle, renameBox);
                renameBox.render(gfx, mouseX, mouseY, partialTicks);
            } else renderTitle(gfx, screenTitle, component, mouseX, mouseY);
        }
        super.renderForeground(gfx, mouseX, mouseY, partialTicks);
    }

    private void renderTitle(GuiGraphics gfx, ScreenTitle slot, T component, int mouseX, int mouseY) {
        Component text = shownTitle(component);
        Rect2i bounds = titleBounds(slot, font.width(text));
        int textWidth = bounds.w() - PEN_W;
        boolean hovered = bounds.contains(mouseX, mouseY, Rect2i.Boundary.HALF_OPEN);
        gfx.drawString(font, Language.getInstance().getVisualOrder(font.ellipsize(text, textWidth)),
                bounds.x(), panelY + 4, slot.color, false);
        if (hovered && font.width(text) > textWidth) setTooltipForNextRenderPass(text);
        if (!RENAME_ENABLED || !component.canRename()) return;
        int x = bounds.maxX() - PEN_SIZE, y = panelY + 3;
        TinyButtonHelper.ColorPalette palette = TinyButtonHelper.getColorPalette(slot.palette);
        gfx.blitSprite(TinyButtonHelper.getBaseSprite(slot.palette), x, y, PEN_SIZE, PEN_SIZE);
        if (hovered) gfx.fill(x + 1, y + 1, x + 8, y + 8, 0x44FFFFFF);
        blitTinted(gfx, PEN_SPRITE, palette.fgColor(), x + 2, y + 2);
        blitTinted(gfx, PEN_HIGHLIGHT_SPRITE, palette.highlightColor(), x + 2, y + 2);
    }

    private static void blitTinted(GuiGraphics gfx, ResourceLocation sprite, int color, int x, int y) {
        gfx.setColor((color >> 16 & 0xFF) / 255f, (color >> 8 & 0xFF) / 255f, (color & 0xFF) / 255f, 1);
        gfx.blitSprite(sprite, x, y, 5, 5);
        gfx.setColor(1, 1, 1, 1);
    }

    private void placeRenameBox(ScreenTitle slot, EditBox box) {
        box.setPosition(titleBounds(slot, font.width(box.getValue())).x(), panelY + 4);
    }

    private void beginRename(ScreenTitle slot, T component) {
        // As wide as the slot, less the trailing cursor: a box fitted to its text would scroll as the text grows.
        renameBox = new EditBox(font, 0, 0, slot.right - slot.left - 6, 10, Component.empty()) {
            /** JEI may hand focus back to a box that is already gone. */
            @Override
            public void setFocused(boolean focused) {
                super.setFocused(focused && renameBox == this);
            }
        };
        renameBox.setMaxLength(FactoryControllerBlockEntity.MAX_NAME_LENGTH);
        renameBox.setBordered(false);
        renameBox.setTextColor(slot.color);
        renameBox.setTextShadow(false);
        renameBox.setValue(component.getCustomName());
        renameBox.setHighlightPos(0);
        placeRenameBox(slot, renameBox);
        addWidget(renameBox);
        setFocused(renameBox);
    }

    private void finishRename(boolean save) {
        if (renameBox == null) return;
        EditBox box = renameBox;
        renameBox = null;
        if (getFocused() == box) setFocused(null);
        removeWidget(box);
        T component = component();
        String name = box.getValue().strip();
        if (!save || component == null || !component.canRename() || name.equals(component.getCustomName())) return;
        component.setCustomName(name);
        menu.send(new RenameComponentPacket(menu.controllerPos, componentPos, name));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (renameBox != null && !renameBox.isMouseOver(mouseX, mouseY)) finishRename(true);
        T component = component();
        if (RENAME_ENABLED && renameBox == null && screenTitle != null && component != null && component.canRename()
                && titleBounds(screenTitle, font.width(shownTitle(component)))
                        .contains(mouseX, mouseY, Rect2i.Boundary.HALF_OPEN)) {
            beginRename(screenTitle, component);
            if (button == 1) renameBox.setValue("");
            return true;
        }
        if (button == 1 && renameBox != null) {
            renameBox.setValue("");
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** While renaming: Enter saves, Escape reverts, and the box takes every other key. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (renameBox == null || !renameBox.isFocused()) return super.keyPressed(keyCode, scanCode, modifiers);
        switch (keyCode) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> finishRename(true);
            case GLFW.GLFW_KEY_ESCAPE -> finishRename(false);
            default -> renameBox.keyPressed(keyCode, scanCode, modifiers);
        }
        return true;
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
    protected void init() {
        finishRename(true);
        super.init();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        // Polled: Create's getFocused() drops and restores the focus on every call, so losing it isn't an event.
        if (renameBox != null && !renameBox.isFocused()) finishRename(true);
        if (component() == null) Minecraft.getInstance().setScreen(controller);
    }

    @Override
    public void onClose() {
        commit();
        super.onClose();
    }

    @Override
    public void removed() {
        finishRename(true);
        ScreenSounds.panelClose();
        super.removed();
    }
}
