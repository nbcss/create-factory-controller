package io.github.nbcss.createfactorycontroller.content.gui.screen.controller;

import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import io.github.nbcss.createfactorycontroller.content.gui.screen.ConnectionPathResolver;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.states.DragSelectionState;
import io.github.nbcss.createfactorycontroller.content.gui.widget.CollapsiblePlayerInventory;
import io.github.nbcss.createfactorycontroller.content.helper.Rect2i;
import net.minecraft.util.Mth;
import org.joml.Vector2d;
import org.joml.Vector2i;

import java.util.Collection;
import java.util.List;

import static io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen.CANVAS_COMPONENT_SIZE;
import static io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen.MIN_ZOOM_LEVEL;

/** Locates board contents on a controller screen and aims its camera from outside, as ponder scenes do. */
public record BoardView(FactoryControllerScreen screen) {

    public CollapsiblePlayerInventory inventory() {
        return screen.playerInventory;
    }

    public Vector2d network() {
        return new Vector2d(screen.networkSelector.getX() + screen.networkSelector.getWidth() / 2.,
                screen.networkSelector.getY() + screen.networkSelector.getHeight() / 2.);
    }

    public Vector2d warning() {
        return new Vector2d(screen.indicatorColumn.getX() + 10, screen.indicatorColumn.getY() + 6);
    }

    public Vector2d blueprint() {
        return new Vector2d(screen.toolbar.x() + 10, screen.toolbar.y() + 30);
    }

    public Vector2d search() {
        return new Vector2d(screen.toolbar.x() - 11, screen.toolbar.y() + 10);
    }

    public boolean scrollNetwork(int direction) {
        return screen.networkSelector.scrollSelection(direction);
    }

    public void search(String term) {
        screen.search.setQuery(term);
    }

    public VirtualComponentPosition stepSearch(boolean backward) {
        screen.search.step(backward);
        var centre = screen.viewport.getCenter();
        return new VirtualComponentPosition(Mth.floor(centre.x() / CANVAS_COMPONENT_SIZE),
                Mth.floor(centre.y() / CANVAS_COMPONENT_SIZE));
    }

    public void cycleType(VirtualComponentPosition other, int direction) {
        screen.connectionMode.cycleType(screen.getMenu(), other, direction);
    }

    public void highlight(Connection wire) {
        screen.selectedConnection = wire;
    }

    public void endPreview() {
        screen.connectionMode.clear();
        screen.pendingRelocateTarget = null;
        screen.clearPersistentPrompt();
    }

    public void startSelection(VirtualComponentPosition cell) {
        Vector2d start = canvasPoint(cell);
        screen.dragSelection = new DragSelectionState(start.x, start.y, true);
    }

    public void finishSelection(VirtualComponentPosition cell) {
        screen.dragSelection.applyTo(screen.selected, screen.occupiedCells(), canvasPoint(cell), CANVAS_COMPONENT_SIZE);
        screen.dragSelection = null;
    }

    public void select(VirtualComponentPosition cell, boolean selected) {
        if (selected) screen.selected.add(cell);
        else screen.selected.remove(cell);
    }

    public void startMove(VirtualComponentPosition cell) {
        screen.batchMove.begin(cell);
    }

    private static Vector2d canvasPoint(VirtualComponentPosition pos) {
        return new Vector2d(pos.x() + 0.5, pos.y() + 0.5).mul(CANVAS_COMPONENT_SIZE);
    }

    /** Where {@code pos}'s cell centre currently is on the screen. */
    public Vector2d cellCentre(VirtualComponentPosition pos) {
        return screen.canvasToScreen(canvasPoint(pos), new Vector2d(screen.canvasCenter()));
    }

    /** Where the middle of the given wire's path currently is on the screen. */
    public Vector2d wireCentre(Connection wire) {
        List<Vector2i> path = ConnectionPathResolver.resolvePath(wire, screen.occupiedCells());
        double remaining = 0;
        for (int i = 1; i < path.size(); i++) remaining += path.get(i).distance(path.get(i - 1)) / 2;
        Vector2d middle = new Vector2d(path.getFirst());
        for (int i = 1; i < path.size() && remaining > 0; i++) {
            double length = path.get(i).distance(path.get(i - 1));
            middle.set(path.get(i - 1)).lerp(new Vector2d(path.get(i)), Math.min(1, remaining / length));
            remaining -= length;
        }
        return screen.canvasToScreen(middle.add(0.5, 0.5).mul(CANVAS_COMPONENT_SIZE), new Vector2d(screen.canvasCenter()));
    }

    /** The largest view, up to {@code maxZoomLevel}, showing all of {@code cells} between the network selector and the
     *  collapsed player inventory. */
    public Viewport viewFitting(Collection<VirtualComponentPosition> cells, int maxZoomLevel) {
        if (cells.isEmpty()) return new Viewport();
        Vector2d min = new Vector2d(Double.MAX_VALUE), max = new Vector2d(-Double.MAX_VALUE);
        for (VirtualComponentPosition cell : cells) {
            min.min(new Vector2d(cell.x(), cell.y()));
            max.max(new Vector2d(cell.x() + 1, cell.y() + 1));
        }
        Rect2i canvas = screen.canvasArea();
        Rect2i free = Rect2i.fromBounds(canvas.minX(), screen.networkSelector.getY() + screen.networkSelector.getHeight(),
                canvas.maxX(), screen.playerInventory.collapsedY());   // expanding it must not move the board
        // Half a cell of margin on every side
        Vector2d size = new Vector2d(max).sub(min).add(1, 1).mul(CANVAS_COMPONENT_SIZE);
        double zoom = Math.min(free.w() / size.x, Math.max(1, free.h()) / size.y);
        Viewport view = new Viewport();
        view.setZoomLevel(Mth.clamp(Mth.floor(10 * Math.log(zoom / 2) / Math.log(2)), MIN_ZOOM_LEVEL, maxZoomLevel));
        Vector2d offset = new Vector2d(free.topLeft().add(free.bottomRight())).div(2).sub(new Vector2d(screen.canvasCenter()));
        return view.setCenter(min.add(max).mul(CANVAS_COMPONENT_SIZE / 2.).sub(offset.div(view.getZoomFactor())));
    }

    public void setView(Viewport view) {
        screen.viewport.set(view);
    }
}
