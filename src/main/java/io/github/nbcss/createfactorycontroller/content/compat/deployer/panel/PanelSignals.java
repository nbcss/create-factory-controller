package io.github.nbcss.createfactorycontroller.content.compat.deployer.panel;

import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionValue;
import io.github.nbcss.createfactorycontroller.content.component.connection.NumberConnection;
import io.github.nbcss.createfactorycontroller.content.component.connection.RedstoneConnection;
import io.github.nbcss.createfactorycontroller.content.component.connection.TextConnection;
import net.liukrast.deployer.lib.logistics.board.connection.PanelConnection;
import net.liukrast.deployer.lib.registry.DeployerPanelConnections;
import net.liukrast.deployer.lib.registry.DeployerRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class PanelSignals {
    private static final Map<PanelConnection<?>, Connection.Type> TYPES = new LinkedHashMap<>();
    private static final Map<Connection.Type, PanelConnection<?>> CONNECTIONS = new LinkedHashMap<>();
    private static final List<Connection.Type> ORDER = new ArrayList<>();

    private PanelSignals() {}

    static void register() {
        link(DeployerPanelConnections.REDSTONE.get(), RedstoneConnection.TYPE);
        link(DeployerPanelConnections.NUMBERS.get(), NumberConnection.TYPE);
        link(DeployerPanelConnections.STRING.get(), TextConnection.TYPE);
        List<PanelConnection<?>> bases = List.copyOf(TYPES.keySet());
        for (PanelConnection<?> connection : DeployerRegistries.PANEL_CONNECTION) {
            if (TYPES.containsKey(connection) || isStock(connection)) continue;
            PanelConnection<?> base = bases.stream().filter(connection::canReadFrom).findFirst().orElse(null);
            PanelSignalConnection.SignalType<?> type = new PanelSignalConnection.SignalType<>(
                    DeployerRegistries.PANEL_CONNECTION.getKey(connection), connection, base == null ? null : TYPES.get(base));
            Connection.Type.registerType(type);
            link(connection, type);
        }
    }

    private static void link(PanelConnection<?> connection, Connection.Type type) {
        TYPES.put(connection, type);
        CONNECTIONS.put(type, connection);
        ORDER.add(type);
    }

    static boolean isStock(PanelConnection<?> connection) {
        return connection == DeployerPanelConnections.STOCK_CONNECTION.get();
    }

    @Nullable
    public static Connection.Type typeOf(PanelConnection<?> connection) {
        return TYPES.get(connection);
    }

    @Nullable
    public static PanelConnection<?> connectionOf(Connection.Type type) {
        return CONNECTIONS.get(type);
    }

    static int indexOf(Connection.Type type) {
        return ORDER.indexOf(type);
    }

    static ConnectionValue encode(PanelConnection<?> connection, @Nullable Object value) {
        if (connection == DeployerPanelConnections.REDSTONE.get())
            return Boolean.TRUE.equals(value) ? RedstoneConnection.State.POWERED : RedstoneConnection.State.UNPOWERED;
        if (connection == DeployerPanelConnections.NUMBERS.get())
            return new NumberConnection.NumberValue(value == null ? Double.NaN : Double.parseDouble(value.toString()));
        if (connection == DeployerPanelConnections.STRING.get())
            return new TextConnection.TextValue(value == null ? "" : value.toString());
        return new PanelSignalConnection.RawValue(value);
    }

    @Nullable
    static ConnectionValue sample(Connection.Type type) {
        if (type.equals(RedstoneConnection.TYPE)) return RedstoneConnection.State.POWERED;
        if (type.equals(NumberConnection.TYPE)) return new NumberConnection.NumberValue(1);
        return type.equals(TextConnection.TYPE) ? new TextConnection.TextValue("") : null;
    }

    @Nullable
    private static Object decode(@Nullable ConnectionValue value) {
        return switch (value) {
            case RedstoneConnection.State state -> state.isPowered();
            case NumberConnection.NumberValue number -> Double.isNaN(number.value()) ? null : (Object) (float) number.value();
            case TextConnection.TextValue text -> text.text();
            case PanelSignalConnection.RawValue raw -> raw.value();
            case null, default -> null;
        };
    }

    @SuppressWarnings("unchecked")
    static <T> Optional<T> read(PanelConnection<T> connection, @Nullable ConnectionValue value) {
        Object decoded = decode(value);
        Connection.Type type = TYPES.get(connection);
        if (decoded == null || type == null) return Optional.empty();
        if (type.sourceType().equals(type)) return Optional.of((T) decoded);
        return connection.convert((PanelConnection<Object>) CONNECTIONS.get(type.sourceType()), decoded);
    }
}
