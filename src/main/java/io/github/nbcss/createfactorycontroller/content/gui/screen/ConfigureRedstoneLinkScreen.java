package io.github.nbcss.createfactorycontroller.content.gui.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.simibubi.create.AllBlocks;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.compat.viewer.IngredientDropTarget;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.VirtualRedstoneLinkBehaviour;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import io.github.nbcss.createfactorycontroller.content.gui.widget.HelpButton;
import io.github.nbcss.createfactorycontroller.content.gui.widget.InteractiveAreaWidget;
import io.github.nbcss.createfactorycontroller.content.gui.widget.TooltipIconButton;
import io.github.nbcss.createfactorycontroller.content.helper.TooltipBuilder;
import io.github.nbcss.createfactorycontroller.content.packet.ConfigureRedstoneLinkPacket;
import io.github.nbcss.createfactorycontroller.content.gui.widget.PlayerInventoryWidget;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Full-configuration overlay for a Redstone Link component.
 */
@OnlyIn(Dist.CLIENT)
@IPNIgnore
public class ConfigureRedstoneLinkScreen extends ComponentSettingsScreen<VirtualRedstoneLinkBehaviour>
        implements IngredientDropTarget {

    private static final ResourceLocation PANEL_TEX =
        ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "textures/gui/redstone_link.png");
    private static final int PANEL_W = 200, PANEL_H = 103;

    // Mode-button sprites.
    private static final ResourceLocation WIRELESS_TRANSMIT =
        ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "icons/wireless_transmit");
    private static final ResourceLocation WIRELESS_RECEIVE =
        ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "icons/wireless_receive");

    // Frequency slots (panel-relative), stacked red-over-blue; items drawn 16×16 at slot+1.
    private static final int RED_X = 87, RED_Y = 26, BLUE_X = 87, BLUE_Y = 44, SLOT = 18;

    // Staged config (committed on close).
    private ItemStack red = ItemStack.EMPTY;
    private ItemStack blue = ItemStack.EMPTY;
    private boolean receive = false;
    private ItemStack sentRed, sentBlue;
    private boolean sentReceive;

    private TooltipIconButton sendButton, receiveButton;
    private InteractiveAreaWidget redArea, blueArea;

    public ConfigureRedstoneLinkScreen(FactoryControllerScreen controller, VirtualComponentPosition linkPos) {
        super(controller, linkPos, VirtualRedstoneLinkBehaviour.class, AllBlocks.REDSTONE_LINK.get().getName());
        VirtualRedstoneLinkBehaviour link = component();
        if (link != null) {
            red = link.redFreq.copy();
            blue = link.blueFreq.copy();
            receive = link.receive;
        }
        sentRed = red;
        sentBlue = blue;
        sentReceive = receive;
    }

    @Override
    protected void init() {
        super.init();
        centerPanel(PANEL_W, PANEL_H + 6 + PlayerInventoryWidget.HEIGHT);
        addPlayerInventory(panelX + (PANEL_W - PlayerInventoryWidget.WIDTH) / 2, panelY + PANEL_H + 6);

        addRelocateButton(panelX + 8, panelY + 79);
        addConnectionButton(panelX + 30, panelY + 79);
        sendButton = modeButton(panelX + 120, false, WIRELESS_TRANSMIT, "createfactorycontroller.gui.redstone_link.send_mode");
        receiveButton = modeButton(panelX + 138, true, WIRELESS_RECEIVE, "createfactorycontroller.gui.redstone_link.receive_mode");
        addConfirmButton(panelX + 167, panelY + 79);

        addRenderableWidget(new HelpButton(panelX + PANEL_W - HelpButton.WIDTH - 13, panelY + 3,
                "andesite", "redstone-link.html"));

        redArea = addRenderableWidget(new InteractiveAreaWidget(
                panelX + RED_X, panelY + RED_Y, SLOT, SLOT,
                () -> red.isEmpty()
                        ? freqEmptyTooltip(1)
                        : TooltipBuilder.of(font).lines(getTooltipFromItem(Minecraft.getInstance(), red)).build())
                .onClick(button -> {
                    if (button != 0 && button != 1) return true;
                    ItemStack carried = menu.getCarried();
                    red = carried.isEmpty() ? ItemStack.EMPTY : carried.copyWithCount(1);
                    return true;
                }));
        blueArea = addRenderableWidget(new InteractiveAreaWidget(
                panelX + BLUE_X, panelY + BLUE_Y, SLOT, SLOT,
                () -> blue.isEmpty()
                        ? freqEmptyTooltip(2)
                        : TooltipBuilder.of(font).lines(getTooltipFromItem(Minecraft.getInstance(), blue)).build())
                .onClick(button -> {
                    if (button != 0 && button != 1) return true;
                    ItemStack carried = menu.getCarried();
                    blue = carried.isEmpty() ? ItemStack.EMPTY : carried.copyWithCount(1);
                    return true;
                }));
    }

    private TooltipIconButton modeButton(int x, boolean receiveMode, ResourceLocation sprite, String tooltipKey) {
        TooltipIconButton button = addIconButton(x, panelY + 79,
                (gfx, ix, iy) -> gfx.blitSprite(sprite, ix, iy, 16, 16), () -> {
                    receive = receiveMode;   // staged
                    ScreenSounds.click();
                });
        button.setToolTip(Component.translatable(tooltipKey).withStyle(ChatFormatting.WHITE));
        return button;
    }

    @Override
    public List<net.minecraft.client.renderer.Rect2i> getExtraAreas() {
        return List.of(new net.minecraft.client.renderer.Rect2i(panelX + 195, panelY + 76, 50, 18));
    }

    // ── Render ───────────────────────────────────────────────────────────────

    @Override
    protected void renderPanel(@NotNull GuiGraphics gfx, VirtualRedstoneLinkBehaviour link, int mouseX, int mouseY) {
        RenderSystem.enableBlend();
        gfx.blit(PANEL_TEX, panelX, panelY, 0, 0, PANEL_W, PANEL_H, PANEL_W, PANEL_H);

        // Redstone Link Model
        GuiGameElement.of(AllBlocks.REDSTONE_LINK.asStack()).scale(3.0).at(0, 0, 100)
                .render(gfx, panelX + 203, panelY + 60);

        // Frequency item icons + hover highlight.
        gfx.renderItem(red, panelX + RED_X + 1, panelY + RED_Y + 1);
        gfx.renderItem(blue, panelX + BLUE_X + 1, panelY + BLUE_Y + 1);
        if (redArea.isMouseOver(mouseX, mouseY)) highlight(gfx, panelX + RED_X + 1, panelY + RED_Y + 1);
        if (blueArea.isMouseOver(mouseX, mouseY)) highlight(gfx, panelX + BLUE_X + 1, panelY + BLUE_Y + 1);

        gfx.flush();
        RenderSystem.clear(256, Minecraft.ON_OSX);

        sendButton.green = !receive;
        receiveButton.green = receive;
    }

    /** A frequency icon on its colour, as the panel's slots show it. */
    public static void renderFrequency(GuiGraphics gfx, int x, int y, ItemStack stack, boolean red) {
        gfx.blit(PANEL_TEX, x, y, (red ? RED_X : BLUE_X) + 1, (red ? RED_Y : BLUE_Y) + 1, 16, 16, PANEL_W, PANEL_H);
        gfx.renderItem(stack, x, y);
    }

    private static void highlight(GuiGraphics gfx, int x, int y) {
        gfx.fill(x, y, x + 16, y + 16, 0x80FFFFFF);
    }

    @Override
    protected void renderForeground(@NotNull GuiGraphics gfx, int mouseX, int mouseY, float partialTicks) {
        drawTitle(gfx, title, panelX + PANEL_W / 2, 0x3D3C48);
        super.renderForeground(gfx, mouseX, mouseY, partialTicks);
    }

    // ── Frequency slots ────────────────────────────────────────────────────────

    /** Empty-slot hint for the given 1-indexed frequency: colored "Freq #N" + gray "Click with item to set". */
    private List<FormattedCharSequence> freqEmptyTooltip(int index) {
        ChatFormatting color = index == 1 ? ChatFormatting.RED : ChatFormatting.BLUE;
        return TooltipBuilder.of(font)
                .line(Component.translatable("createfactorycontroller.gui.redstone_link.freq_index", index)
                        .withStyle(color))
                .line(Component.translatable("createfactorycontroller.gui.redstone_link.freq_tip")
                        .withStyle(ChatFormatting.GRAY))
                .build();
    }

    /** Frequencies are plain items, so nothing else is accepted. */
    @Override
    public List<Target> dropTargets(Object ingredient) {
        if (!(ingredient instanceof ItemStack stack) || stack.isEmpty()) return List.of();
        return List.of(
                new Target(new net.minecraft.client.renderer.Rect2i(panelX + RED_X + 1, panelY + RED_Y + 1, 16, 16),
                        () -> red = stack.copyWithCount(1)),
                new Target(new net.minecraft.client.renderer.Rect2i(panelX + BLUE_X + 1, panelY + BLUE_Y + 1, 16, 16),
                        () -> blue = stack.copyWithCount(1)));
    }

    @Override
    protected void slotClicked(@Nullable Slot slot, int slotId, int mouseButton, @NotNull ClickType type) {
        if (type == ClickType.QUICK_MOVE && slot != null && slot.hasItem()) {
            ItemStack freq = slot.getItem().copyWithCount(1);
            if (red.isEmpty()) red = freq;
            else if (blue.isEmpty()) blue = freq;
            return;
        }
        super.slotClicked(slot, slotId, mouseButton, type);
    }

    // ── Commit / close ─────────────────────────────────────────────────────────

    @Override
    public void removed() {
        commit();
        super.removed();
    }

    @Override
    protected void commit() {
        if (receive == sentReceive && ItemStack.matches(red, sentRed) && ItemStack.matches(blue, sentBlue)) return;
        sentRed = red;
        sentBlue = blue;
        sentReceive = receive;
        menu.send(new ConfigureRedstoneLinkPacket(menu.controllerPos, componentPos, receive, red, blue));
    }
}
