package io.github.nbcss.createfactorycontroller.content.ponder;

import com.mojang.logging.LogUtils;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.blueprint.BlueprintPlacement;
import io.github.nbcss.createfactorycontroller.content.blueprint.BlueprintStorage;
import io.github.nbcss.createfactorycontroller.content.component.ComponentRegistry;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import io.github.nbcss.createfactorycontroller.content.helper.GaugeMigration;
import io.github.nbcss.createfactorycontroller.content.network.NetworkSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The state a ponder board starts from.
 *
 * @param blueprint    a controller blueprint, read from {@code assets/<namespace>/ponder/board/<path>.nbt}; its top-left
 *                     component cell is (0, 0)
 * @param networks     what the blueprint's network placeholders 1, 2, … stand for
 * @param initialState sets what blueprints leave out, such as stock levels
 */
public record PonderBoard(@Nullable ResourceLocation blueprint, String name, List<NetworkSettings> networks,
                          Consumer<PonderControllerMenu> initialState) {

    @Nullable
    PonderControllerMenu load() {
        Minecraft mc = Minecraft.getInstance();
        try {
            PonderControllerMenu menu = new PonderControllerMenu(mc.player);
            menu.controllerName = name;
            menu.applyNetworkSettings(networks);
            if (blueprint != null) {
                ResourceLocation file = blueprint.withPath(path -> "ponder/board/" + path + ".nbt");
                try (InputStream in = mc.getResourceManager().open(file)) {
                    CompoundTag root = NbtIo.readCompressed(in, NbtAccounter.create(FactoryControllerBlockEntity.MAX_BOARD_NBT_BYTES));
                    populate(menu, root, mc.level.registryAccess(), menu.knownNetworks, new VirtualComponentPosition(0, 0));
                }
            }
            initialState.accept(menu);
            menu.updateStatuses();
            return menu;
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().error("Could not load ponder board {}", blueprint, e);
            return null;
        }
    }

    static void place(PonderControllerMenu menu, BlueprintPlacement placement, VirtualComponentPosition anchor) {
        try (var in = new ByteArrayInputStream(placement.payload())) {
            CompoundTag root = NbtIo.readCompressed(in, NbtAccounter.create(FactoryControllerBlockEntity.MAX_BOARD_NBT_BYTES));
            populate(menu, root, Minecraft.getInstance().level.registryAccess(), placement.assignments(), anchor);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void populate(PonderControllerMenu menu, CompoundTag root, HolderLookup.Provider registries,
                                 List<UUID> networks, VirtualComponentPosition anchor) throws IOException {
        int version = root.getInt("Version");
        if (!root.getString("Format").equals(CreateFactoryController.MODID + ":blueprint")
                || version < 1 || version > BlueprintStorage.FORMAT_VERSION)
            throw new IOException("Unsupported blueprint format");
        var components = root.getList("Components", Tag.TAG_COMPOUND);
        if (components.isEmpty()) throw new IOException("Blueprint contains no components");
        for (Tag entry : components) {
            CompoundTag tag = GaugeMigration.migrate((CompoundTag) entry);
            ResourceLocation item = ResourceLocation.tryParse(tag.getString("Item"));
            if (item == null || !ComponentRegistry.contains(item))
                throw new IOException("Unknown component item " + tag.getString("Item"));
            if (tag.contains("Network") || ComponentRegistry.needsNetwork(item)) {
                int index = tag.getInt("Network");
                if (!tag.contains("Network", Tag.TAG_INT) || index < 1 || index > networks.size())
                    throw new IOException("Invalid network placeholder " + index + " for " + item);
                tag.putUUID("Network", networks.get(index - 1));
            }
            VirtualComponentBehaviour component = ComponentRegistry.fromNBT(null, tag, registries);
            if (component == null || !hasPosition(tag, "Pos"))
                throw new IOException("Invalid component " + item);
            component.setPosition(BlueprintPlacement.cellFor(component.position(), anchor));
            component.onComponentsRelocated(p -> BlueprintPlacement.cellFor(p, anchor));
            if (menu.componentAt(component.position()) != null)
                throw new IOException("Invalid or duplicate component " + item + " at " + tag.get("Pos"));
            menu.addComponent(component);
        }

        List<Connection> wires = new ArrayList<>();
        for (var component : menu.components) wires.addAll(component.outgoingConnections());
        for (Tag entry : root.getList("Connections", Tag.TAG_COMPOUND)) {
            CompoundTag tag = (CompoundTag) entry;
            Connection wire = Connection.fromNBT(tag);
            if (wire == null || !hasPosition(tag, "From") || !hasPosition(tag, "To"))
                throw new IOException("Invalid blueprint connection " + tag);
            wire.from = BlueprintPlacement.cellFor(wire.from, anchor);
            wire.to = BlueprintPlacement.cellFor(wire.to, anchor);
            if (menu.componentAt(wire.from) == null || menu.componentAt(wire.to) == null)
                throw new IOException("Invalid blueprint connection " + tag);
            wires.add(wire);
        }
        menu.loadConnections(wires);
    }

    private static boolean hasPosition(CompoundTag tag, String key) {
        CompoundTag pos = tag.getCompound(key);
        return pos.contains("X", Tag.TAG_INT) && pos.contains("Y", Tag.TAG_INT);
    }
}
