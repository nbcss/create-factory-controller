package io.github.nbcss.createfactorycontroller.content.gui.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.redstone.ManualRedstoneSourceBehaviour;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import io.github.nbcss.createfactorycontroller.content.gui.widget.InteractiveAreaWidget;
import io.github.nbcss.createfactorycontroller.content.gui.widget.VirtualManualSourceWidget;
import io.github.nbcss.createfactorycontroller.content.helper.TooltipBuilder;
import io.github.nbcss.createfactorycontroller.content.render.BatchedBlitter;
import io.github.nbcss.createfactorycontroller.content.render.TiledSpriteRenderer;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.minecraft.ChatFormatting;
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
public class ManualSourceSettingsScreen extends ComponentSettingsScreen<ManualRedstoneSourceBehaviour> {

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

    public ManualSourceSettingsScreen(FactoryControllerScreen controller, VirtualComponentPosition sourcePos) {
        super(controller, sourcePos, ManualRedstoneSourceBehaviour.class, Component.empty());
    }

    private static ResourceLocation sprite(String path) {
        return ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, path);
    }

    @Nullable
    private VirtualManualSourceWidget<?> widget() {
        return controller.componentWidgetAt(componentPos) instanceof VirtualManualSourceWidget<?> w ? w : null;
    }

    @Override
    protected void init() {
        super.init();
        centerPanel(PANEL_W, PANEL_H);

        addRenderableWidget(new InteractiveAreaWidget(hitboxX(), hitboxY(), HITBOX_SIZE, HITBOX_SIZE, this::iconTooltip)
            .onClick(button -> {
                VirtualManualSourceWidget<?> w = widget();
                if (button != 0 || w == null) return false;
                w.press(controller);
                return true;
            }));

        addRelocateButton(panelX + 7, panelY + BUTTON_Y);
        addConnectionButton(panelX + 29, panelY + BUTTON_Y);
        addConfirmButton(panelX + PANEL_W - 25, panelY + BUTTON_Y);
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
        ManualRedstoneSourceBehaviour source = component();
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
    protected void renderPanel(@NotNull GuiGraphics gfx, ManualRedstoneSourceBehaviour source, int mouseX, int mouseY) {
        VirtualManualSourceWidget<?> w = widget();
        if (w == null) return;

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
                .render(gfx, panelX + PANEL_W + 12, panelY + PANEL_H - 10);
    }

    @Override
    protected void renderForeground(@NotNull GuiGraphics gfx, int mouseX, int mouseY, float partialTicks) {
        ManualRedstoneSourceBehaviour source = component();
        if (source != null) drawTitle(gfx, source.getName(), panelX + PANEL_W / 2, TITLE_COLOR);
        super.renderForeground(gfx, mouseX, mouseY, partialTicks);
    }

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

    @Override
    protected void containerTick() {
        super.containerTick();
        controller.updateHeldPress();
    }

    @Override
    public void removed() {
        controller.releaseHeldPress();
        super.removed();
    }
}
