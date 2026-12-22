package io.github.nbcss.createfactorycontroller.content.compat.deployer.panel;

import com.mojang.logging.LogUtils;
import io.github.nbcss.createfactorycontroller.content.component.ComponentRegistry;
import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionCapability;
import net.liukrast.deployer.lib.logistics.board.AbstractPanelBehaviour;
import net.liukrast.deployer.lib.logistics.board.LogisticallyLinkedPanelBlockItem;
import net.liukrast.deployer.lib.logistics.board.OrderingPanelBehaviour;
import net.liukrast.deployer.lib.logistics.board.PanelRelay;
import net.liukrast.deployer.lib.logistics.board.PanelType;
import net.liukrast.deployer.lib.logistics.board.connection.PanelConnection;
import net.liukrast.deployer.lib.registry.DeployerRegistries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public final class HostedPanels {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int DEFAULT_COLOR = 0xC8A05A;

    private HostedPanels() {}

    public static void register() {
        PanelSignals.register();
        DeployerRegistries.PANEL.entrySet().forEach(entry -> {
            ResourceLocation id = entry.getKey().location();
            try {
                register(id, entry.getValue());
            } catch (RuntimeException exception) {
                LOGGER.warn("Skipping Deployer panel '{}': it can't be hosted in a controller.", id, exception);
            }
        });
    }

    private static void register(ResourceLocation id, PanelType<?> panelType) {
        AbstractPanelBehaviour panel = new HostedPanelBlockEntity(null, panelType).panel();
        if (!isHostable(panel)) return;
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(panel.getItem());
        if (panel.getItem() == Items.AIR || ComponentRegistry.contains(item)) return;
        List<ConnectionCapability> ports = ports(panel);
        if (ports.isEmpty()) return;
        int color = Stream.concat(panel.getOutputConnections().stream(), panel.getInputConnections().stream())
                .map(PanelSignals::typeOf).map(Connection.Type::color).findFirst().orElse(DEFAULT_COLOR);
        ComponentRegistry.tryRegisterType(new HostedPanelType(id.toString(), panelType, List.of(item), color, ports));
    }

    private static boolean isHostable(AbstractPanelBehaviour panel) {
        return !(panel instanceof PanelRelay) && !(panel instanceof OrderingPanelBehaviour)
                && !(panel.getItem() instanceof LogisticallyLinkedPanelBlockItem)
                && Stream.concat(panel.getInputConnections().stream(), panel.getOutputConnections().stream())
                .noneMatch(PanelSignals::isStock);
    }

    private static List<ConnectionCapability> ports(AbstractPanelBehaviour panel) {
        List<Connection.Type> inputs = types(panel.getInputConnections());
        List<Connection.Type> outputs = types(panel.getOutputConnections());
        List<Connection.Type> priority = new ArrayList<>(inputs);
        priority.sort((a, b) -> Boolean.compare(!a.sourceType().equals(a), !b.sourceType().equals(b)));
        Set<Connection.Type> all = new LinkedHashSet<>(priority);
        all.addAll(outputs);
        return all.stream().map(type -> {
            boolean sink = inputs.contains(type);
            ConnectionCapability.Role role = !sink ? ConnectionCapability.Role.SOURCE
                    : outputs.contains(type) ? ConnectionCapability.Role.BOTH : ConnectionCapability.Role.SINK;
            return new ConnectionCapability(type, role, 1, sink ? 1.0 / (1 + priority.indexOf(type)) : 0);
        }).toList();
    }

    private static List<Connection.Type> types(Set<PanelConnection<?>> connections) {
        return connections.stream().map(PanelSignals::typeOf).toList();
    }
}
