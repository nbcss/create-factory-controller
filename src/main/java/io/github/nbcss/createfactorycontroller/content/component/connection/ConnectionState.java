package io.github.nbcss.createfactorycontroller.content.component.connection;

/**
 * A coloured state of a connection kind (e.g. powered / unpowered). {@link Connection.Type#colorOf} resolves its colour,
 * so a subtype can recolour any state of its parent through {@link ConnectionColors}.
 */
public interface ConnectionState {
    int defaultColor();
}
