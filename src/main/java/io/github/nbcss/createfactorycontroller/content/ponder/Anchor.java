package io.github.nbcss.createfactorycontroller.content.ponder;

import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2d;

import java.util.function.Function;

/** A spot in the demo GUI. Located anew every frame, so it follows camera moves and window resizes. */
@FunctionalInterface
public interface Anchor {
    /** Null while there is nothing to point at, such as a spot on a component screen that is not shown. */
    @Nullable Vector2d locate(ControllerSession session);

    static Anchor cell(VirtualComponentPosition pos) {
        return session -> session.view.cellCentre(pos);
    }

    static Anchor wire(VirtualComponentPosition from, VirtualComponentPosition to, Connection.Type type) {
        return session -> {
            var sink = session.menu.componentAt(to);
            if (sink == null || session.menu.componentAt(from) == null) return null;
            Connection wire = sink.incomingConnection(from, type);
            return wire == null ? session.view.cellCentre(to) : session.view.wireCentre(wire);
        };
    }

    /** A spot on a component screen. */
    static <T extends Screen> Anchor on(Class<T> type, Function<T, Vector2d> position) {
        return session -> type.isInstance(session.screen()) ? position.apply(type.cast(session.screen())) : null;
    }
}
