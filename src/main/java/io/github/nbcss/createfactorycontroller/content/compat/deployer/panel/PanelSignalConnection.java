package io.github.nbcss.createfactorycontroller.content.compat.deployer.panel;

import io.github.nbcss.createfactorycontroller.content.block.ComponentHolder;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionValue;
import net.liukrast.deployer.lib.logistics.board.connection.ConnectionLine;
import net.liukrast.deployer.lib.logistics.board.connection.PanelConnection;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class PanelSignalConnection extends Connection {
    private static final int DEFAULT_COLOR = 0x888898;

    public record RawValue(@Nullable Object value) implements ConnectionValue {}

    public static final class SignalType<T> extends Type {
        private final ResourceLocation id;
        private final PanelConnection<T> connection;
        @Nullable
        private final Type source;

        SignalType(ResourceLocation id, PanelConnection<T> connection, @Nullable Type source) {
            super(id.toString(), DEFAULT_COLOR);
            this.id = id;
            this.connection = connection;
            this.source = source;
        }

        @Override
        public Type sourceType() {
            return source == null ? this : source;
        }

        @Override
        public int color() {
            return source == null ? DEFAULT_COLOR : colorOf(PanelSignals.sample(source));
        }

        int colorOf(@Nullable ConnectionValue value) {
            return PanelSignals.read(connection, value)
                    .map(v -> ConnectionLine.unpackColor(connection.getColor(v))).orElse(DEFAULT_COLOR);
        }

        @Override
        public Component displayName() {
            return Component.translatable(id.toLanguageKey("panel_connection"))
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(color())));
        }

        @Override
        public Connection create(VirtualComponentBehaviour source, VirtualComponentBehaviour sink) {
            return new PanelSignalConnection(this, source.position(), sink.position(), -1);
        }

        @Override
        public Connection fromNBT(CompoundTag tag) {
            return new PanelSignalConnection(this, VirtualComponentPosition.fromNBT(tag.getCompound("From")),
                    VirtualComponentPosition.fromNBT(tag.getCompound("To")), tag.getInt("ArrowBendMode"));
        }

        @Override
        public Connection fromClient(RegistryFriendlyByteBuf buf, VirtualComponentPosition from,
                                     VirtualComponentPosition to, int arrowBendMode) {
            PanelSignalConnection connection = new PanelSignalConnection(this, from, to, arrowBendMode);
            connection.color = buf.readInt();
            return connection;
        }
    }

    @Nullable
    private ConnectionValue value;
    private int color = DEFAULT_COLOR;

    private PanelSignalConnection(SignalType<?> type, VirtualComponentPosition from, VirtualComponentPosition to,
                                  int arrowBendMode) {
        super(type, from, to, arrowBendMode);
    }

    @Override
    public boolean setValue(ConnectionValue next) {
        if (next.equals(value)) return false;
        value = next;
        color = ((SignalType<?>) type).colorOf(next);
        return true;
    }

    @Override
    @Nullable
    public ConnectionValue value() {
        return value;
    }

    @Override
    public int getConnectionColor(ComponentHolder holder) {
        return color;
    }

    @Override
    public List<Component> getInfoTooltip(ComponentHolder holder) {
        return List.of();
    }

    @Override
    public CompoundTag toExportNBT() {
        return super.toNBT();
    }

    @Override
    protected void writeClientExtra(RegistryFriendlyByteBuf buf) {
        buf.writeInt(color);
    }
}
