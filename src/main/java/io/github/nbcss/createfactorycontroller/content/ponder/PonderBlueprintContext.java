package io.github.nbcss.createfactorycontroller.content.ponder;

import io.github.nbcss.createfactorycontroller.content.blueprint.BlueprintPlacement;
import io.github.nbcss.createfactorycontroller.content.blueprint.BlueprintStorage;
import io.github.nbcss.createfactorycontroller.content.blueprint.SchematicImport;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.gui.screen.ScreenSounds;
import io.github.nbcss.createfactorycontroller.content.gui.screen.blueprint.BlueprintContext;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import io.github.nbcss.createfactorycontroller.content.network.NetworkSettings;
import io.github.nbcss.createfactorycontroller.content.sound.BoardSound;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;

/** Route blueprint actions to the scene's screens, board and inventory. */
final class PonderBlueprintContext implements BlueprintContext {
    private final ControllerSession session;
    private final BlueprintStorage storage = new PonderBlueprintStorage();
    SchematicImport.Scan selection = new SchematicImport.Scan(null,
            new SchematicImport.Requirements(false, false, false, false, false));

    PonderBlueprintContext(ControllerSession session) {
        this.session = session;
    }

    @Override
    public BlueprintStorage storage() {
        return storage;
    }

    @Override
    public SchematicImport.Scan scanSelection() {
        return selection;
    }

    @Override
    public boolean isCreative() {
        return false;
    }

    @Override
    public void show(Screen screen) {
        if (screen == session.board) session.showBoard();
        else session.show(screen);
    }

    @Override
    public void saved(FactoryControllerScreen controller, String name) {}

    @Override
    public void place(FactoryControllerScreen controller, BlueprintPlacement placement, VirtualComponentPosition anchor) {
        PonderBoard.place(session.menu, placement, anchor);
        if (placement.boxMin() != null)
            session.menu.applyNetworkSettings(placement.assignments().stream().map(NetworkSettings::defaultFor).toList());
        for (var material : placement.info().materials()) {
            int remaining = material.count();
            for (var stack : session.menu.playerInventory().items) {
                if (!stack.is(BuiltInRegistries.ITEM.get(material.item()))) continue;
                remaining -= stack.split(remaining).getCount();
                if (remaining == 0) break;
            }
        }
        controller.onPanelSync();
        ScreenSounds.play(BoardSound.place(BuiltInRegistries.ITEM.get(placement.info().materials().getFirst().item())));
    }
}
