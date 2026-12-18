package io.github.nbcss.createfactorycontroller.content.gui.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.nbcss.createfactorycontroller.api.ResourceType;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerMenu;
import io.github.nbcss.createfactorycontroller.content.compat.fluids.FluidCompat;
import io.github.nbcss.createfactorycontroller.content.compat.ResourceKeys;
import io.github.nbcss.createfactorycontroller.content.compat.viewer.IngredientDropTarget;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.requester.RedstoneRequesterBehaviour;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import io.github.nbcss.createfactorycontroller.content.gui.widget.ControllerAddressEditBox;
import io.github.nbcss.createfactorycontroller.content.gui.widget.HelpButton;
import io.github.nbcss.createfactorycontroller.content.gui.widget.InteractiveAreaWidget;
import io.github.nbcss.createfactorycontroller.content.gui.widget.PlayerInventoryWidget;
import io.github.nbcss.createfactorycontroller.content.gui.widget.TooltipIconButton;
import io.github.nbcss.createfactorycontroller.content.helper.TooltipBuilder;
import io.github.nbcss.createfactorycontroller.content.packet.ConfigureRedstoneRequesterPacket;
import io.github.nbcss.createfactorycontroller.content.packet.RequestStockPacket;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.fluids.FluidStack;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Settings overlay for a redstone requester, laid out on Create's requester texture. The request list is gapless: adding
 * to any slot past the end appends, and clearing a slot shifts the later entries left. Staged; committed once on close.
 */
@OnlyIn(Dist.CLIENT)
@IPNIgnore
public class RedstoneRequesterSettingsScreen extends AbstractSimiContainerScreen<FactoryControllerMenu>
        implements PanelSyncListener, IngredientDropTarget {

    private static final AllGuiTextures BG = AllGuiTextures.REDSTONE_REQUESTER;
    /** Offsets from Create's {@code RedstoneRequesterScreen} (its background is drawn 3px right of the origin). */
    private static final int BG_X = 3, SLOT_X = 27, SLOT_Y = 28, SLOT_STEP = 20, SLOT_SIZE = 16;
    /** Excludes the background's side bulge at the bottom right. */
    private static final int TITLE_BAR_W = 224;
    private static final int TITLE_COLOR = 0x3D3C48;

    private final FactoryControllerScreen controller;
    private final VirtualComponentPosition requesterPos;
    private final List<BigItemStack> openedRequest;
    private final String openedAddress;
    private final boolean openedPartial;

    private final List<BigItemStack> staged = new ArrayList<>();
    private boolean stagedPartial;
    private boolean committed;
    /** Last polled network stock per staged item (count = stock). */
    private List<BigItemStack> stock = List.of();
    private int stockPollCooldown;

    private int panelX, panelY;
    private ControllerAddressEditBox addressBox;
    private TooltipIconButton relocateButton, addConnectionButton, allowPartialButton, dontAllowPartialButton, confirmButton;
    private PlayerInventoryWidget inventoryPanel;

    public RedstoneRequesterSettingsScreen(FactoryControllerScreen controller, VirtualComponentPosition requesterPos) {
        super(controller.getMenu(), Minecraft.getInstance().player.getInventory(), Component.empty());
        this.controller = controller;
        this.requesterPos = requesterPos;
        RedstoneRequesterBehaviour requester = requester();
        openedRequest = requester != null ? requester.getRequest() : List.of();
        openedAddress = requester != null ? requester.getAddress() : "";
        openedPartial = requester != null && requester.isAllowPartial();
        for (BigItemStack b : openedRequest) staged.add(new BigItemStack(b.stack.copy(), b.count));
        stagedPartial = openedPartial;
        ScreenSounds.panelOpen();
    }

    private RedstoneRequesterBehaviour requester() {
        return menu.componentAt(requesterPos) instanceof RedstoneRequesterBehaviour r ? r : null;
    }

    @Override
    protected void init() {
        setWindowSize(controller.guiWidth(), controller.guiHeight());
        setWindowOffset(0, 0);
        super.init();

        int blockW = BG.getWidth() + BG_X, blockH = BG.getHeight() + 4 + PlayerInventoryWidget.HEIGHT;
        panelX = leftPos + (imageWidth - blockW) / 2;
        panelY = topPos + (imageHeight - blockH) / 2;

        int invBgX = panelX + BG_X + (BG.getWidth() - PlayerInventoryWidget.WIDTH) / 2;
        int invBgY = panelY + BG.getHeight() + 4;
        inventoryPanel = new PlayerInventoryWidget(invBgX, invBgY, font, playerInventoryTitle);
        menu.repositionSlots(invBgX + PlayerInventoryWidget.SLOT_LEFT - leftPos,
                invBgY + PlayerInventoryWidget.HOTBAR_Y - topPos, true);

        String address = addressBox != null ? addressBox.getValue() : openedAddress;
        addressBox = new ControllerAddressEditBox(this, panelX + 55, panelY + 68, 110, 10);
        addressBox.setValue(address);
        addWidget(addressBox);
        addRenderableOnly(new InteractiveAreaWidget(
                addressBox.getX(), addressBox.getY(), addressBox.getWidth(), addressBox.getHeight(),
                this::addressTooltip));

        for (int i = 0; i < RedstoneRequesterBehaviour.MAX_SLOTS; i++) {
            final int slot = i;
            addRenderableWidget(new InteractiveAreaWidget(slotX(i), slotY(), SLOT_SIZE, SLOT_SIZE, () -> slotTooltip(slot))
                    .onClick(button -> {
                        ItemStack carried = menu.getCarried();
                        if (carried.isEmpty()) {
                            if (slot < staged.size()) staged.remove(slot);
                            return true;
                        }
                        ItemStack item = button == 1 ? bulkFromContainer(carried) : ItemStack.EMPTY;
                        place(slot, item.isEmpty() ? carried : item);
                        return true;
                    })
                    .onScroll((scrollX, scrollY) -> {
                        if (slot >= staged.size()) return true;
                        BigItemStack b = staged.get(slot);
                        b.count = AmountHelper.scroll(ResourceType.of(b.stack), b.count, (int) Math.signum(scrollY),
                                Math.max(1, b.stack.getMaxStackSize()), 1,
                                RedstoneRequesterBehaviour.maxCount(b.stack));
                        ScreenSounds.scroll();
                        return true;
                    }));
        }

        int buttonY = panelY + BG.getHeight() - 25;
        relocateButton = new TooltipIconButton(panelX + 11, buttonY, AllIcons.I_MOVE_GAUGE);
        relocateButton.withCallback(() -> {
            controller.beginRelocateMode(requesterPos);
            Minecraft.getInstance().setScreen(controller);
        });
        relocateButton.setToolTip(Component.translatable("createfactorycontroller.gui.action_relocate"));
        addWidget(relocateButton);

        addConnectionButton = new TooltipIconButton(panelX + 33, buttonY, AllIcons.I_ADD);
        addConnectionButton.withCallback(() -> {
            controller.beginConnectionMode(requesterPos);
            Minecraft.getInstance().setScreen(controller);
        });
        addConnectionButton.setToolTip(CreateLang.translate("gui.factory_panel.connect_input").component());
        addWidget(addConnectionButton);

        allowPartialButton = new TooltipIconButton(panelX + BG.getWidth() - 77, buttonY, AllIcons.I_PARTIAL_REQUESTS);
        allowPartialButton.withCallback(() -> stagedPartial = true);
        allowPartialButton.setToolTip(CreateLang.translate("gui.redstone_requester.allow_partial").component());
        addWidget(allowPartialButton);

        dontAllowPartialButton = new TooltipIconButton(panelX + BG.getWidth() - 59, buttonY, AllIcons.I_FULL_REQUESTS);
        dontAllowPartialButton.withCallback(() -> stagedPartial = false);
        dontAllowPartialButton.setToolTip(CreateLang.translate("gui.redstone_requester.dont_allow_partial").component());
        addWidget(dontAllowPartialButton);

        confirmButton = new TooltipIconButton(panelX + BG.getWidth() - 30, buttonY, AllIcons.I_CONFIRM);
        confirmButton.withCallback(() -> Minecraft.getInstance().setScreen(controller));
        confirmButton.setToolTip(CreateLang.translate("gui.factory_panel.save_and_close").component());
        addWidget(confirmButton);

        addRenderableWidget(new HelpButton(panelX + BG_X + TITLE_BAR_W - HelpButton.WIDTH - 5, panelY + 3,
                "logistics", "redstone-requester.html"));
    }

    private int slotX(int i) { return panelX + SLOT_X + i * SLOT_STEP; }
    private int slotY() { return panelY + SLOT_Y; }

    // ── Gapless slots ────────────────────────────────────────────────────────

    /** Replaces the entry at {@code slot} at the new item's default amount, or appends past the end. */
    private void place(int slot, ItemStack item) {
        if (slot < staged.size()) staged.set(slot, defaultEntry(item));
        else append(item);
    }

    private static BigItemStack defaultEntry(ItemStack item) {
        return new BigItemStack(item.copyWithCount(1), ResourceType.of(item).baseAmount);
    }

    private static ItemStack bulkFromContainer(ItemStack carried) {
        FluidStack fluid = FluidCompat.fluidInContainer(carried);
        ItemStack key = fluid.isEmpty() ? ItemStack.EMPTY : FluidCompat.makeFluidFilter(fluid);
        return key.isEmpty() ? ResourceKeys.keyFromCarried(carried) : key;
    }

    private void append(ItemStack item) {
        if (staged.size() < RedstoneRequesterBehaviour.MAX_SLOTS)
            staged.add(defaultEntry(item));
    }

    @Override
    protected void slotClicked(@Nullable Slot slot, int slotId, int mouseButton, @NotNull ClickType type) {
        if (type == ClickType.QUICK_MOVE && slot != null && slot.hasItem()) {
            append(slot.getItem());
            return;
        }
        super.slotClicked(slot, slotId, mouseButton, type);
    }

    private List<FormattedCharSequence> slotTooltip(int slot) {
        if (slot >= staged.size()) return List.of();
        BigItemStack b = staged.get(slot);
        ResourceType type = ResourceType.of(b.stack);
        MutableComponent header = CreateLang.translate("gui.factory_panel.send_item",
                        FluidCompat.filterName(b.stack).getString() + " x" + type.format(b.count))
                .color(ScrollInput.HEADER_RGB).component();
        int ss = Math.max(1, b.stack.getMaxStackSize());
        if (!type.isBulk() && b.count > ss) header.append(AmountHelper.stackBreakdown(b.count, ss));
        TooltipBuilder tooltip = TooltipBuilder.of(font).line(header);
        int inStock = stockOf(b.stack);
        if (inStock >= 0) {
            boolean infinite = inStock >= BigItemStack.INF;
            MutableComponent line = Component.translatable("createfactorycontroller.gui.in_stock",
                            Component.literal(infinite ? "∞" : type.isBulk() ? type.format(inStock)
                                    : String.format(Locale.US, "%,d", inStock)).withStyle(ChatFormatting.WHITE))
                    .withStyle(ChatFormatting.GRAY);
            if (!type.isBulk() && !infinite) line.append(AmountHelper.stackBreakdown(inStock, ss));
            tooltip.line(line);
        }
        return tooltip
                .line(CreateLang.translate("gui.factory_panel.scroll_to_change_amount")
                        .style(ChatFormatting.DARK_GRAY).style(ChatFormatting.ITALIC).component())
                .line(CreateLang.translate("gui.scrollInput.shiftScrollsFaster")
                        .style(ChatFormatting.DARK_GRAY).style(ChatFormatting.ITALIC).component())
                .build();
    }

    private List<FormattedCharSequence> addressTooltip() {
        if (addressBox.isFocused()) return List.of();
        TooltipBuilder tooltip = TooltipBuilder.of(font);
        if (addressBox.getValue().isBlank())
            return tooltip
                    .line(CreateLang.translate("gui.redstone_requester.requester_address")
                            .color(ScrollInput.HEADER_RGB).component())
                    .line(CreateLang.translate("gui.redstone_requester.requester_address_tip")
                            .style(ChatFormatting.GRAY).component())
                    .line(CreateLang.translate("gui.redstone_requester.requester_address_tip_1")
                            .style(ChatFormatting.GRAY).component())
                    .line(CreateLang.translate("gui.schedule.lmb_edit")
                            .style(ChatFormatting.DARK_GRAY).style(ChatFormatting.ITALIC).component())
                    .build();
        return tooltip
                .line(CreateLang.translate("gui.redstone_requester.requester_address_given")
                        .color(ScrollInput.HEADER_RGB).component())
                .line(CreateLang.text("'" + addressBox.getValue() + "'").style(ChatFormatting.GRAY).component())
                .build();
    }

    /** Polled stock of {@code stack}, or -1 before its first reply. */
    private int stockOf(ItemStack stack) {
        for (BigItemStack s : stock)
            if (ItemStack.isSameItemSameComponents(s.stack, stack)) return s.count;
        return -1;
    }

    public void onStock(VirtualComponentPosition requester, List<BigItemStack> stock) {
        if (requester.equals(requesterPos)) this.stock = stock;
    }

    @Override
    public List<Target> dropTargets(Object ingredient) {
        ItemStack key = keyFromIngredient(ingredient);
        if (key.isEmpty()) return List.of();
        List<Target> targets = new ArrayList<>();
        for (int i = 0; i < RedstoneRequesterBehaviour.MAX_SLOTS; i++) {
            int slot = i;
            targets.add(new Target(new Rect2i(slotX(i), slotY(), SLOT_SIZE, SLOT_SIZE), () -> place(slot, key)));
        }
        return targets;
    }

    private static ItemStack keyFromIngredient(Object ingredient) {
        if (ingredient instanceof ItemStack stack) return stack.copyWithCount(1);
        if (ingredient instanceof FluidStack fluid) return fluid.isEmpty() ? ItemStack.EMPTY : FluidCompat.makeFluidFilter(fluid);
        return ResourceKeys.keyFromIngredient(ingredient);
    }

    // ── Input ────────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (getFocused() != null && !getFocused().isMouseOver(mouseX, mouseY))
            setFocused(null);
        if (button == 1 && addressBox.isMouseOver(mouseX, mouseY)) {
            addressBox.setValue("");
            return true;
        }
        if (addressBox.mouseClicked(mouseX, mouseY, button)) {
            setFocused(addressBox);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (addressBox.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    // ── Render ───────────────────────────────────────────────────────────────

    @Override
    public void render(@NotNull GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        super.render(gfx, mouseX, mouseY, partialTick);
        renderTooltip(gfx, mouseX, mouseY);
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics gfx, float partialTick, int mouseX, int mouseY) {
        RedstoneRequesterBehaviour requester = requester();
        if (requester == null) { Minecraft.getInstance().setScreen(controller); return; }
        controller.renderBoard(gfx, -1, -1, partialTick, true);

        RenderSystem.enableBlend();
        BG.render(gfx, panelX + BG_X, panelY);
        inventoryPanel.render(gfx, mouseX, mouseY, partialTick);

        Component title = requester.getName();
        gfx.drawString(font, title, panelX + 117 - font.width(title) / 2, panelY + 4, TITLE_COLOR, false);
        GuiGameElement.of(requester.getItem()).scale(3).render(gfx, panelX + 245, panelY + 80);

        renderSlots(gfx, mouseX, mouseY);

        addressBox.render(gfx, mouseX, mouseY, partialTick);
        relocateButton.render(gfx, mouseX, mouseY, partialTick);
        addConnectionButton.render(gfx, mouseX, mouseY, partialTick);
        allowPartialButton.green = stagedPartial;
        dontAllowPartialButton.green = !stagedPartial;
        allowPartialButton.render(gfx, mouseX, mouseY, partialTick);
        dontAllowPartialButton.render(gfx, mouseX, mouseY, partialTick);
        confirmButton.render(gfx, mouseX, mouseY, partialTick);
    }

    /** Items, hover fill, counts. The fill is a depth-less overlay (vanilla's slot highlight), so a JEI-dragged item
     *  drawn later still shows above it. */
    private void renderSlots(GuiGraphics gfx, int mouseX, int mouseY) {
        for (int i = 0; i < staged.size(); i++)
            gfx.renderItem(staged.get(i).stack, slotX(i), slotY());
        for (int i = 0; i < RedstoneRequesterBehaviour.MAX_SLOTS; i++)
            if (isOverSlot(i, mouseX, mouseY))
                gfx.fill(RenderType.guiOverlay(), slotX(i), slotY(), slotX(i) + SLOT_SIZE, slotY() + SLOT_SIZE,
                        0x80FFFFFF);
        for (int i = 0; i < staged.size(); i++) {
            BigItemStack b = staged.get(i);
            AmountHelper.drawCount(gfx, font, b.stack, slotX(i), slotY(), b.count, ResourceType.of(b.stack), "");
        }
    }

    private boolean isOverSlot(int i, int mouseX, int mouseY) {
        return mouseX >= slotX(i) && mouseX < slotX(i) + SLOT_SIZE && mouseY >= slotY() && mouseY < slotY() + SLOT_SIZE;
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics gfx, int mouseX, int mouseY) {}

    @Override
    public List<Rect2i> getExtraAreas() {
        return List.of(new Rect2i(panelX + BG_X + BG.getWidth(), panelY + BG.getHeight() - 45, 60, 54));
    }

    // ── Overlay plumbing ─────────────────────────────────────────────────────

    @Override public void onPanelSync() { controller.onPanelSync(); }
    @Override public FactoryControllerScreen boardScreen() { return controller; }

    @Override
    protected void containerTick() {
        super.containerTick();
        addressBox.tick();
        controller.tickComponentWidgets();
        if (--stockPollCooldown <= 0 && !staged.isEmpty()) {
            stockPollCooldown = 15;
            menu.send(new RequestStockPacket(menu.controllerPos, requesterPos,
                    staged.stream().map(b -> b.stack.copyWithCount(1)).toList()));
        }
    }

    @Override
    public void resize(@NotNull Minecraft minecraft, int width, int height) {
        controller.resize(minecraft, width, height);
        super.resize(minecraft, width, height);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(controller);   // commit fires in removed()
    }

    @Override
    public void removed() {
        if (!committed) {
            committed = true;
            String address = addressBox == null ? openedAddress : addressBox.getValue();
            if (!sameRequest(staged, openedRequest) || !address.equals(openedAddress) || stagedPartial != openedPartial) {
                menu.send(new ConfigureRedstoneRequesterPacket(
                        menu.controllerPos, requesterPos, List.copyOf(staged), address, stagedPartial));
            }
        }
        ScreenSounds.panelClose();
        super.removed();
    }

    private static boolean sameRequest(List<BigItemStack> a, List<BigItemStack> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++)
            if (a.get(i).count != b.get(i).count || !ItemStack.isSameItemSameComponents(a.get(i).stack, b.get(i).stack))
                return false;
        return true;
    }
}
