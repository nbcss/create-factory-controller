package io.github.nbcss.createfactorycontroller.content.gui.widget;

import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Chrome drawn over a board screen, hit-tested and tooltipped through one ordered list (top-most first). */
public interface ControllerScreenElement {
    boolean isMouseOver(double x, double y);

    /** Whether the board beneath this point is unreachable (hover, clicks, pan). */
    default boolean blocksCanvas(double x, double y) {
        return isMouseOver(x, y);
    }

    /** Lines to show while hovered, or empty for none. */
    default List<FormattedCharSequence> tooltipAt(double x, double y) {
        return List.of();
    }

    /** A click offered before the board's own handling; true consumes it. Every click reaches each element in
     *  order until consumed, so one may react to clicks elsewhere (e.g. blur). Widgets registered as screen
     *  children take their own clicks the vanilla way instead. */
    default boolean clickAt(double x, double y, int button) {
        return false;
    }

    /** A scroll offered before the board's own handling; true consumes it. */
    default boolean scrollAt(double x, double y, double scrollY) {
        return false;
    }
}
