package io.github.nbcss.createfactorycontroller.content.ponder;

import com.simibubi.create.infrastructure.ponder.AllCreatePonderTags;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.component.ComponentRegistry;
import io.github.nbcss.createfactorycontroller.registry.CFCBlocks;
import io.github.nbcss.createfactorycontroller.registry.CFCItems;
import net.createmod.ponder.api.registration.MultiTagBuilder;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

public final class CfcPonderPlugin implements PonderPlugin {

    public static final ResourceLocation CONTROLLER_TAG =
        ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "factory_controller");

    @Override
    public String getModId() {
        return CreateFactoryController.MODID;
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        // Listed in the index: the controller has no scene of its own to reach the tag through
        helper.registerTag(CONTROLLER_TAG)
            .addToIndex()
            .item(CFCBlocks.FACTORY_CONTROLLER.get())
            .title("Factory Controller")
            .description("Items that can be placed in, or related to the Factory Controller")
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
