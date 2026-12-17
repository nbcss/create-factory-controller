package io.github.nbcss.createfactorycontroller.content.ponder;

import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import io.github.nbcss.createfactorycontroller.content.gui.widget.HelpButton;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2d;

import java.util.function.Function;

/** A spot in the demo GUI. Located anew every frame, so it follows camera moves and window resizes. */
@FunctionalInterface
public interface Anchor {
    /** Null while there is nothing to point at, such as a spot on a component screen that is not shown. */
    @Nullable Vector2d locate(ControllerSession session);

    static Anchor element(Function<ControllerSession, LayoutElement> lookup) {
        return session -> {
            LayoutElement element = lookup.apply(session);
            return element == null ? null : new Vector2d(element.getX() + element.getWidth() / 2.,
                    element.getY() + element.getHeight() / 2.);
        };
    }

    static Anchor cursor() {
        return ControllerSession::cursor;
    }

    /** A spot that stays put on screen while the board moves beneath it. */
    static Anchor fromCentre(int x, int y) {
        return session -> new Vector2d(session.board.width / 2. + x, session.board.height / 2. + y);
    }

    static Anchor cell(VirtualComponentPosition pos) {
        return element(session -> session.view.getCellBounds(pos));
    }

    static Anchor slot(int column) {
        return element(session -> session.view.inventory().getHotbarSlot(column));
    }

    static Anchor help() {
        return element(session -> {
            for (var widget : session.screen().children())
                if (widget instanceof HelpButton help) return help;
            return null;
        });
    }

    static Anchor wire(VirtualComponentPosition from, VirtualComponentPosition to, Connection.Type type) {
        return element(session -> {
            var sink = session.menu.componentAt(to);
            if (sink == null || session.menu.componentAt(from) == null) return null;
            Connection wire = sink.incomingConnection(from, type);
            return wire == null ? session.view.getCellBounds(to) : session.view.getWireMidpointBounds(wire);
        });
    }

    /** A spot on a component screen. */
    static <T extends Screen> Anchor on(Class<T> type, Function<T, LayoutElement> lookup) {
        return element(session -> type.isInstance(session.screen()) ? lookup.apply(type.cast(session.screen())) : null);
    }
}
