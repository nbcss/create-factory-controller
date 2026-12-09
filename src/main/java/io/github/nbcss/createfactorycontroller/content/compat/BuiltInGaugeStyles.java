package io.github.nbcss.createfactorycontroller.content.compat;

import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.api.ResourceType;
import io.github.nbcss.createfactorycontroller.api.client.GaugeScreenStyle;
import io.github.nbcss.createfactorycontroller.api.client.RegisterGaugeScreenStylesEvent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The bundled gauge looks, registered through the public API before the event reaches other mods. */
@OnlyIn(Dist.CLIENT)
public final class BuiltInGaugeStyles {

    private BuiltInGaugeStyles() {}

    public static void register(RegisterGaugeScreenStylesEvent event) {
        event.register(ResourceType.GAS, GaugeScreenStyle.builder().helpPalette("gas")
            .recipeBackground(new GaugeScreenStyle.Region(id("textures/gui/gas_configure_recipe.png"), 0, 0, 200, 184))
            // arrow frame bottom-aligned on the static arrow; hitbox = arrow head + label
            .arrow(new GaugeScreenStyle.Arrow(id("textures/gui/gas_gauge_arrow_animation.png"), 134, 64, 42, 22, 22))
            .intervalLabel(new GaugeScreenStyle.IntervalLabel(162, 78, 134, 68, 42, 19))
            .build());

        event.register(BuiltInResources.CFL_GAUGE_ID, GaugeScreenStyle.builder().helpPalette("fluid")
            // default layout recoloured (title band only), so the default arrow, label and hitbox fit
            .recipeBackground(new GaugeScreenStyle.Region(id("textures/gui/fluid_configure_recipe.png"), 0, 0, 200, 184))
            .setFilterBackground(new GaugeScreenStyle.Region(
                ResourceLocation.fromNamespaceAndPath(BuiltInResources.CFL, "textures/gui/requester.png"), 16, 160, 256, 256))
            // CFL's own gauge screen shows its fluid package
            .packageItem(ResourceLocation.fromNamespaceAndPath(BuiltInResources.CFL, "fluid_package"))
            .build());
        event.register(BuiltInResources.CCB_GAUGE_ID, GaugeScreenStyle.builder()
            .setFilterBackground(new GaugeScreenStyle.Region(ResourceLocation.fromNamespaceAndPath(BuiltInResources.CCB,
                "textures/gui/gas_factory_gauge_set_gas.png"), 0, 0, 256, 256))
            // CCB's own gauge screen shows this balloon (BalloonStyles.createDefaultBalloon)
            .packageItem(ResourceLocation.fromNamespaceAndPath(BuiltInResources.CCB, "balloon_10x12"))
            .filterHint("createfactorycontroller.gui.set_item.filter_tip_gas_only")
            .build());
        // Repackaged's own screen keeps Create's box; its fluid actually travels in copper bottles.
        event.register(BuiltInResources.REPACKAGED_GAUGE_ID, GaugeScreenStyle.builder()
            .packageItem(ResourceLocation.fromNamespaceAndPath(BuiltInResources.REPACKAGED, "copper_bottle_8x12"))
            .build());
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, path);
    }
}
