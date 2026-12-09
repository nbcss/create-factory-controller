package io.github.nbcss.createfactorycontroller.content.compat;

import com.mojang.logging.LogUtils;
import io.github.nbcss.createfactorycontroller.api.FluidKeyProvider;
import io.github.nbcss.createfactorycontroller.api.GaugeConfiguration;
import io.github.nbcss.createfactorycontroller.api.RegisterControllerResourcesEvent;
import io.github.nbcss.createfactorycontroller.api.ResourceKeyProvider;
import io.github.nbcss.createfactorycontroller.api.ResourceType;
import io.github.nbcss.createfactorycontroller.api.SchematicImporter;
import io.github.nbcss.createfactorycontroller.api.SchematicPanel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The bundled fluid/gas addon compat (CFL, Create Fluid, CCB, Repackaged), registered through the public API before the event reaches other mods. The
 * built-in resource types (item, fluid, gas) register themselves.
 */
public final class BuiltInResources {

    private static final Logger LOGGER = LogUtils.getLogger();

    public static final String CFL = "fluidlogistics";
    public static final String CFL_GAUGE_ID = "FLUID_FACTORY_GAUGE";
    /** CFL's dedicated fluid factory gauge (1.2.7+). */
    public static final ResourceLocation CFL_GAUGE_ITEM = ResourceLocation.fromNamespaceAndPath(CFL, "fluid_factory_gauge");
    public static final ResourceLocation CFL_FILTER_ITEM = ResourceLocation.fromNamespaceAndPath(CFL, "compressed_storage_tank");
    /** Factory-panel slot tags CFL writes: its gauge-type id, and the pre-1.2.7 gauge kind. */
    public static final String CFL_GAUGE_TYPE_TAG = "CFLGaugeType";
    private static final String CFL_LEGACY_GAUGE_KIND_TAG = "CFLGaugeKind";
    private static final ResourceLocation CFL_FLUID_GAUGE_TYPE = ResourceLocation.fromNamespaceAndPath(CFL, "fluid");
    private static final ArtifactVersion CFL_PACKAGE_RESOURCE_VERSION = new DefaultArtifactVersion("1.2.5");

    public static final String CCB = "createcraftedbeginning";
    public static final String CCB_GAUGE_ID = "GAS_FACTORY_GAUGE";
    private static final ResourceLocation CCB_GAUGE_ITEM = ResourceLocation.fromNamespaceAndPath(CCB, "gas_factory_gauge");

    public static final String REPACKAGED = "repackaged";
    /** Saved boards key the Repackaged Fluid Gauge by this id. */
    public static final String REPACKAGED_GAUGE_ID = "FLUID_GAUGE";
    private static final ResourceLocation REPACKAGED_GAUGE_ITEM = ResourceLocation.fromNamespaceAndPath(REPACKAGED, "fluid_gauge");

    private static final String COMPAT = "io.github.nbcss.createfactorycontroller.content.compat.";
    private static final String FLUIDS = COMPAT + "fluids.";

    private BuiltInResources() {}

    public static void register(RegisterControllerResourcesEvent event) {
        FluidKeyProvider cfl = fluidKeys(CFL, "compressed_storage_tank", FLUIDS + "CflFluidProvider");
        if (cfl != null) event.registerKeys(cfl);
        FluidKeyProvider createFluid = fluidKeys("fluid", "fluid_manifest", FLUIDS + "CreateFluidProvider");
        if (createFluid != null) event.registerKeys(createFluid);
        ResourceKeyProvider ccb = ModList.get().isLoaded(CCB) ? newProvider(COMPAT + "gas.CcbGasKeys") : null;
        if (ccb != null) event.registerKeys(ccb);

        if (cfl != null && BuiltInRegistries.ITEM.containsKey(CFL_GAUGE_ITEM))
            event.registerGauge(GaugeConfiguration.builder(CFL_GAUGE_ID, CFL_GAUGE_ITEM)
                .keys(cfl).sortOrder("ff")
                .schematicImporter(new SchematicImporter() {
                    // CFL's fluid gauges were Create gauges holding a fluid filter before 1.2.7
                    @Override
                    public boolean claims(SchematicPanel panel) {
                        if (!panel.stockType().isEmpty()) return false;
                        String type = panel.panelTag().getString(CFL_GAUGE_TYPE_TAG);
                        if (!type.isEmpty()) return CFL_FLUID_GAUGE_TYPE.toString().equals(type);
                        return "fluid".equals(panel.panelTag().getString(CFL_LEGACY_GAUGE_KIND_TAG))
                            || CFL_FILTER_ITEM.equals(BuiltInRegistries.ITEM.getKey(panel.panel().getFilter().getItem()));
                    }
                })
                .build());
        if (ccb != null && BuiltInRegistries.ITEM.containsKey(CCB_GAUGE_ITEM))
            event.registerGauge(GaugeConfiguration.builder(CCB_GAUGE_ID, CCB_GAUGE_ITEM)
                .keys(ccb).sortOrder("fg")
                .build());
        if (ModList.get().isLoaded(REPACKAGED) && BuiltInRegistries.ITEM.containsKey(REPACKAGED_GAUGE_ITEM))
            event.registerGauge(GaugeConfiguration.builder(REPACKAGED_GAUGE_ID, REPACKAGED_GAUGE_ITEM)
                .deployerStock(ResourceLocation.fromNamespaceAndPath(REPACKAGED, "fluid"), ResourceType.FLUID)
                .sortOrder("ff")
                .build());
    }

    @Nullable
    private static FluidKeyProvider fluidKeys(String modid, String filterItem, String providerClass) {
        if (!ModList.get().isLoaded(modid)) return null;
        if (!BuiltInRegistries.ITEM.containsKey(ResourceLocation.fromNamespaceAndPath(modid, filterItem))) {
            LOGGER.warn("{} is installed but registers no '{}' item, so it predates fluid-package support; "
                + "fluid filters are disabled. Update it to use fluid gauges.", modid, filterItem);
            return null;
        }
        if (CFL.equals(modid) && isUnsupportedCFL()) {
            LOGGER.warn("{} is older than {}, which is no longer supported; fluid filters are disabled. "
                + "Update it to use fluid gauges.", modid, CFL_PACKAGE_RESOURCE_VERSION);
            return null;
        }
        return (FluidKeyProvider) newProvider(providerClass);
    }

    /** Loads a provider touching an addon's classes only once that addon is known to be present. */
    @Nullable
    private static ResourceKeyProvider newProvider(String className) {
        try {
            return (ResourceKeyProvider) Class.forName(className).getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException | LinkageError e) {
            LOGGER.warn("Couldn't load {}; its resource keys are disabled.", className, e);
            return null;
        }
    }

    /** Whether the installed CFL predates the 1.2.5 "PackageResource" refactor the provider is built against. */
    private static boolean isUnsupportedCFL() {
        return ModList.get().getModContainerById(CFL)
            .map(c -> c.getModInfo().getVersion().compareTo(CFL_PACKAGE_RESOURCE_VERSION) < 0)
            .orElse(false); // unknown → assume current
    }
}
