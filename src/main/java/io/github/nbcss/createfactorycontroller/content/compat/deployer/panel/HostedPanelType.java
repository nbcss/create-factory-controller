package io.github.nbcss.createfactorycontroller.content.compat.deployer.panel;

import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionCapability;
import net.liukrast.deployer.lib.logistics.board.PanelType;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.UUID;

public record HostedPanelType(String id, PanelType<?> panelType, List<ResourceLocation> items, int color,
                              List<ConnectionCapability> ports) implements VirtualComponentBehaviour.Type {

    @Override
    public boolean isRequireNetwork() {
        return false;
    }

    @Override
    public String order() {
        return "ld_" + id;
    }

    @Override
    public VirtualComponentBehaviour create(FactoryControllerBlockEntity controller, VirtualComponentPosition pos,
                                            Item item, UUID networkId) {
        return new HostedPanelBehaviour(this, controller, pos, item);
    }

    @Override
    public VirtualComponentBehaviour fromNBT(FactoryControllerBlockEntity controller, CompoundTag tag,
                                             HolderLookup.Provider registries) {
        return HostedPanelBehaviour.fromNBT(this, controller, tag, registries);
    }

    @Override
    public VirtualComponentBehaviour fromClient(RegistryFriendlyByteBuf buf) {
        return HostedPanelBehaviour.fromClient(this, buf);
    }
}
