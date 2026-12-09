package io.github.nbcss.createfactorycontroller.api;

/**
 * Turns world factory panels into this gauge when a Schematic-and-Quill selection is imported into a blueprint.
 * A panel whose block's item is the gauge item imports as this gauge without {@link #claims}; any other panel does
 * only when claimed. Without an importer, panels import from Create's panel fields as they are.
 */
public interface SchematicImporter {

    /**
     * Whether a world panel whose block isn't this gauge's item is this gauge. The first registered gauge to claim
     * a panel wins. Only {@link SchematicPanel}'s world inputs are set here.
     */
    default boolean claims(SchematicPanel panel) {
        return false;
    }

    /**
     * Adjusts the settings, which arrive filled from Create's panel fields: the filter (a fluid re-wrapped into this
     * gauge's keys), the target and output in base units, the unit from the up-to flag, address, promise interval and
     * crafting arrangement. Read the mod's own data from {@link SchematicPanel#panelTag()} here.
     */
    default void read(SchematicPanel panel) {
    }
}
