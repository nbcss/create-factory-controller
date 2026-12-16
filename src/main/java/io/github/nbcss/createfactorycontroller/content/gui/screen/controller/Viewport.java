package io.github.nbcss.createfactorycontroller.content.gui.screen.controller;

import org.joml.Vector2d;
import org.joml.Vector2dc;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The pan and zoom state of a viewport.
 */
public class Viewport {
    private final Vector2d center = new Vector2d();
    /** Whole when set by scrolling; fractional only while a ponder camera moves. */
    private double zoomLevel = 0;

    public Viewport() {}

    public Viewport(Viewport source) {
        this();
        set(source);
    }

    public Viewport set(Viewport source) {
        center.set(source.center);
        zoomLevel = source.zoomLevel;
        return this;
    }

    public Vector2dc getCenter() {
        return center;
    }

    public Viewport setCenter(Vector2dc value) {
        center.set(value);
        return this;
    }

    public Viewport translate(Vector2dc offset) {
        center.add(offset);
        return this;
    }

    public double getZoomLevel() {
        return zoomLevel;
    }

    public Viewport setZoomLevel(double value) {
        zoomLevel = value;
        return this;
    }

    public double getZoomFactor() {
        return 2. * Math.pow(2., zoomLevel / 10.);
    }

    /** Maps a screen offset from the viewport center to canvas-world coordinates. */
    public Vector2d screenToCanvas(Vector2dc screen) {
        return new Vector2d(center.x + screen.x() / getZoomFactor(),
                center.y + screen.y() / getZoomFactor());
    }

    /** Maps canvas-world coordinates to a screen offset from the viewport center. */
    public Vector2d canvasToScreen(Vector2dc canvas) {
        double zoom = getZoomFactor();
        return new Vector2d((canvas.x() - center.x) * zoom,
                (canvas.y() - center.y) * zoom);
    }

    /**
     * {@link Viewport} with a changed event that is fired on every mutating method.
     */
    public static class ObservableViewport extends Viewport {

        public ObservableViewport() {
            super();
        }

        public ObservableViewport(Viewport source) {
            this();
            set(source);
        }

        public final Set<Consumer<? super ObservableViewport>> changedEvent = new HashSet<>();

        protected void onChanged() {
            changedEvent.forEach(handler -> handler.accept(this));
        }

        @Override
        public ObservableViewport set(Viewport source) {
            super.set(source);
            onChanged();
            return this;
        }

        @Override
        public ObservableViewport setCenter(Vector2dc value) {
            super.setCenter(value);
            onChanged();
            return this;
        }

        @Override
        public ObservableViewport translate(Vector2dc offset) {
            super.translate(offset);
            onChanged();
            return this;
        }

        @Override
        public ObservableViewport setZoomLevel(double value) {
            super.setZoomLevel(value);
            onChanged();
            return this;
        }
    }
}
