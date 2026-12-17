package io.github.nbcss.createfactorycontroller.content.ponder.scenes;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import io.github.nbcss.createfactorycontroller.CreateFactoryControllerClient;
import io.github.nbcss.createfactorycontroller.content.GaugeWorkMode;
import io.github.nbcss.createfactorycontroller.content.blueprint.SchematicImport;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.connection.LogisticsConnection;
import io.github.nbcss.createfactorycontroller.content.component.gauge.VirtualGaugeBehaviour;
import io.github.nbcss.createfactorycontroller.content.gui.screen.blueprint.BlueprintFormScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.blueprint.BlueprintLibraryScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.blueprint.BlueprintPlaceScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.blueprint.BlueprintSaveScreen;
import io.github.nbcss.createfactorycontroller.content.network.NetworkSettings;
import io.github.nbcss.createfactorycontroller.content.ponder.Anchor;
import io.github.nbcss.createfactorycontroller.content.ponder.ControllerSceneBuilder;
import io.github.nbcss.createfactorycontroller.content.ponder.ControllerSceneBuilder.Placement;
import io.github.nbcss.createfactorycontroller.content.ponder.PonderBoard;
import io.github.nbcss.createfactorycontroller.registry.CFCBlocks;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import org.joml.Vector2d;

import java.util.List;
import java.util.UUID;

import static io.github.nbcss.createfactorycontroller.content.ponder.scenes.FactoryControllerScenes.*;
import static net.createmod.ponder.enums.PonderGuiTextures.ICON_LMB;
import static net.createmod.ponder.enums.PonderGuiTextures.ICON_SCROLL;

public final class BlueprintScenes {
    private static final UUID PRODUCTS = UUID.fromString("db8734d2-1a75-43ed-ad6f-e1df6bfe7383");
    private static final Anchor BLUEPRINTS = Anchor.element(s -> s.view.getBlueprintButton());
    private static final Anchor NAME = Anchor.on(BlueprintFormScreen.class, BlueprintFormScreen::getNameBox);
    private static final Anchor CONFIRM = Anchor.on(BlueprintFormScreen.class, BlueprintFormScreen::getConfirmButton);
    private static final Anchor ENTRY = s -> {
        if (!(s.screen() instanceof BlueprintLibraryScreen library)) return null;
        var entry = library.getFirstEntryWidget();
        // Point at the right end of the title row, clear of the name and material slots.
        return entry == null ? null : new Vector2d(entry.getX() + entry.getWidth() - 12, entry.getY() + 9);
    };
    private static final Anchor PLACE = Anchor.on(BlueprintLibraryScreen.class,
            BlueprintLibraryScreen::getFirstEntryPlaceButton);

    private BlueprintScenes() {}

    public static void blueprints(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("using_blueprints", "");
        var iron = cell(0, 0);
        var stick = cell(0, 2);
        var sword = cell(2, 1);
        var board = dashboard(scene, util, new PonderBoard(null, "",
                List.of(NetworkSettings.defaultFor(NETWORK), NetworkSettings.defaultFor(PRODUCTS)), menu -> {
            menu.addComponent(gauge(iron));
            menu.addComponent(gauge(stick));
            menu.gauge(iron).filter = new ItemStack(Items.IRON_INGOT);
            menu.gauge(stick).filter = new ItemStack(Items.STICK);
            var product = new VirtualGaugeBehaviour(null, sword, PRODUCTS, AllBlocks.FACTORY_GAUGE.asItem());
            product.filter = new ItemStack(Items.IRON_SWORD);
            product.recipeAddress = "Workshop";
            product.count = 1;
            product.mode = GaugeWorkMode.CRAFTING;
            product.activeCraftingArrangement = List.of(
                    ItemStack.EMPTY, menu.gauge(iron).filter.copy(), ItemStack.EMPTY,
                    ItemStack.EMPTY, menu.gauge(iron).filter.copy(), ItemStack.EMPTY,
                    ItemStack.EMPTY, menu.gauge(stick).filter.copy(), ItemStack.EMPTY);
            menu.addComponent(product);
            menu.putConnection(new LogisticsConnection(iron, sword, 2));
            menu.putConnection(new LogisticsConnection(stick, sword, 1));
            menu.playerInventory().setItem(0, AllBlocks.FACTORY_GAUGE.asStack(3));
        }));
        board.focus(0, cell(-1, -1), cell(3, 3));
        scene.idle(20);
        var start = cell(-1, 0);
        var end = cell(3, 2);
        board.travel(15, start);
        board.gesture(105, ICON_LMB, CreateFactoryControllerClient.SELECTION_MODE.getTranslatedKeyMessage().getString());
        board.step(s -> s.view.startSelection(start));
        board.travel(28, end);

        scene.addKeyframe();
        board.calloutLeft(70, Anchor.cell(iron), "");
        scene.idle(77);
        board.step(s -> s.view.finishSelection(end));
        board.callout(80, Anchor.cell(stick), Placement.UPPER_LEFT, "");
        scene.idle(62);
        board.travel(20, BLUEPRINTS);
        scene.idle(15);
        board.click(ICON_LMB);
        board.step(s -> s.show(new BlueprintSaveScreen(s.board, s.view.selection())));
        scene.idle(10);

        scene.addKeyframe();
        board.callout(65, NAME, "");
        board.travel(16, NAME);
        click(board, NAME);
        for (char c : "Iron Sword".toCharArray()) {
            scene.idle(4);
            board.step(s -> s.screen().charTyped(c, 0));
        }
        scene.idle(25);

        scene.addKeyframe();
        revealNetworks(board);
        board.travel(18, network(0));
        board.callout(75, network(0), Placement.UPPER_LEFT, "");
        scene.idle(80);
        board.callout(65, network(1), Placement.UPPER_LEFT, "");
        board.travel(14, network(1));
        scene.idle(56);
        board.travel(20, CONFIRM);
        scene.idle(10);
        click(board, CONFIRM);
        scene.idle(25);

        scene.addKeyframe();
        openLibrary(board);
        board.callout(70, ENTRY, "");
        scene.idle(75);
        var folder = Anchor.on(BlueprintLibraryScreen.class, BlueprintLibraryScreen::getOpenFolderButton);
        board.travel(18, folder);
        board.callout(85, folder, Placement.ABOVE, "");
        scene.idle(90);

        scene.addKeyframe();
        board.travel(16, PLACE);
        board.calloutLeft(65, PLACE, "");
        scene.idle(70);
        click(board, PLACE);

        scene.addKeyframe();
        var destination = cell(1, 6); // three rows of gauges, then two empty rows
        board.key(Minecraft.getInstance().options.keyDown);
        board.focus(30, cell(-1, 4), cell(3, 8));
        board.travel(30, destination);
        board.callout(65, Anchor.cell(destination), Placement.UPPER_LEFT, "");
        scene.idle(72);
        confirmLocation(board, destination);

        scene.addKeyframe();
        revealNetworks(board);
        board.travel(18, network(0));
        board.callout(115, network(0), Placement.UPPER_LEFT, "");
        scene.idle(65);
        for (int slot = 0; slot < 2; slot++) {
            int index = slot;
            if (slot > 0) board.travel(14, network(slot));
            for (int step = 0; step <= slot; step++) {
                board.gesture(12, ICON_SCROLL, "");
                board.step(s -> ((BlueprintPlaceScreen) s.screen()).scrollNetworkSlot(index, -1));
                scene.idle(19);
            }
            scene.idle(15);
        }
        finishPlacement(board);
        board.focus(22, iron, cell(2, 7));
        scene.idle(65);
    }

    public static void importWall(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("importing_setups", "");
        showWall(scene, util);
        BlockPos controller = util.grid().at(5, 1, 2);
        scene.world().setBlock(controller, CFCBlocks.FACTORY_CONTROLLER.get().defaultBlockState(), false);
        scene.world().showSection(util.select().position(controller), Direction.DOWN);
        scene.idle(20);
        var middle = util.vector().blockSurface(util.grid().at(4, 3, 5), Direction.NORTH);
        scene.overlay().showText(80).text("").pointAt(middle);
        scene.idle(88);

        scene.addKeyframe();
        var first = util.grid().at(8, 1, 4);
        var last = util.grid().at(0, 5, 4);
        scene.overlay().showText(65).text("").pointAt(middle);
        scene.idle(20);
        scene.overlay().showControls(first.getCenter(), Pointing.RIGHT, 28).rightClick()
                .withItem(AllItems.SCHEMATIC_AND_QUILL.asStack());
        scene.idle(32);
        var outline = new Object();
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.BLUE, outline, new AABB(first), 20);
        scene.idle(8);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.BLUE, outline, new AABB(first).minmax(new AABB(last)), 155);
        scene.idle(18);
        scene.overlay().showText(65).text("").pointAt(middle);
        scene.idle(72);

        scene.addKeyframe();
        scene.overlay().showText(90).text("").pointAt(controller.getCenter()).placeNearTarget();
        scene.idle(95);
        scene.overlay().showControls(util.vector().topOf(controller), Pointing.DOWN, 25).rightClick();
        scene.idle(28);
        var board = new ControllerSceneBuilder(scene, new PonderBoard(null, "", List.of(), menu -> {
            menu.playerInventory().setItem(0, AllBlocks.FACTORY_GAUGE.asStack(27));
            menu.playerInventory().setItem(1, AllBlocks.REDSTONE_LINK.asStack(4));
            menu.playerInventory().setItem(2, AllItems.SCHEMATIC_AND_QUILL.asStack());
        }));
        board.open();
        board.step(s -> s.setSchematicSelection(SchematicImport.scan(scene.getScene().getWorld(), first, last)));
        scene.idle(12);
        openLibrary(board);

        scene.addKeyframe();
        board.callout(75, ENTRY, "");
        scene.idle(85);

        scene.addKeyframe();
        var hint = Anchor.on(BlueprintLibraryScreen.class, BlueprintLibraryScreen::getImportArea);
        board.travel(18, hint);
        board.callout(90, hint, Placement.UPPER_LEFT, "");
        scene.idle(120);

        scene.addKeyframe();
        board.travel(20, PLACE);
        board.calloutLeft(85, PLACE, "");
        scene.idle(90);
        click(board, PLACE);
        var destination = cell(0, 0);
        board.travel(22, destination);
        scene.idle(25);
        confirmLocation(board, destination);
        revealNetworks(board);
        scene.idle(25);
        finishPlacement(board);
        board.gesture(28, ICON_SCROLL, "");
        board.step(s -> s.focus(s.menu.components.stream().map(VirtualComponentBehaviour::position).toList(), 32));
        scene.idle(80);
    }

    private static Anchor network(int slot) {
        return Anchor.on(BlueprintFormScreen.class, form -> form.getNetworkSlot(slot));
    }

    private static void revealNetworks(ControllerSceneBuilder board) {
        board.step(s -> ((BlueprintFormScreen) s.screen()).revealNetworks());
    }

    private static void openLibrary(ControllerSceneBuilder board) {
        board.travel(18, BLUEPRINTS);
        board.click(ICON_LMB);
        board.show(BlueprintLibraryScreen::new);
        board.hideCursor();
    }

    private static void click(ControllerSceneBuilder board, Anchor target) {
        board.click(ICON_LMB);
        board.step(s -> {
            var point = target.locate(s);
            if (point != null) s.screen().mouseClicked(point.x, point.y, 0);
        });
    }

    private static void confirmLocation(ControllerSceneBuilder board, VirtualComponentPosition cursor) {
        board.click(ICON_LMB);
        board.step(s -> s.board.tryConfirmBlueprintPlacement(cursor));
    }

    private static void finishPlacement(ControllerSceneBuilder board) {
        board.travel(18, CONFIRM);
        click(board, CONFIRM);
        board.hideCursor();
    }
}
