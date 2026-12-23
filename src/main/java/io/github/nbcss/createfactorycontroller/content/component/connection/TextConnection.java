package io.github.nbcss.createfactorycontroller.content.component.connection;

import io.github.nbcss.createfactorycontroller.content.block.ComponentHolder;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;

import java.util.List;
import java.util.stream.Collectors;

/**
 * A text connection carrying a string {@link #text}.
 */
public class TextConnection extends Connection {
    public static final int COLOR = 0x399e43;
    /** Longest text an edge carries; {@link TextValue} truncates anything beyond it. */
    public static final int MAX_LENGTH = 1024;
    private static final int FLASH_COLOR = 0xC9FFCF;
    private static final int TOOLTIP_LENGTH = 40;

    public static final Type TYPE = new Type("TEXT", COLOR) {
        @Override
        public Connection create(VirtualComponentBehaviour source, VirtualComponentBehaviour sink) {
            return new TextConnection(source.position(), sink.position());
        }

        @Override
        public Connection fromNBT(CompoundTag tag) {
            return TextConnection.fromNBT(tag);
        }

        @Override
        public Connection fromClient(RegistryFriendlyByteBuf buf,
                                     VirtualComponentPosition from, VirtualComponentPosition to, int arrowBendMode) {
            TextConnection c = new TextConnection(from, to);
            c.arrowBendMode = arrowBendMode;
            c.text = buf.readUtf(MAX_LENGTH);
            return c;
        }
    };

    /** The transported text (source → sink). Runtime state, wrapped as {@link TextValue} on the signal bus. */
    public record TextValue(String text) implements ConnectionValue {
        public TextValue {
            text = StringUtil.truncateStringIfNecessary(text, MAX_LENGTH, false);
        }
    }

    private String text = "";
    private long lastUpdateTick = -1;

    public TextConnection(VirtualComponentPosition from, VirtualComponentPosition to) {
        super(TYPE, from, to);
    }

    /** The raw text on this edge ({@link #value()} wraps it for the generic bus). Never null; empty = no text. */
    public String text() {
        return text;
    }

    /** The non-empty texts of {@code edges} joined in order, capped at {@code maxLength}. */
    public static String join(List<Connection> edges, String separator, int maxLength) {
        String joined = edges.stream()
                .map(c -> c instanceof TextConnection tc ? tc.text : "")
                .filter(text -> !text.isEmpty())
                .collect(Collectors.joining(separator));
        return StringUtil.truncateStringIfNecessary(joined, maxLength, false);
    }

    @Override
    public int getConnectionColor(ComponentHolder holder) {
        return COLOR;
    }

    @Override
    public int getFlashColor(ComponentHolder holder) {
        return FLASH_COLOR;
    }

    @Override
    public long getFlashTick(ComponentHolder holder, long gameTime) {
        return lastUpdateTick < 0 ? -1 : gameTime - lastUpdateTick;
    }

    @Override
    public void onClientSynced(Connection previous, long gameTime) {
        if (!(previous instanceof TextConnection old)) return;
        lastUpdateTick = old.text.equals(text) ? old.lastUpdateTick : gameTime;
    }

    @Override
    public List<Component> getInfoTooltip(ComponentHolder holder) {
        String preview = StringUtil.truncateStringIfNecessary(text.replaceAll("\\s+", " "), TOOLTIP_LENGTH, true);
        return List.of(Component.translatable("createfactorycontroller.connection.info.text",
                        Component.literal("'" + preview + "'").withStyle(ChatFormatting.WHITE))
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean setValue(ConnectionValue value) {
        String next = ((TextValue) value).text();
        if (next.equals(this.text)) return false;
        this.text = next;
        return true;
    }

    @Override
    public ConnectionValue value() {
        return new TextValue(text);
    }

    @Override
    public CompoundTag toNBT() {
        CompoundTag tag = super.toNBT();
        tag.putString("Text", text);
        return tag;
    }

    @Override
    public CompoundTag toExportNBT() {
        return super.toNBT();   // the carried text is runtime, not blueprint config
    }

    @Override
    protected void writeClientExtra(RegistryFriendlyByteBuf buf) {
        buf.writeUtf(text, MAX_LENGTH);
    }

    private TextConnection(CompoundTag tag) {
        super(tag);
        this.text = new TextValue(tag.getString("Text")).text();
    }

    public static TextConnection fromNBT(CompoundTag tag) {
        return new TextConnection(tag);
    }
}
