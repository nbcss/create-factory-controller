package io.github.nbcss.createfactorycontroller.api.client;

import io.github.nbcss.createfactorycontroller.api.ResourceType;
import io.github.nbcss.createfactorycontroller.content.gui.screen.GaugeStyleData;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;

/**
 * Registers how gauge screens look. Fired once on every mod event bus during client setup, after
 * {@link io.github.nbcss.createfactorycontroller.api.RegisterControllerResourcesEvent}. A gauge's style is laid over
 * its resource type's, which is laid over the item look; registering a key again replaces its style, so addons can
 * restyle the built-ins.
 */
public final class RegisterGaugeScreenStylesEvent extends Event implements IModBusEvent {

    /** The look of every gauge measuring {@code type}. */
    public void register(ResourceType type, GaugeScreenStyle style) {
        GaugeStyleData.register(type, style);
    }

    /** The look of the gauge whose component id is {@code gaugeId} (a {@code GaugeConfiguration} id). */
    public void register(String gaugeId, GaugeScreenStyle style) {
        GaugeStyleData.register(gaugeId, style);
    }
}
