package io.github.nbcss.createfactorycontroller.content.compat.deployer.panel;

import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.liukrast.deployer.lib.logistics.board.AbstractPanelBehaviour;
import net.liukrast.deployer.lib.logistics.board.PanelType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.AttachFace;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;

public class HostedPanelBlockEntity extends FactoryPanelBlockEntity {
    @Nullable
    private final HostedPanelBehaviour host;
    private final AbstractPanelBehaviour panel;

    HostedPanelBlockEntity(@Nullable HostedPanelBehaviour host, PanelType<?> type) {
        super(AllBlockEntityTypes.FACTORY_PANEL.get(), BlockPos.ZERO, AllBlocks.FACTORY_GAUGE.getDefaultState()
                .setValue(FactoryPanelBlock.FACE, AttachFace.FLOOR)
                .setValue(FactoryPanelBlock.FACING, Direction.SOUTH));
        this.host = host;
        panel = type.create(this, PhantomPositions.SLOT);
        panel.active = true;
        panels.clear();
        panels.put(PhantomPositions.SLOT, panel);
    }

    @Nullable
    public HostedPanelBehaviour host() {
        return host;
    }

    public AbstractPanelBehaviour panel() {
        return panel;
    }

    @Override
    public BlockPos getBlockPos() {
        return host == null ? super.getBlockPos() : PhantomPositions.of(host.position());
    }

    @Override
    @Nullable
    public Level getLevel() {
        return host == null ? null : host.level();
    }

    @Override
    public boolean hasLevel() {
        return getLevel() != null;
    }

    @Override
    public Collection<BlockEntityBehaviour> getAllBehaviours() {
        return panel == null ? super.getAllBehaviours() : List.of(panel);
    }

    @Override
    public void setChanged() {
        if (host != null) host.onPanelChanged(false);
    }

    @Override
    public void sendData() {
        if (host != null) host.onPanelChanged(true);
    }

    @Override
    public void notifyUpdate() {
        if (host != null) host.onPanelChanged(true);
    }
}
