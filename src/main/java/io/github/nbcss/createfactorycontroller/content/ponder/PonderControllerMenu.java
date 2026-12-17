package io.github.nbcss.createfactorycontroller.content.ponder;

import io.github.nbcss.createfactorycontroller.ClientSettings;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerMenu;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import io.github.nbcss.createfactorycontroller.content.component.connection.LogisticsConnection;
import io.github.nbcss.createfactorycontroller.content.component.gauge.VirtualGaugeBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Map;

/** A client-only controller menu with no server behind it: scenes change its board directly and every packet is dropped. */
public class PonderControllerMenu extends FactoryControllerMenu {
    private final ClientSettings settings = new ClientSettings();
    /** A ponder pauses the world, so the board needs its own clock. Starts late enough that nothing looks just requested. */
    private long gameTime = 100;
    boolean alwaysShowLabel = true;

    public PonderControllerMenu(Player player) {
        super(CreateFactoryController.FACTORY_CONTROLLER_MENU.get(), 0, new Inventory(player), null, BlockPos.ZERO);
    }

    @Override
    public void send(CustomPacketPayload payload) {}

    @Override
    public String viewKey() {
        return "ponder";
    }

    @Override
    public long gameTime() {
        return gameTime;
    }

    void tick() {
        gameTime++;
    }

    @Override
    public ClientSettings clientSettings() {
        return settings;
    }

    @Override
    public boolean alwaysShowLabel() {
        return alwaysShowLabel;
    }

    public VirtualGaugeBehaviour gauge(VirtualComponentPosition pos) {
        return (VirtualGaugeBehaviour) componentAt(pos);
    }

    public void move(Map<VirtualComponentPosition, VirtualComponentPosition> moves) {
        var snapshot = List.copyOf(components);
        List<Connection> wires = snapshot.stream().flatMap(c -> c.outgoingConnections().stream()).toList();
        for (var component : snapshot)
            component.setPosition(moves.getOrDefault(component.position(), component.position()));
        for (Connection wire : wires) {
            wire.from = moves.getOrDefault(wire.from, wire.from);
            wire.to = moves.getOrDefault(wire.to, wire.to);
        }
        setComponents(snapshot);
        loadConnections(wires);
    }

    void deliver(VirtualComponentPosition pos) {
        var gauge = gauge(pos);
        int delivered = gauge.promisedCount;
        gauge.promisedCount = 0;
        setStock(pos, gauge.stockLevel + delivered);
    }

    public void setStock(VirtualComponentPosition pos, int stock) {
        gauge(pos).stockLevel = stock;
    }

    /** Shows the gauge sending one successful request: its ingredient wires flash and the output becomes promised. */
    public void request(VirtualComponentPosition pos) {
        VirtualGaugeBehaviour gauge = gauge(pos);
        gauge.lastRequestTick = gameTime;
        gauge.promisedCount += gauge.recipeOutput;
        gauge.incomingConnections().forEach(wire -> {
            if (wire instanceof LogisticsConnection ingredient) ingredient.success = true;
        });
    }

    /** Works out which gauges are satisfied, as the server's monitor would. Call after every board change. */
    void updateStatuses() {
        for (var component : components) {
            if (!(component instanceof VirtualGaugeBehaviour gauge)) continue;
            long demand = gauge.effectiveDemandBase();
            gauge.satisfied = gauge.filter.isEmpty() || gauge.stockLevel >= demand;
            gauge.promisedSatisfied = gauge.filter.isEmpty() || gauge.stockLevel + gauge.promisedCount >= demand;
        }
    }
}
