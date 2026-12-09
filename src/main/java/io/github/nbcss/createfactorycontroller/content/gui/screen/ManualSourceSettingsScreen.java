package io.github.nbcss.createfactorycontroller.content.gui.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerMenu;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.redstone.ManualRedstoneSourceBehaviour;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import io.github.nbcss.createfactorycontroller.content.gui.widget.InteractiveAreaWidget;
import io.github.nbcss.createfactorycontroller.content.gui.widget.TooltipIconButton;
import io.github.nbcss.createfactorycontroller.content.gui.widget.VirtualManualSourceWidget;
import io.github.nbcss.createfactorycontroller.content.helper.TooltipBuilder;
import io.github.nbcss.createfactorycontroller.content.render.BatchedBlitter;
import io.github.nbcss.createfactorycontroller.content.render.TiledSpriteRenderer;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Overlay for a Lever / Stone Button
 */
@OnlyIn(Dist.CLIENT)
@IPNIgnore
public class ManualSourceSettingsScreen extends AbstractSimiContainerScreen<FactoryControllerMenu>
        implements PanelSyncListener {

    private static final ResourceLocation FRAME = sprite("lever_button/frame");
    private static final ResourceLocation BOTTOM_BAR = sprite("common/bottom_bar");
    private static final ResourceLocation BOTTOM_BAR_VDIV = sprite("common/bottom_bar_vdiv");
    private static final ResourceLocation BOTTOM_BAR_POINTER_RIGHT = sprite("common/bottom_bar_pointer_right");

    private static final int PANEL_W = 110, PANEL_H = 79;
    private static final int HEADER_H = 16, BOTTOM_H = 30, BOTTOM_CLOSE_GROUP_W = 32;
    private static final int POINTER_W = 11, POINTER_H = 18;
    private static final int ICON_SIZE = 32;
    private static final int HITBOX_SIZE = ICON_SIZE * 3 / 4, HITBOX_INSET = (ICON_SIZE - HITBOX_SIZE) / 2;
    private static final int BUTTON_Y = PANEL_H - 24;
    private static final int TITLE_COLOR = 0x404040;

    private final FactoryControllerScreen controller;
    private final VirtualComponentPosition sourcePos;

    private int panelX, panelY;
    private TooltipIconButton relocateButton, addConnectionButton, confirmButton;

    public ManualSourceSettingsScreen(FactoryControllerScreen controller, VirtualComponentPosition sourcePos) {
        super(controller.getMenu(), Minecraft.getInstance().player.getInventory(), Component.empty());
        this.controller = controller;
        this.sourcePos = sourcePos;
        ScreenSounds.panelOpen();
    }

    private static ResourceLocation sprite(String path) {
        return ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, path);
    }

    @Nullable
    private ManualRedstoneSourceBehaviour source() {
        return menu.componentAt(sourcePos) instanceof ManualRedstoneSourceBehaviour s ? s : null;
    }

    @Nullable
    private VirtualManualSourceWidget<?> widget() {
        return controller.componentWidgetAt(sourcePos) instanceof VirtualManualSourceWidget<?> w ? w : null;
    }

    @Override
    protected void init() {
        setWindowSize(controller.guiWidth(), controller.guiHeight());
        setWindowOffset(0, 0);
        super.init();

        panelX = leftPos + (imageWidth - PANEL_W) / 2;
        panelY = topPos + (imageHeight - PANEL_H) / 2;
        menu.repositionSlots(-2000, -2000, false);

        addRenderableWidget(new InteractiveAreaWidget(hitboxX(), hitboxY(), HITBOX_SIZE, HITBOX_SIZE, this::iconTooltip)
            .onClick(button -> {
                VirtualManualSourceWidget<?> w = widget();
                if (button != 0 || w == null) return false;
                w.press(controller);
                return true;
            }));

        relocateButton = new TooltipIconButton(panelX + 7, panelY + BUTTON_Y, AllIcons.I_MOVE_GAUGE);
        relocateButton.withCallback(() -> { controller.beginRelocateMode(sourcePos); Minecraft.getInstance().setScreen(controller); });
        relocateButton.setToolTip(Component.translatable("createfactorycontroller.gui.action_relocate"));
        addWidget(relocateButton);

        addConnectionButton = new TooltipIconButton(panelX + 29, panelY + BUTTON_Y, AllIcons.I_ADD);
        addConnectionButton.withCallback(() -> { controller.beginConnectionMode(sourcePos); Minecraft.getInstance().setScreen(controller); });
        addConnectionButton.setToolTip(CreateLang.translate("gui.factory_panel.connect_input").component());
        addWidget(addConnectionButton);

        confirmButton = new TooltipIconButton(panelX + PANEL_W - 25, panelY + BUTTON_Y, AllIcons.I_CONFIRM);
        confirmButton.withCallback(() -> Minecraft.getInstance().setScreen(controller));
        confirmButton.setToolTip(CreateLang.translate("gui.factory_panel.save_and_close").component());
        addWidget(confirmButton);
    }

    private int iconX() { return panelX + (PANEL_W - ICON_SIZE) / 2; }
    private int iconY() { return panelY + HEADER_H; }
    private int hitboxX() { return iconX() + HITBOX_INSET; }
    private int hitboxY() { return iconY() + HITBOX_INSET; }

    private boolean isHitboxHovered(int mouseX, int mouseY) {
        int x = mouseX - hitboxX(), y = mouseY - hitboxY();
        return x >= 0 && x < HITBOX_SIZE && y >= 0 && y < HITBOX_SIZE;
    }

    private List<FormattedCharSequence> iconTooltip() {
        ManualRedstoneSourceBehaviour source = source();
        VirtualManualSourceWidget<?> w = widget();
        if (source == null || w == null) return List.of();
        return TooltipBuilder.of(font)
                .line(source.getName().copy().withColor(source.getColor()))
                .line(source.stateLine())
                .line(w.actionHint().copy().withStyle(ChatFormatting.GRAY))
                .build();
    }

    // ── Render ───────────────────────────────────────────────────────────────

    @Override
    protected void renderBg(@NotNull GuiGraphics gfx, float partialTick, int mouseX, int mouseY) {
        ManualRedstoneSourceBehaviour source = source();
        VirtualManualSourceWidget<?> w = widget();
        if (source == null || w == null) { Minecraft.getInstance().setScreen(controller); return; }   // removed externally
        controller.renderBoard(gfx, -1, -1, partialTick, true);

        int barY = panelY + PANEL_H - BOTTOM_H;
        TiledSpriteRenderer.create(FRAME).render(gfx, panelX, panelY, PANEL_W, PANEL_H - BOTTOM_H + 1);
        TiledSpriteRenderer.create(BOTTOM_BAR).render(gfx, panelX, barY, PANEL_W, BOTTOM_H);
        TiledSpriteRenderer.create(BOTTOM_BAR_VDIV)
                .render(gfx, panelX + PANEL_W - BOTTOM_CLOSE_GROUP_W + 1, barY, 2, BOTTOM_H);
        gfx.blitSprite(BOTTOM_BAR_POINTER_RIGHT,
                panelX + PANEL_W - 3, barY + (BOTTOM_H - POINTER_H) / 2, POINTER_W, POINTER_H);
        RenderSystem.enableBlend();
        
        if (isHitboxHovered(mouseX, mouseY)) {
            gfx.fill(hitboxX(), hitboxY(), hitboxX() + HITBOX_SIZE, hitboxY() + HITBOX_SIZE, 0x80FFFFFF);
            gfx.flush();
        }

        boolean powered = w.renderPowered();
        BatchedBlitter.forSprite(source.getTexture().withSuffix(powered ? "/front_on" : "/front_off"))
                .blit(gfx.bufferSource(), gfx.pose(), iconX(), iconY(), ICON_SIZE, ICON_SIZE);

        relocateButton.render(gfx, mouseX, mouseY, partialTick);
        addConnectionButton.render(gfx, mouseX, mouseY, partialTick);
        confirmButton.render(gfx, mouseX, mouseY, partialTick);

        renderModel(gfx, source, powered);
    }

    private void renderModel(GuiGraphics gfx, ManualRedstoneSourceBehaviour source, boolean powered) {
        if (!(source.getItem() instanceof BlockItem item)) return;
        BlockState state = item.getBlock().defaultBlockState();
        if (state.hasProperty(BlockStateProperties.ATTACH_FACE))
            state = state.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR);
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        if (state.hasProperty(BlockStateProperties.POWERED))
            state = state.setValue(BlockStateProperties.POWERED, powered);
        GuiGameElement.of(state).rotateBlock(30, 45, 0).scale(30).at(0, 0, 100)
                .render(gfx, panelX + PANEL_W + 12, panelY + PANEL_H - 16);
    }

    @Override
    protected void renderForeground(@NotNull GuiGraphics gfx, int mouseX, int mouseY, float partialTicks) {
        ManualRedstoneSourceBehaviour source = source();
        if (source != null) {
            Component title = source.getName();
            gfx.drawString(font, title, panelX + PANEL_W / 2 - font.width(title) / 2, panelY + 4, TITLE_COLOR, false);
        }
        super.renderForeground(gfx, mouseX, mouseY, partialTicks);
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics gfx, int mouseX, int mouseY) {}

    @Override
    public List<Rect2i> getExtraAreas() {
        return List.of(new Rect2i(panelX + PANEL_W, panelY + PANEL_H - 35, 45, 35));
    }

    // ── Held press (button) ──────────────────────────────────────────────────
    // The hold lives on the board screen, whose own release paths don't run while this overlay is open.

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && controller.heldPress() != null) {
            controller.releaseHeldPress();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    // ── Overlay plumbing ─────────────────────────────────────────────────────

    @Override public void onPanelSync() { controller.onPanelSync(); }
    @Override public FactoryControllerScreen boardScreen() { return controller; }

    @Override
    protected void containerTick() {
        super.containerTick();
        controller.updateHeldPress();
        controller.tickComponentWidgets();
    }

    @Override
    public void resize(@NotNull Minecraft minecraft, int width, int height) {
        controller.resize(minecraft, width, height);
        super.resize(minecraft, width, height);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(controller);
    }

    @Override
    public void removed() {
        controller.releaseHeldPress();
        ScreenSounds.panelClose();
        super.removed();
    }
}
