package io.github.nbcss.createfactorycontroller.content.component.connection;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Immutable colour overrides of a connection subtype: its identity colour and any of its parent's state colours. */
public final class ConnectionColors {
    public static final ConnectionColors EMPTY = new ConnectionColors(null, Map.of());

    @Nullable private final Integer identity;
    private final Map<ConnectionState, Integer> states;

    private ConnectionColors(@Nullable Integer identity, Map<ConnectionState, Integer> states) {
        this.identity = identity;
        this.states = states;
    }

    /** A copy with the type's own colour (labels, type cycle, previews) set. */
    public ConnectionColors identity(int color) {
        return new ConnectionColors(color, states);
    }

    /** A copy with {@code state} drawn in {@code color}. */
    public ConnectionColors with(ConnectionState state, int color) {
        Map<ConnectionState, Integer> next = new HashMap<>(states);
        next.put(state, color);
        return new ConnectionColors(identity, Map.copyOf(next));
    }

    @Nullable
    public Integer identityColor() {
        return identity;
    }

    @Nullable
    public Integer get(ConnectionState state) {
        return states.get(state);
    }

    public Set<ConnectionState> overriddenStates() {
        return states.keySet();
    }
}
