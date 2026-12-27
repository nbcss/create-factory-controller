package io.github.nbcss.createfactorycontroller.content.component.connection;

import com.mojang.logging.LogUtils;
import io.github.nbcss.createfactorycontroller.content.block.ComponentHolder;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.SyncCodecs;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.*;

/**
 * Base for a directed connection on the controller board. Holds only what every connection kind shares — the source,
 * sink and the arrow-bend rendering mode.
 */
public abstract class Connection {
    public final Type type;
    public VirtualComponentPosition from;
    public VirtualComponentPosition to;
    public int arrowBendMode; // -1 = auto; fixed: non-loop 0..3, loop 0..7

    protected Connection(Type type,
                         VirtualComponentPosition from,
                         VirtualComponentPosition to,
                         int arrowBendMode) {
        this.type = type;
        this.from = from;
        this.to = to;
        this.arrowBendMode = arrowBendMode;
    }

    protected Connection(Type type, VirtualComponentPosition from, VirtualComponentPosition to) {
        this(type, from, to, -1);
    }

    public boolean isLoop() {
        return from.equals(to);
    }

    protected Connection(CompoundTag tag) {
        this(
                Type.get(tag.getString("Type")),
                VirtualComponentPosition.fromNBT(tag.getCompound("From")),
                VirtualComponentPosition.fromNBT(tag.getCompound("To")),
                tag.getInt("ArrowBendMode")
        );
    }

    public CompoundTag toNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Type", type.name());
        tag.put("From", from.toNBT());
        tag.put("To", to.toNBT());
        tag.putInt("ArrowBendMode", arrowBendMode);
        return tag;
    }

    /**
     * Writes the persistent configuration that belongs in a component blueprint. Runtime state must be omitted.
     * This is deliberately abstract so every new connection kind has to make an explicit export decision.
     */
    public abstract CompoundTag toExportNBT();

    /** The state that picks this connection's colour, or null for the neutral grey. */
    @Nullable
    protected ConnectionState colorState(ComponentHolder holder) { return null; }

    /** The state that picks this connection's flash colour, or null for none. */
    @Nullable
    protected ConnectionState flashState(ComponentHolder holder) { return null; }

    public int getConnectionColor(ComponentHolder holder) {
        ConnectionState state = colorState(holder);
        return state == null ? 0x888898 : type.colorOf(state);
    }

    public int getFlashColor(ComponentHolder holder) {
        ConnectionState state = flashState(holder);
        return state == null ? 0 : type.colorOf(state);
    }

    /** Ticks since this connection last "flash", for the client flash animation, or -1 for none. */
    public long getFlashTick(ComponentHolder holder, long gameTime) { return -1; }

    /** Whether a flashing connection should also use the flowing wire texture. */
    public boolean hasFlowAnimation() { return false; }

    /** Carries client-only presentation state across a synced connection replacement. */
    public void onClientSynced(@Nullable Connection previous, long gameTime) {}

    /** Accept a value pushed by the source for a signal type; returns whether it changed (drives sink notification in
     *  {@code publish}). Non-signal types carry no signal value and ignore it. */
    public boolean setValue(ConnectionValue value) { return false; }

    /** The value currently transported on this edge, or {@code null} for a non-signal type. */
    @Nullable
    public ConnectionValue value() { return null; }

    /** The tooltip of connection, should include the current state. */
    public List<Component> getInfoTooltip(ComponentHolder holder) { return List.of(); }

    /** Whether this wire may be flipped ({@code from → to} becomes {@code to → from}) */
    public boolean canReverse(ComponentHolder holder) {
        if (isLoop() || !type.reversible()) return false;   // a self-loop has no meaningful direction to flip
        VirtualComponentBehaviour newSource = holder.componentAt(to);
        VirtualComponentBehaviour newSink = holder.componentAt(from);
        return newSource != null && newSink != null
                && ConnectionResolver.validate(type, newSource, newSink).isSuccess();
    }

    @Nullable
    public static Connection fromNBT(CompoundTag tag) {
        var type = Type.get(tag.getString("Type"));
        if (type != null)
            return type.fromNBT(tag);
        else
            return null;
    }

    /** Null-safe wire identity, stable across syncs that replace connection instances. */
    public static boolean sameConnection(@Nullable Connection a, @Nullable Connection b) {
        return a != null && b != null && a.type.equals(b.type) && a.from.equals(b.from) && a.to.equals(b.to);
    }

    // ── Client sync (binary) ──────────────────────────────────────────────────

    public void writeClient(RegistryFriendlyByteBuf buf) {
        if (type.parent() == null) {
            writeBody(buf);
            return;
        }
        // An empty type marks a length-prefixed subtype. Root encodings stay unchanged.
        buf.writeUtf("");
        int start = buf.writerIndex();
        buf.writeInt(0);
        writeBody(buf);
        buf.setInt(start, buf.writerIndex() - start - Integer.BYTES);
    }

    private void writeBody(RegistryFriendlyByteBuf buf) {
        buf.writeUtf(type.name());
        SyncCodecs.writePos(buf, from);
        SyncCodecs.writePos(buf, to);
        buf.writeByte(arrowBendMode);
        writeClientExtra(buf);
    }

    /** Per-kind payload after the shared header. Read back by {@link Type#fromClient}. */
    protected void writeClientExtra(RegistryFriendlyByteBuf buf) {}

    @Nullable
    public static Connection fromClient(RegistryFriendlyByteBuf buf) {
        String name = buf.readUtf();
        boolean framed = name.isEmpty();
        if (framed) {
            int length = buf.readInt();
            buf = new RegistryFriendlyByteBuf(buf.readSlice(length), buf.registryAccess(), buf.getConnectionType());
            name = buf.readUtf();
        }
        Type type = Type.get(name);
        if (framed && (type == null || type.parent() == null)) return null;
        if (type == null) throw new IllegalArgumentException("Unknown unframed connection type " + name);
        VirtualComponentPosition from = SyncCodecs.readPos(buf);
        VirtualComponentPosition to = SyncCodecs.readPos(buf);
        int bend = buf.readByte();
        return type.fromClient(buf, from, to, bend);
    }

    /**
     * The category of a connection between two components. A root type has no parent; a subtype (registered by an
     * add-on) names a root parent, carries the parent's value in the parent's connection class, can be sourced by
     * anything that sources the parent, and is received only by ports declared for it.
     */
    public static abstract class Type {
        private static final Logger LOGGER = LogUtils.getLogger();

        private final String name;
        private final int color;
        @Nullable private final Type parent;
        private final ConnectionColors colors;
        private int registrationOrder = Integer.MAX_VALUE;

        public Type(String name, int color) {
            this(name, color, null, ConnectionColors.EMPTY);
        }

        protected Type(String name, int color, @Nullable Type parent, ConnectionColors colors) {
            this.name = name;
            this.color = color;
            this.parent = parent;
            this.colors = colors;
        }

        public String name() { return name; }

        int registrationOrder() { return registrationOrder; }

        /** The type's own colour: labels, the type cycle and previews. */
        public int color() { return color; }

        @Nullable
        public Type parent() { return parent; }

        /** Whether this is {@code type} or a subtype of it. */
        public boolean isA(Type type) {
            return equals(type) || type.equals(parent);
        }

        /** The states whose colour a subtype may override. */
        public Collection<? extends ConnectionState> states() { return List.of(); }

        /** {@code state}'s colour: this type's override, else the parent's colour, else the state's default. */
        public int colorOf(ConnectionState state) {
            Integer override = colors.get(state);
            if (override != null) return override;
            return parent != null ? parent.colorOf(state) : state.defaultColor();
        }

        /** Short, human-readable name for this connection kind (kind-coloured) */
        public Component displayName() {
            ResourceLocation id = name.indexOf(':') < 0 ? null : ResourceLocation.tryParse(name);
            String key = id == null
                    ? "createfactorycontroller.connection.type." + name.toLowerCase(java.util.Locale.ROOT)
                    : id.getNamespace() + ".connection.type." + id.getPath();
            return Component.translatable(key).withStyle(Style.EMPTY.withColor(TextColor.fromRgb(color)));
        }

        /** A subtype sharing this type's connection class, or null if this type offers none. Package-private so only
         *  the built-in roots can offer subtypes. */
        @Nullable
        Type newSubtype(String name, int color, ConnectionColors colors) { return null; }

        public abstract Connection create(VirtualComponentBehaviour source, VirtualComponentBehaviour sink);
        public abstract Connection fromNBT(CompoundTag tag);

        /** Reconstructs a client edge from {@link Connection#writeClientExtra}; header fields already read. */
        public abstract Connection fromClient(RegistryFriendlyByteBuf buf,
                                              VirtualComponentPosition from,
                                              VirtualComponentPosition to,
                                              int arrowBendMode);

        public Component successMessage(VirtualComponentBehaviour source, VirtualComponentBehaviour sink) {
            return Component.translatable("createfactorycontroller.connection.connected",
                    source.displayName(), sink.displayName()).withStyle(ChatFormatting.GREEN);
        }

        /** Whether a connection of this kind may be direction-flipped by the player. */
        public boolean reversible() { return true; }

        private static final Map<String, Type> REGISTRY = new LinkedHashMap<>();

        public static void registerBuiltInConnections() {
            registerType(LogisticsConnection.TYPE);
            registerType(RedstoneConnection.TYPE);
            registerType(NumberConnection.TYPE);
            registerType(TextConnection.TYPE);
        }

        public static void registerType(Connection.Type type) {
            if (type.name().isEmpty()) throw new IllegalArgumentException("Empty connection type name");
            if (REGISTRY.putIfAbsent(type.name(), type) != null)
                LOGGER.warn("Skipping connection type {}: the name is taken.", type.name());
            else
                type.registrationOrder = REGISTRY.size() - 1;
        }

        /**
         * Registers subtype {@code id} of the root {@code parent}. Not for add-ons: use
         * {@code RegisterControllerResourcesEvent.registerConnectionSubtype}. Returns null (logged) for a taken name, a
         * parent that is not a registered root offering subtypes, or an override of a state the parent lacks.
         */
        @Nullable
        public static Type registerSubtype(ResourceLocation id, Type parent, ConnectionColors colors) {
            String name = id.toString();
            if (REGISTRY.containsKey(name))
                return refuseSubtype(name, "the name is taken");
            if (parent.parent != null || REGISTRY.get(parent.name) != parent)
                return refuseSubtype(name, parent.name + " is not a registered root type");
            for (ConnectionState state : colors.overriddenStates())
                if (!parent.states().contains(state))
                    return refuseSubtype(name, parent.name + " has no state " + state);
            Integer identity = colors.identityColor();
            Type type = parent.newSubtype(name, identity != null ? identity : parent.color, colors);
            if (type == null)
                return refuseSubtype(name, parent.name + " has no subtypes");
            if (type.color == parent.color)
                LOGGER.warn("Connection subtype {} keeps the colour of {}; the type cycle cannot tell them apart.",
                        name, parent.name);
            registerType(type);
            return type;
        }

        @Nullable
        private static Type refuseSubtype(String name, String reason) {
            LOGGER.warn("Skipping connection subtype {}: {}.", name, reason);
            return null;
        }

        public static Collection<Type> values() {
            return REGISTRY.values();
        }

        @Nullable
        public static Type get(String name) {
            return REGISTRY.get(name);
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Type type)) return false;
            return Objects.equals(name, type.name);
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(name);
        }
    }
}
