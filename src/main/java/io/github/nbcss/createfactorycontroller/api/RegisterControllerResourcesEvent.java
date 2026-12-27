package io.github.nbcss.createfactorycontroller.api;

import com.mojang.logging.LogUtils;
import io.github.nbcss.createfactorycontroller.content.compat.ResourceKeys;
import io.github.nbcss.createfactorycontroller.content.component.ComponentRegistry;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.connection.Connection;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionColors;
import io.github.nbcss.createfactorycontroller.content.component.connection.ConnectionState;
import io.github.nbcss.createfactorycontroller.content.component.gauge.VirtualGaugeBehaviour;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.Event;
import net.neoforged.fml.event.IModBusEvent;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.function.UnaryOperator;

/**
 * Registers resource types, keys and gauges with the Factory Controller. Fired once on every mod event bus during
 * common setup, on both sides, after item registration. Register only while handling it, types before the keys and
 * gauges that use them.
 *
 * <pre>{@code
 * modBus.addListener(RegisterControllerResourcesEvent.class, e -> {
 *     e.registerResourceType(ENERGY);   // or a built-in: ResourceType.FLUID / GAS
 *     e.registerKeys(ENERGY_KEYS);
 *     e.registerGauge(GaugeConfiguration.builder("MYMOD_ENERGY_GAUGE", MY_GAUGE_ID).keys(ENERGY_KEYS).build());
 * });
 * }</pre>
 */
public final class RegisterControllerResourcesEvent extends Event implements IModBusEvent {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Adds a resource type and its units. A taken type or unit id is logged and skipped. */
    public void registerResourceType(ResourceType type) {
        ResourceType.register(type);
    }

    /** Adds keys; every registered provider's keys measure as its type. Keys of an unregistered type are skipped. */
    public void registerKeys(ResourceKeyProvider provider) {
        if (ResourceType.isRegistered(provider.type())) ResourceKeys.register(provider);
        else LOGGER.warn("Skipping controller keys {}: resource type {} isn't registered.", provider, provider.type());
    }

    /** Adds a board gauge. A duplicate id, an unregistered item or an item already used by a component is logged and
     *  skipped. */
    public void registerGauge(GaugeConfiguration configuration) {
        ComponentRegistry.registerGauge(configuration);
    }

    /**
     * Adds a board component built on this mod's internal behaviour classes, for what {@link #registerGauge} can't
     * express. <b>Unsupported:</b> those classes, their save and client-sync formats and the meaning of every field
     * and overridable method change between versions without notice, so pin the exact Factory Controller version.
     * A {@link VirtualGaugeBehaviour} subclass gets the gauge widget and screens; any other component also needs a
     * client widget from {@code ComponentWidgetRegistry.register} (client side). A taken id, no item, or an
     * unregistered or already used item is logged and skipped.
     */
    @ApiStatus.Experimental
    public void registerComponentType(VirtualComponentBehaviour.Type type) {
        ComponentRegistry.tryRegisterType(type);
    }

    /**
     * Adds a connection subtype of a built-in signal type ({@code RedstoneConnection.TYPE}, {@code NumberConnection.TYPE}
     * or {@code TextConnection.TYPE}), e.g. a "reset" redstone connection. It carries the parent's value; every
     * component that can source the parent can source it, and only ports declared for it receive it. A port declared
     * for it adds to the source side inherited from the parent's port. {@code validateAsSource} receives the
     * subtype if the source declares it in any role, otherwise the parent.
     * {@code colors} may set the identity colour and recolour any of the parent's
     * {@link ConnectionState}s; the rest are inherited. The display name is the lang key
     * {@code <namespace>.connection.type.<path>}. A taken id, another parent, or an override of a state the parent lacks
     * is logged and skipped (null).
     * <b>Unsupported</b> like {@link #registerComponentType}: {@code Connection.Type}, {@code ConnectionState} and
     * {@code ConnectionColors} change between versions without notice.
     */
    @ApiStatus.Experimental
    @Nullable
    public Connection.Type registerConnectionSubtype(ResourceLocation id, Connection.Type parent,
                                                     UnaryOperator<ConnectionColors> colors) {
        return Connection.Type.registerSubtype(id, parent, colors.apply(ConnectionColors.EMPTY));
    }
}
