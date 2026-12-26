package io.github.nbcss.createfactorycontroller.content.compat.deployer.panel.client;

import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsScreen;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerMenu;
import io.github.nbcss.createfactorycontroller.content.compat.deployer.panel.HostedPanelBehaviour;
import io.github.nbcss.createfactorycontroller.content.compat.deployer.panel.PhantomPositions;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.gui.screen.ScreenSounds;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import io.github.nbcss.createfactorycontroller.content.gui.widget.ComponentWidgetRegistry;
import net.liukrast.deployer.lib.blockEntity.behaviour.advancedValueSettings.AdvancedValueSettingsBehaviour;
import net.liukrast.deployer.lib.blockEntity.behaviour.advancedValueSettings.ValueEditBox;
import net.liukrast.deployer.lib.logistics.board.AbstractPanelBehaviour;
import net.liukrast.deployer.lib.mixinExtensions.VSSExtension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.atomic.AtomicReference;

public final class HostedPanelClient {
    @Nullable
    private static FactoryControllerScreen parent;

    private HostedPanelClient() {}

    public static void register() {
        HostedPanelBehaviour.setClientLevel(() -> Minecraft.getInstance().level);
        ComponentWidgetRegistry.register(HostedPanelBehaviour.class, HostedPanelWidget::new);
    }

    static void openScreen(FactoryControllerScreen screen, HostedPanelBehaviour hosted) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        parent = screen;
        ScreenSounds.panelOpen();
        hosted.panel().displayScreen(player);
    }

    static boolean openValueSettings(FactoryControllerScreen screen, HostedPanelBehaviour hosted) {
        ValueSettingsBoard board = valueBoard(hosted);
        if (board == null) return false;
        AbstractPanelBehaviour panel = hosted.panel();
        AtomicReference<ValueSettings> firstHovered = new AtomicReference<>();
        ValueSettingsScreen settings = new ValueSettingsScreen(panel.getPos(), board, panel.getValueSettings(), hovered -> {
            firstHovered.compareAndSet(null, hovered);
            panel.newSettingHovered(hovered);
        }, panel.netId()) {
            @Override
            protected void saveAndClose(double mouseX, double mouseY) {
                boolean typing = children().stream().anyMatch(ValueEditBox.class::isInstance);
                ValueSettings selected = getClosestCoordinate((int) mouseX, (int) mouseY);
                if (typing || firstHovered.get() != null && !firstHovered.get().equals(selected))
                    super.saveAndClose(mouseX, mouseY);
                else onClose();
            }
        };
        if (panel instanceof AdvancedValueSettingsBehaviour advanced && advanced.valueEditBoxEnabled()
                && advanced.getRowData() != null) {
            ((VSSExtension) settings).deployer$setRowData(advanced.getRowData());
            ((VSSExtension) settings).deployer$setFormatter(advanced.getFormatter());
        }
        parent = screen;
        Minecraft.getInstance().setScreen(settings);
        return true;
    }

    @Nullable
    static ValueSettingsBoard valueBoard(HostedPanelBehaviour hosted) {
        LocalPlayer player = Minecraft.getInstance().player;
        AbstractPanelBehaviour panel = hosted.panel();
        if (player == null || !panel.acceptsValueSettings()) return null;
        BlockPos pos = panel.getPos();
        return panel.createBoard(player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    @Nullable
    public static Screen redirect(@Nullable Screen current, @Nullable Screen next) {
        FactoryControllerScreen target = parent;
        if (target == null) return next;
        if (next != null) {
            if (next instanceof FactoryControllerScreen) parent = null;
            return next;
        }
        parent = null;
        LocalPlayer player = Minecraft.getInstance().player;
        boolean reopen = current != target && player != null && player.containerMenu == target.getMenu();
        return reopen ? target : null;
    }

    @Nullable
    public static FactoryPanelBehaviour sourceAt(VirtualComponentPosition cell) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(player.containerMenu instanceof FactoryControllerMenu menu)) return null;
        VirtualComponentBehaviour component = menu.componentAt(cell);
        if (component instanceof HostedPanelBehaviour hosted) return hosted.panel();
        return component == null ? null : new NamedSource(component);
    }

    private static final class NamedSource extends FactoryPanelBehaviour {
        private final ItemStack icon;

        private NamedSource(VirtualComponentBehaviour component) {
            super(new FactoryPanelBlockEntity(
                    AllBlockEntityTypes.FACTORY_PANEL.get(),
                    PhantomPositions.of(component.position()),
                    AllBlocks.FACTORY_GAUGE.getDefaultState()), PhantomPositions.SLOT);
            icon = new ItemStack(component.getItem());
            icon.set(DataComponents.ITEM_NAME, component.getName());
        }

        @Override
        public ItemStack getFilter() {
            return icon == null ? ItemStack.EMPTY : icon;
        }
    }
}
