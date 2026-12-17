package io.github.nbcss.createfactorycontroller.content.gui.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen;
import com.simibubi.create.foundation.item.TooltipHelper;
import io.github.nbcss.createfactorycontroller.content.render.ResourceIconRenderer;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import com.simibubi.create.foundation.utility.CreateLang;
import net.createmod.catnip.lang.FontHelper;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerMenu;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.api.ResourceType;
import io.github.nbcss.createfactorycontroller.content.compat.fluids.FluidCompat;
import io.github.nbcss.createfactorycontroller.content.compat.viewer.IngredientDropTarget;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import io.github.nbcss.createfactorycontroller.content.gui.widget.HelpButton;
import io.github.nbcss.createfactorycontroller.content.gui.widget.InteractiveAreaWidget;
import io.github.nbcss.createfactorycontroller.content.gui.widget.TooltipIconButton;
import io.github.nbcss.createfactorycontroller.content.helper.TooltipBuilder;
import io.github.nbcss.createfactorycontroller.content.component.gauge.VirtualGaugeBehaviour;
import io.github.nbcss.createfactorycontroller.content.packet.GaugeSetItemPacket;
import net.createmod.catnip.gui.element.GuiGameElement;
import io.github.nbcss.createfactorycontroller.content.gui.widget.PlayerInventoryWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;

/**
 * Set-item configuration screen for a virtual gauge.
 */
@OnlyIn(Dist.CLIENT)
@IPNIgnore
public class SetItemScreen extends AbstractSimiContainerScreen<FactoryControllerMenu>
        implements PanelSyncListener, IngredientDropTarget {

    private static final int FILTER_SLOT_SIZE = 16;

    private final FactoryControllerScreen controller;
    private final VirtualComponentPosition gaugePos;
    private final VirtualGaugeBehaviour behaviour;
    private GaugeStyleData style = GaugeStyleData.DEFAULT;
    /** Staged filter copied into the gauge when the screen closes. */
    private ItemStack filter = ItemStack.EMPTY;

    private TooltipIconButton confirm;
    private TooltipIconButton relocateButton;
    /** Two-button mode toggle (an exact copy of Create's brass-filter respect/ignore-data buttons): respect
     *  vs ignore the filter item's NBT/data. Hidden entirely for a fluid filter. */
    private TooltipIconButton respectDataButton;
    private TooltipIconButton ignoreDataButton;
    private HelpButton helpButton;
    private InteractiveAreaWidget filterArea;
    /** Whether the gauge should monitor/consume the filter item ignoring its NBT/components. */
    private boolean ignoreData;
    // Tooltip text reused verbatim from Create's FilterScreen (same lang keys).
    private final Component respectDataName = CreateLang.translateDirect("gui.filter.respect_data");
    private final Component respectDataDesc = CreateLang.translateDirect("gui.filter.respect_data.description");
    private final Component ignoreDataName = CreateLang.translateDirect("gui.filter.ignore_data");
    private final Component ignoreDataDesc = CreateLang.translateDirect("gui.filter.ignore_data.description");
    private List<Rect2i> extraAreas = Collections.emptyList();

    private int panelX, panelY;
    private PlayerInventoryWidget inventoryPanel;


    public SetItemScreen(FactoryControllerScreen controller, VirtualGaugeBehaviour behaviour) {
        super(controller.getMenu(), Minecraft.getInstance().player.getInventory(),
              CreateLang.translate("gui.factory_panel.place_item_to_monitor").component());
        this.controller = controller;
        this.behaviour = behaviour;
        this.gaugePos = behaviour.position();
        this.ignoreData = false;
        /** Chime when the overlay opens — played client-side for this player only. */
        ScreenSounds.panelOpen();
    }

    @Override
    protected void init() {
        setWindowSize(controller.guiWidth(), controller.guiHeight());
        setWindowOffset(0, 0);
        super.init();

        style = GaugeStyleData.of(behaviour);

        AllGuiTextures bg = AllGuiTextures.FACTORY_GAUGE_SET_ITEM;
        int blockW = bg.getWidth();
        int blockH = bg.getHeight() + PlayerInventoryWidget.HEIGHT;
        panelX = leftPos + (imageWidth - blockW) / 2;
        panelY = topPos + (imageHeight - blockH) / 2;

        int invBgX = panelX + (blockW - PlayerInventoryWidget.WIDTH) / 2;
        int invBgY = panelY + bg.getHeight() + 6;
        int originX = invBgX + PlayerInventoryWidget.SLOT_LEFT - leftPos;  // slot grid origin
        int hotbarY = (invBgY + PlayerInventoryWidget.HOTBAR_Y) - topPos;  // hotbar row
        inventoryPanel = new PlayerInventoryWidget(invBgX, invBgY, font, playerInventoryTitle);

        menu.repositionSlots(originX, hotbarY, true);

        int buttonY = panelY + AllGuiTextures.FACTORY_GAUGE_SET_ITEM.getHeight() - 25;

        // why create's confirm button doesn't have tooltip here? it is inconsistent :/
        confirm = new TooltipIconButton(panelX + AllGuiTextures.FACTORY_GAUGE_SET_ITEM.getWidth() - 40,
                buttonY, AllIcons.I_CONFIRM);
        confirm.withCallback(this::returnToController);
        confirm.setToolTip(CreateLang.translate("gui.factory_panel.save_and_close").component());
        addWidget(confirm);

        relocateButton = new TooltipIconButton(panelX + 3, buttonY, AllIcons.I_MOVE_GAUGE);
        relocateButton.withCallback(() -> {
            menu.send(new GaugeSetItemPacket(
                    menu.controllerPos, gaugePos, filter.copy(), ignoreData));
            controller.beginRelocateMode(gaugePos);
            Minecraft.getInstance().setScreen(controller);
        });
        relocateButton.setToolTip(Component.translatable("createfactorycontroller.gui.action_relocate"));
        addWidget(relocateButton);

        // Respect-/ignore-data toggle
        int ignoreDataX = panelX + 97;
        respectDataButton = new TooltipIconButton(ignoreDataX, buttonY, AllIcons.I_RESPECT_NBT);
        respectDataButton.withCallback(() -> { ignoreData = false; updateIgnoreDataButtons(); });
        respectDataButton.withTooltip(() -> dataButtonTooltip(respectDataName, respectDataDesc));
        addWidget(respectDataButton);
        ignoreDataButton = new TooltipIconButton(ignoreDataX + 18, buttonY, AllIcons.I_IGNORE_NBT);
        ignoreDataButton.withCallback(() -> { ignoreData = true; updateIgnoreDataButtons(); });
        ignoreDataButton.withTooltip(() -> dataButtonTooltip(ignoreDataName, ignoreDataDesc));
        addWidget(ignoreDataButton);

        helpButton = new HelpButton(panelX + blockW - HelpButton.WIDTH - 20, panelY + 3,
                style.helpPalette(), "factory-gauge.html");
        addWidget(helpButton);
        filterArea = addRenderableWidget(new InteractiveAreaWidget(
                filterX(), filterY(), FILTER_SLOT_SIZE, FILTER_SLOT_SIZE,
                () -> filter.isEmpty()
                        ? filterEmptyTooltip()
                        : TooltipBuilder.of(font)
                                .lines(FluidCompat.isFluidFilter(filter)
                                        ? FluidCompat.fluidTooltip(FluidCompat.getFilterFluid(filter),
                                                minecraft.options.advancedItemTooltips)
                                        : getTooltipFromItem(Minecraft.getInstance(), filter))
                                .build())
                .onClick(button -> {
                    setFilterFromCarried(menu.getCarried(), button, true);
                    updateIgnoreDataButtons();
                    return true;
                }));
        updateIgnoreDataButtons();

        extraAreas = List.of(new Rect2i(panelX + bg.getWidth(),
                panelY + bg.getHeight() - 30, 40, 20));
    }

    public LayoutElement getRelocateButton() {
        return relocateButton;
    }

    private void updateIgnoreDataButtons() {
        boolean noIgnoreData = !behaviour.filterResolver().supportsIgnoreData() || ResourceType.isBulk(filter);
        if (noIgnoreData) ignoreData = false;   // can't ignore data; the server clamps this too
        respectDataButton.visible = !noIgnoreData;
        ignoreDataButton.visible = !noIgnoreData;
        respectDataButton.green = !noIgnoreData && !ignoreData;
        ignoreDataButton.green = !noIgnoreData && ignoreData;
    }

    private List<FormattedCharSequence> dataButtonTooltip(Component name, Component desc) {
        boolean shift = hasShiftDown();
        TooltipBuilder tip = TooltipBuilder.of(font)
                .line(name)
                .line(TooltipHelper.holdShift(FontHelper.Palette.YELLOW, shift));
        if (shift) tip.lines(TooltipHelper.cutTextComponent(desc, FontHelper.Palette.ALL_GRAY));
        return tip.build();
    }

    @Override
    public void resize(@NotNull Minecraft minecraft, int width, int height) {
        controller.resize(minecraft, width, height);
        super.resize(minecraft, width, height);
    }

    // ── Layout (tunable to the FACTORY_GAUGE_SET_ITEM texture) ────────────────
    private int filterX()   { return panelX + AllGuiTextures.FACTORY_GAUGE_SET_ITEM.getWidth() / 2 - 18; }
    private int filterY()   { return panelY + 28; }

    @Override
    public FactoryControllerScreen boardScreen() {
        return controller;
    }

    @Override
    public void onPanelSync() {
        controller.onPanelSync();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        controller.tickComponentWidgets();
    }

    // ── Render ───────────────────────────────────────────────────────────────


    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        super.render(gfx, mouseX, mouseY, partialTick);
        renderTooltip(gfx, mouseX, mouseY);
        helpButton.renderTooltip(gfx, font, mouseX, mouseY);
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics gfx, float partialTick, int mouseX, int mouseY) {
        controller.renderBoard(gfx, -1, -1, partialTick, true);

        AllGuiTextures bg = AllGuiTextures.FACTORY_GAUGE_SET_ITEM;
        RenderSystem.enableBlend();
        style.setFilterBg().blit(gfx, panelX - 5, panelY, bg.getWidth(), bg.getHeight());
        inventoryPanel.render(gfx, mouseX, mouseY, partialTick);

        confirm.render(gfx, mouseX, mouseY, partialTick);
        relocateButton.render(gfx, mouseX, mouseY, partialTick);
        respectDataButton.render(gfx, mouseX, mouseY, partialTick);
        ignoreDataButton.render(gfx, mouseX, mouseY, partialTick);
        helpButton.render(gfx, mouseX, mouseY, partialTick);

        renderFilter(gfx, mouseX, mouseY);

        // Decorative gauge model.
        GuiGameElement.of(behaviour.getItem()).scale(3)
                .render(gfx, panelX + 180, panelY + 48);
    }

    private void renderFilter(GuiGraphics gfx, int mouseX, int mouseY) {
        ResourceIconRenderer.render(gfx, filter, filterX(), filterY());
        if (filterArea.isMouseOver(mouseX, mouseY))
            gfx.fill(filterX(), filterY(), filterX() + FILTER_SLOT_SIZE, filterY() + FILTER_SLOT_SIZE, 0x80FFFFFF);
    }

    @Override
    protected void renderForeground(GuiGraphics gfx, int mouseX, int mouseY, float partialTicks) {
        gfx.drawString(font, title,
                panelX + AllGuiTextures.FACTORY_GAUGE_SET_ITEM.getWidth() / 2 - font.width(title) / 2 - 5,
                panelY + 4, 0x3D3C48, false);
        super.renderForeground(gfx, mouseX, mouseY, partialTicks);
    }

    // ── Input ────────────────────────────────────────────────────────────────

    @Override
    protected void slotClicked(@NotNull Slot slot, int slotId, int mouseButton, @NotNull ClickType type) {
        if (type == ClickType.QUICK_MOVE && slot.hasItem()) {
            setFilterFromCarried(slot.getItem(), mouseButton, false);
            updateIgnoreDataButtons();
            return;
        }
        super.slotClicked(slot, slotId, mouseButton, type);
    }

    @Override
    public void onClose() {
        returnToController();
    }

    @Override
    public void removed() {
        ScreenSounds.panelClose();
        super.removed();
    }

    private void returnToController() {
        menu.send(new GaugeSetItemPacket(
                menu.controllerPos, gaugePos, filter.copy(), ignoreData));
        Minecraft.getInstance().setScreen(controller);
    }

    private void setFilterFromCarried(ItemStack source, int mouseButton, boolean allowClear) {
        if (source.isEmpty()) {
            if (allowClear) setFilter(ItemStack.EMPTY);
            return;
        }
        ItemStack resolved = behaviour.filterResolver().fromCarried(source, mouseButton);
        if (!resolved.isEmpty()) setFilter(resolved);
    }

    private void setFilter(ItemStack stack) {
        filter = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
    }

    @Override
    public List<Target> dropTargets(Object ingredient) {
        ItemStack key = behaviour.filterResolver().fromIngredient(ingredient);
        if (key.isEmpty()) return List.of();
        return List.of(new Target(new Rect2i(filterX(), filterY(), 16, 16), () -> {
            // Re-checked in case the gauge changed meanwhile.
            if (behaviour.filterResolver().acceptsFilter(key)) setFilter(key);
            updateIgnoreDataButtons();
        }));
    }

    /** Empty-filter-slot hint */
    private List<FormattedCharSequence> filterEmptyTooltip() {
        TooltipBuilder tooltip = TooltipBuilder.of(font);
        if (style.filterHint() != null)
            return tooltip.line(Component.translatable(style.filterHint()).withStyle(net.minecraft.ChatFormatting.GRAY))
                    .build();
        boolean fluidCandidate = behaviour.filterResolver().acceptsItemDrop()
                && behaviour.filterResolver().acceptsFluidDrop()
                && !FluidCompat.fluidInContainer(menu.getCarried()).isEmpty();
        if (fluidCandidate) {
            return tooltip.line(Component.translatable("createfactorycontroller.gui.set_item.filter_tip_item")
                            .withStyle(net.minecraft.ChatFormatting.GRAY))
                    .line(Component.translatable("createfactorycontroller.gui.set_item.filter_tip_fluid")
                            .withStyle(net.minecraft.ChatFormatting.GRAY))
                    .build();
        }
        // A gauge of another resource takes a container of it, never an item.
        if (!behaviour.filterResolver().acceptsItemDrop() && !behaviour.filterResolver().acceptsFluidDrop())
            return tooltip.line(Component.translatable("createfactorycontroller.gui.set_item.filter_tip_resource_only")
                    .withStyle(net.minecraft.ChatFormatting.GRAY)).build();
        // A fluid-only gauge (dedicated fluid factory gauge) takes a fluid, never an item.
        if (behaviour.filterResolver().acceptsFluidDrop() && !behaviour.filterResolver().acceptsItemDrop())
            return tooltip.line(Component.translatable("createfactorycontroller.gui.set_item.filter_tip_fluid_only")
                    .withStyle(net.minecraft.ChatFormatting.GRAY)).build();
        return tooltip.line(Component.translatable("createfactorycontroller.gui.set_item.filter_tip")
                .withStyle(net.minecraft.ChatFormatting.GRAY)).build();
    }

    /** The decorative gauge that protrudes from the panel. */
    @Override
    public List<Rect2i> getExtraAreas() {
        return extraAreas;
    }
}
