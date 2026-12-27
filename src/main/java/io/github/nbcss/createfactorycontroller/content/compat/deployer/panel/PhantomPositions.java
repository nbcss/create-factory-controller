package io.github.nbcss.createfactorycontroller.content.compat.deployer.panel;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock.PanelSlot;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelPosition;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerMenu;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import io.github.nbcss.createfactorycontroller.content.helper.ControllerAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

public final class PhantomPositions {
    public static final PanelSlot SLOT = PanelSlot.BOTTOM_RIGHT;
    private static final int MIN_Y = -2048;
    private static final int MAX_Y = -2033;

    private PhantomPositions() {}

    public static BlockPos of(VirtualComponentPosition cell) {
        return new BlockPos(cell.x(), MIN_Y, cell.y());
    }

    public static boolean isPhantom(BlockPos pos) {
        return pos.getY() >= MIN_Y && pos.getY() <= MAX_Y;
    }

    public static VirtualComponentPosition cellOf(BlockPos pos) {
        return new VirtualComponentPosition(pos.getX(), pos.getZ());
    }

    static FactoryPanelPosition source(VirtualComponentPosition cell, Connection.Type type) {
        PanelSlot[] slots = PanelSlot.values();
        int index = PanelSignals.indexOf(type);
        return new FactoryPanelPosition(new BlockPos(cell.x(), MIN_Y + index / slots.length, cell.y()),
                slots[index % slots.length]);
    }

    @Nullable
    public static HostedPanelBehaviour resolve(ServerPlayer player, BlockPos pos) {
        if (!(player.containerMenu instanceof FactoryControllerMenu menu)) return null;
        FactoryControllerBlockEntity controller = ControllerAccessor.getBlockEntity(player, menu.activeControllerPos());
        return controller != null && controller.componentAt(cellOf(pos)) instanceof HostedPanelBehaviour hosted
                ? hosted : null;
    }
}
