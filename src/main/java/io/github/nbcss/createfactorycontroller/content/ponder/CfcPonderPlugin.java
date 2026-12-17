package io.github.nbcss.createfactorycontroller.content.ponder;

import com.simibubi.create.infrastructure.ponder.AllCreatePonderTags;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.component.ComponentRegistry;
import io.github.nbcss.createfactorycontroller.content.ponder.scenes.BlueprintScenes;
import io.github.nbcss.createfactorycontroller.content.ponder.scenes.FactoryControllerScenes;
import io.github.nbcss.createfactorycontroller.registry.CFCBlocks;
import io.github.nbcss.createfactorycontroller.registry.CFCItems;
import net.createmod.ponder.api.registration.MultiTagBuilder;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.resources.ResourceLocation;
import org.jspecify.annotations.NonNull;

public final class CfcPonderPlugin implements PonderPlugin {

    public static final ResourceLocation CONTROLLER_TAG =
        ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "factory_controller");

    @Override
    public @NonNull String getModId() {
        return CreateFactoryController.MODID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(CFCBlocks.FACTORY_CONTROLLER.getId())
                .addStoryBoard("gauge_wall", FactoryControllerScenes::introduce, CONTROLLER_TAG)
                .addStoryBoard("factory_controller", FactoryControllerScenes::place, CONTROLLER_TAG)
                .addStoryBoard("factory_controller", FactoryControllerScenes::connect, CONTROLLER_TAG)
                .addStoryBoard("factory_controller", BlueprintScenes::blueprints, CONTROLLER_TAG)
                .addStoryBoard("gauge_wall", BlueprintScenes::importWall, CONTROLLER_TAG)
                .addStoryBoard("factory_controller", FactoryControllerScenes::supply, CONTROLLER_TAG);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.registerTag(CONTROLLER_TAG)
            .addToIndex()
            .item(CFCBlocks.FACTORY_CONTROLLER.get())
            .title("")
            .description("")
            .register();

        // Ponder registers at load complete, after common setup has registered addon component types
        final MultiTagBuilder.Tag<ResourceLocation> components = helper.addToTag(CONTROLLER_TAG)
            .add(CFCBlocks.FACTORY_CONTROLLER.getId());
        ComponentRegistry.types().stream().sorted().forEach(type -> type.items().forEach(components::add));
        components.add(CFCItems.FACTORY_CONTROLLER_TERMINAL.getId());

        helper.addToComponent(CFCBlocks.FACTORY_CONTROLLER.getId())
            .add(AllCreatePonderTags.HIGH_LOGISTICS)
            .add(AllCreatePonderTags.DISPLAY_SOURCES);
    }
}
