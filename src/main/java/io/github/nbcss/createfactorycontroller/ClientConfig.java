package io.github.nbcss.createfactorycontroller;

import io.github.nbcss.createfactorycontroller.content.ComponentTooltipStyle;
import io.github.nbcss.createfactorycontroller.content.SearchHighlightMode;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client-side, per-installation persisted settings (stored in {@code config/createfactorycontroller-client.toml}).
 */
public final class ClientConfig {

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<String> CONTROLLER_BACKGROUND;
    public static final ModConfigSpec.BooleanValue UPSCALE_BACKGROUND_TEXTURE;
    public static final ModConfigSpec.BooleanValue ALWAYS_SHOW_LABEL;
    public static final ModConfigSpec.BooleanValue SHOW_REDSTONE_LINK_SIGNAL_STRENGTH_LABEL;
    public static final ModConfigSpec.BooleanValue DYNAMIC_LABEL_SCALING;
    public static final ModConfigSpec.BooleanValue CHECK_INGREDIENTS_ON_SEND;
    public static final ModConfigSpec.BooleanValue ORDER_FROM_MATERIAL_LIST;
    public static final ModConfigSpec.BooleanValue COMPACT_RECIPE_COUNT_FONT;
    public static final ModConfigSpec.BooleanValue HIDE_MISSING_LINK_WARNING;
    public static final ModConfigSpec.BooleanValue RENDER_CONNECTED_COMPONENT_OUTLINES;
    public static final ModConfigSpec.BooleanValue ENABLE_SMOOTH_ANIMATION;
    public static final ModConfigSpec.BooleanValue FAST_ICON_RENDERING;
    public static final ModConfigSpec.IntValue CONNECTION_TOOLTIP_DELAY;
    public static final ModConfigSpec.EnumValue<ComponentTooltipStyle> COMPONENT_TOOLTIP_STYLE;
    public static final ModConfigSpec.IntValue ENHANCED_TOOLTIP_BACKGROUND_OPACITY;
    public static final ModConfigSpec.IntValue CONTROLLER_SCREEN_SIDE_MARGIN;
    public static final ModConfigSpec.IntValue SEARCH_VEIL_OPACITY;
    public static final ModConfigSpec.EnumValue<SearchHighlightMode> SEARCH_HIGHLIGHT_MODE;
    public static final ModConfigSpec.DoubleValue MAX_SCREEN_ZOOM_FACTOR;
    public static final ModConfigSpec.DoubleValue MIN_SCREEN_ZOOM_FACTOR;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        CONTROLLER_BACKGROUND = builder
                .comment("Background texture path of Controller Screen. The texture file must locate in 'createfactorycontroller/textures/gui/controller_background/' path, and in 16 pixel resolution.")
                .translation("createfactorycontroller.config.controller_background")
                .define("controllerBackground", "plain_cardboard");
        UPSCALE_BACKGROUND_TEXTURE = builder
                .comment("Upscale controller background texture tiles to 2x2 component size.")
                .translation("createfactorycontroller.config.upscale_background_texture")
                .define("upscaleBackgroundTexture", false);
        ALWAYS_SHOW_LABEL = builder
                .comment("Show the count label on every gauge in the controller interface, instead of only the hovered gauge.")
                .translation("createfactorycontroller.config.always_show_label")
                .define("alwaysShowLabel", true);
        SHOW_REDSTONE_LINK_SIGNAL_STRENGTH_LABEL = builder
                .comment("Show the current signal strength on Redstone Link components in the Controller GUI.")
                .translation("createfactorycontroller.config.show_redstone_link_signal_strength_label")
                .define("showRedstoneLinkSignalStrengthLabel", false);
        DYNAMIC_LABEL_SCALING = builder
                .comment("Shrink a gauge's count label when it is too wide for the gauge.")
                .translation("createfactorycontroller.config.dynamic_label_scaling")
                .define("dynamicLabelScaling", true);
        CHECK_INGREDIENTS_ON_SEND = builder
                .comment("Show the ingredient-availability tooltip when hovering the Stock Keeper's Send button over",
                        "an order containing Production Patterns. Must also be enabled in the server config.")
                .translation("createfactorycontroller.config.check_ingredients")
                .define("checkIngredientsOnSend", false);
        ORDER_FROM_MATERIAL_LIST = builder
                .comment("When right-clicking a Stock Keeper with a material list (clipboard), request a Production",
                        "Order for any listed item that is short in stock but producible by an orderable gauge on the",
                        "network — instead of only requesting the in-stock amount.")
                .translation("createfactorycontroller.config.order_from_material_list")
                .define("orderFromMaterialList", true);
        COMPACT_RECIPE_COUNT_FONT = builder
                .comment("Draw input/output item counts in the recipe config screen with Create's compact number",
                        "sprite (the same glyphs as the stock icon) instead of the vanilla item-count font.")
                .translation("createfactorycontroller.config.compact_recipe_count_font")
                .define("compactRecipeCountFont", true);
        HIDE_MISSING_LINK_WARNING = builder
                .comment("Hide the missing logistics-link warning indicators in the Controller GUI.")
                .translation("createfactorycontroller.config.hide_missing_link_warning")
                .define("hideMissingLinkWarning", false);
        RENDER_CONNECTED_COMPONENT_OUTLINES = builder
                .comment("Show outlines on components connected to the hovered component or connection in the Controller GUI.")
                .translation("createfactorycontroller.config.colored_connected_component_outlines")
                .define("coloredConnectedComponentOutlines", true);
        ENABLE_SMOOTH_ANIMATION = builder
                .comment("Enable smooth animations in the Controller GUI.")
                .translation("createfactorycontroller.config.enable_smooth_animation")
                .define("enableSmoothAnimation", true);
        FAST_ICON_RENDERING = builder
                .comment("Draw gauge item icons in the Controller GUI from cached images. Faster on large boards, but icons may look blur or incorrect.")
                .translation("createfactorycontroller.config.fast_icon_rendering")
                .define("fastIconRendering", false);
        CONNECTION_TOOLTIP_DELAY = builder
                .comment("Delay in milliseconds before a hovered connection's tooltip appears.")
                .translation("createfactorycontroller.config.connection_tooltip_delay")
                .defineInRange("connectionTooltipDelay", 250, 0, 1000);
        COMPONENT_TOOLTIP_STYLE = builder
                .comment("Style of component and connection tooltips in the Controller GUI.")
                .translation("createfactorycontroller.config.component_tooltip_style")
                .defineEnum("componentTooltipStyle", ComponentTooltipStyle.ENHANCED);
        ENHANCED_TOOLTIP_BACKGROUND_OPACITY = builder
                .comment("Background opacity of Enhanced-style component and connection tooltips.")
                .translation("createfactorycontroller.config.enhanced_tooltip_background_opacity")
                .defineInRange("enhancedTooltipBackgroundOpacity", 191, 0, 255);   // 75%
        CONTROLLER_SCREEN_SIDE_MARGIN = builder
                .comment("Horizontal margin (in pixels) kept on each side of the Controller screen.")
                .translation("createfactorycontroller.config.controller_screen_side_margin")
                .defineInRange("controllerScreenSideMargin", 160, 40, 200);
        SEARCH_VEIL_OPACITY = builder
                .comment("Opacity of the shade over non-matching board while searching.")
                .translation("createfactorycontroller.config.search_veil_opacity")
                .defineInRange("searchVeilOpacity", 160, 0, 255);
        SEARCH_HIGHLIGHT_MODE = builder
                .comment("Render highlight outline in which search results.")
                .translation("createfactorycontroller.config.search_highlight_mode")
                .defineEnum("searchHighlightMode", SearchHighlightMode.FOCUS_ONLY);
        MAX_SCREEN_ZOOM_FACTOR = builder
                .comment("How far the Controller screen can zoom in, relative to the default view.")
                .translation("createfactorycontroller.config.max_screen_zoom_factor")
                .defineInRange("maxScreenZoomFactor", 2.0, 1.0, 8.0);
        MIN_SCREEN_ZOOM_FACTOR = builder
                .comment("How far the Controller screen can zoom out, relative to the default view.")
                .translation("createfactorycontroller.config.min_screen_zoom_factor")
                .defineInRange("minScreenZoomFactor", 0.25, 0.05, 1.0);
        SPEC = builder.build();
    }

    private ClientConfig() {}

    public static boolean alwaysShowLabel() {
        return ALWAYS_SHOW_LABEL.get();
    }

    public static boolean showRedstoneLinkSignalStrengthLabel() {
        return SHOW_REDSTONE_LINK_SIGNAL_STRENGTH_LABEL.get();
    }

    public static boolean upscaleBackgroundTexture() {
        return UPSCALE_BACKGROUND_TEXTURE.get();
    }

    public static boolean dynamicLabelScaling() {
        return DYNAMIC_LABEL_SCALING.get();
    }

    public static boolean checkIngredientsOnSend() {
        return CHECK_INGREDIENTS_ON_SEND.get();
    }

    public static boolean orderFromMaterialList() {
        return ORDER_FROM_MATERIAL_LIST.get();
    }

    public static boolean compactRecipeCountFont() {
        return COMPACT_RECIPE_COUNT_FONT.get();
    }

    public static boolean hideMissingLinkWarning() {
        return HIDE_MISSING_LINK_WARNING.get();
    }

    public static boolean renderConnectedComponentOutlines() {
        return RENDER_CONNECTED_COMPONENT_OUTLINES.get();
    }

    public static boolean enableSmoothAnimation() {
        return ENABLE_SMOOTH_ANIMATION.get();
    }

    public static boolean fastIconRendering() {
        return FAST_ICON_RENDERING.get();
    }

    public static int connectionTooltipDelay() {
        return CONNECTION_TOOLTIP_DELAY.get();
    }

    public static ComponentTooltipStyle componentTooltipStyle() {
        return COMPONENT_TOOLTIP_STYLE.get();
    }

    public static int enhancedTooltipBackgroundOpacity() {
        return ENHANCED_TOOLTIP_BACKGROUND_OPACITY.get();
    }

    public static int controllerScreenSideMargin() {
        return CONTROLLER_SCREEN_SIDE_MARGIN.get();
    }

    public static int searchVeilOpacity() {
        return SEARCH_VEIL_OPACITY.get();
    }

    public static SearchHighlightMode searchHighlightMode() {
        return SEARCH_HIGHLIGHT_MODE.get();
    }

    public static double maxScreenZoomFactor() {
        return MAX_SCREEN_ZOOM_FACTOR.get();
    }

    public static double minScreenZoomFactor() {
        return MIN_SCREEN_ZOOM_FACTOR.get();
    }

    public static String getControllerBackground() {
        return CONTROLLER_BACKGROUND.get();
    }

    /** The spec's default background name (used by the settings screen's Reset button). */
    public static String defaultControllerBackground() {
        return CONTROLLER_BACKGROUND.getDefault();
    }

    public static void setControllerBackground(String name) {
        CONTROLLER_BACKGROUND.set(name);
    }

    public static void save() {
        if (SPEC.isLoaded()) SPEC.save();
    }

    /** Flips the setting and persists it; returns the new value. Safe to call only once the config is loaded. */
    public static boolean toggleAlwaysShowLabel() {
        boolean next = !ALWAYS_SHOW_LABEL.get();
        ALWAYS_SHOW_LABEL.set(next);
        return next;
    }
}
