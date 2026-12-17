package io.github.nbcss.createfactorycontroller.content.gui.screen.blueprint;

import io.github.nbcss.createfactorycontroller.content.blueprint.BlueprintPlacement;
import io.github.nbcss.createfactorycontroller.content.blueprint.BlueprintStorage;
import io.github.nbcss.createfactorycontroller.content.blueprint.FileBlueprintStorage;
import io.github.nbcss.createfactorycontroller.content.blueprint.SchematicImport;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import io.github.nbcss.createfactorycontroller.content.packet.BlueprintPlacePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.util.Optional;

/** The library, world selection and external actions for one controller's blueprint screens. */
public interface BlueprintContext {
    BlueprintStorage storage();
    SchematicImport.Scan scanSelection();
    boolean isCreative();
    void show(Screen screen);
    void saved(FactoryControllerScreen controller, String name);
    void place(FactoryControllerScreen controller, BlueprintPlacement placement, VirtualComponentPosition anchor);

    final class Client implements BlueprintContext {
        private final Minecraft minecraft = Minecraft.getInstance();
        private final BlueprintStorage storage = new FileBlueprintStorage(
                minecraft.gameDirectory.toPath().resolve("controller_blueprints"));

        @Override
        public BlueprintStorage storage() {
            return storage;
        }

        @Override
        public SchematicImport.Scan scanSelection() {
            return SchematicImport.scan(minecraft.level);
        }

        @Override
        public boolean isCreative() {
            return minecraft.player.isCreative();
        }

        @Override
        public void show(Screen screen) {
            minecraft.setScreen(screen);
        }

        @Override
        public void saved(FactoryControllerScreen controller, String name) {
            controller.showBlueprintSaved(BlueprintStorage.fileName(name));
        }

        @Override
        public void place(FactoryControllerScreen controller, BlueprintPlacement placement, VirtualComponentPosition anchor) {
            var menu = controller.getMenu();
            menu.send(new BlueprintPlacePacket(menu.controllerPos, anchor,
                    placement.payload(), placement.assignments(),
                    Optional.ofNullable(placement.boxMin()), Optional.ofNullable(placement.boxMax()),
                    controller.usesAdjacentStock()));
        }
    }
}
