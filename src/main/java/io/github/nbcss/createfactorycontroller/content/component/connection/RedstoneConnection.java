package io.github.nbcss.createfactorycontroller.content.component.connection;

import io.github.nbcss.createfactorycontroller.content.block.ComponentHolder;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.List;

/**
 * A redstone connection whose {@link #state} is pushed by the source component and observed by the sink component.
 */
public class RedstoneConnection extends Connection {
    public static final Type TYPE = new RedstoneType("REDSTONE", 0xFC8068, null, ConnectionColors.EMPTY);

    private static final class RedstoneType extends Type {
        private static final List<State> STATES = List.of(State.values());

        RedstoneType(String name, int color, @Nullable Type parent, ConnectionColors colors) {
            super(name, color, parent, colors);
        }

        @Override
        public Connection create(VirtualComponentBehaviour source, VirtualComponentBehaviour sink) {
            return new RedstoneConnection(this, source.position(), sink.position());
        }

        @Override
        public Connection fromNBT(CompoundTag tag) {
            return RedstoneConnection.fromNBT(tag);
        }

        @Override
        public Connection fromClient(net.minecraft.network.RegistryFriendlyByteBuf buf,
                                     VirtualComponentPosition from, VirtualComponentPosition to, int arrowBendMode) {
            RedstoneConnection c = new RedstoneConnection(this, from, to);
            c.arrowBendMode = arrowBendMode;
            c.state = io.github.nbcss.createfactorycontroller.content.component.SyncCodecs.readEnum(buf, State.values());
            return c;
        }

        @Override
        public Collection<State> states() {
            return STATES;
        }

        @Override
        Type newSubtype(String name, int color, ConnectionColors colors) {
            return parent() == null ? new RedstoneType(name, color, this, colors) : null;
        }
    }

    public enum State implements ConnectionValue, ConnectionState {
        POWERED(0xEF0000), UNPOWERED(0x580101), INACTIVE(0x888898);

        private final int color;

        State(int color) {
            this.color = color;
        }

        public boolean isPowered() { return this == POWERED; }

        @Override
        public int defaultColor() { return color; }
    }

    private State state;

    public RedstoneConnection(VirtualComponentPosition from, VirtualComponentPosition to) {
        this(TYPE, from, to);
    }

    private RedstoneConnection(Type type, VirtualComponentPosition from, VirtualComponentPosition to) {
        super(type, from, to);
        this.state = State.UNPOWERED;
    }

    public boolean powered() {
        return state.isPowered();
    }

    public State state() {
        return state;
    }

    @Override
    protected ConnectionState colorState(ComponentHolder holder) {
        return state;
    }

    @Override
    public List<Component> getInfoTooltip(ComponentHolder holder) {
        Component stateName = Component.translatable(state.isPowered()
                        ? "createfactorycontroller.connection.state.powered"
                        : "createfactorycontroller.connection.state.unpowered")
                .withStyle(ChatFormatting.WHITE);
        return List.of(Component.translatable("createfactorycontroller.connection.info.state", stateName)
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean setValue(ConnectionValue value) {
        State next = (State) value;
        if (next == this.state) return false;
        this.state = next;
        return true;
    }

    @Override
    public ConnectionValue value() {
        return state;
    }

    @Override
    public CompoundTag toNBT() {
        CompoundTag tag = super.toNBT();
        tag.putString("State", state.name());
        return tag;
    }

    @Override
    public CompoundTag toExportNBT() {
        return super.toNBT();
    }

    @Override
    protected void writeClientExtra(net.minecraft.network.RegistryFriendlyByteBuf buf) {
        io.github.nbcss.createfactorycontroller.content.component.SyncCodecs.writeEnum(buf, state);
    }

    private RedstoneConnection(CompoundTag tag) {
        super(tag);
        this.state = tag.contains("State") ? State.valueOf(tag.getString("State"))
                : tag.getBoolean("Powered") ? State.POWERED : State.UNPOWERED;
    }

    public static RedstoneConnection fromNBT(CompoundTag tag) {
        return new RedstoneConnection(tag);
    }
}
