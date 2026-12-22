package io.github.nbcss.createfactorycontroller.content.ponder.scenes;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.CreateFactoryControllerClient;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.VirtualRedstoneLinkBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.arithmetic.ArithmeticTubeBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.connection.LogisticsConnection;
import io.github.nbcss.createfactorycontroller.content.component.gauge.LogicalTubeBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.gauge.VirtualGaugeBehaviour;
import io.github.nbcss.createfactorycontroller.content.gui.screen.ConfigureRedstoneLinkScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.ScreenSounds;
import io.github.nbcss.createfactorycontroller.content.gui.screen.SetItemScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.recipe.ConfigureRecipeScreen;
import io.github.nbcss.createfactorycontroller.content.network.NetworkSettings;
import io.github.nbcss.createfactorycontroller.content.packet.RetuneCarriedPacket;
import io.github.nbcss.createfactorycontroller.content.ponder.Anchor;
import io.github.nbcss.createfactorycontroller.content.ponder.ControllerSceneBuilder;
import io.github.nbcss.createfactorycontroller.content.ponder.ControllerSceneBuilder.Placement;
import io.github.nbcss.createfactorycontroller.content.ponder.PonderBoard;
import io.github.nbcss.createfactorycontroller.content.sound.BoardSound;
import io.github.nbcss.createfactorycontroller.content.supply.AdjacentContainerSource;
import io.github.nbcss.createfactorycontroller.content.supply.ComponentSupplyCatalog;
import io.github.nbcss.createfactorycontroller.content.supply.ComponentSupplyHotbar;
import io.github.nbcss.createfactorycontroller.registry.CFCBlocks;
import io.github.nbcss.createfactorycontroller.registry.CFCItems;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.createmod.ponder.enums.PonderGuiTextures.ICON_LMB;
import static net.createmod.ponder.enums.PonderGuiTextures.ICON_SCROLL;

public final class FactoryControllerScenes {
    static final UUID NETWORK = UUID.fromString("48c6a4d0-ca41-4809-9bd2-e577f37d592f");
    private static final List<NetworkSettings> NETWORKS = List.of(NetworkSettings.defaultFor(NETWORK));
    private static final Anchor NETWORK_SELECTOR = Anchor.element(s -> s.view.getNetworkSelector());
    private static final Anchor EXPAND = Anchor.element(s -> s.view.inventory().getExpandButton());

    private FactoryControllerScenes() {}

    static void showWall(SceneBuilder scene, SceneBuildingUtil util) {
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(.7f);
        scene.setSceneOffsetY(-.5f);
        scene.showBasePlate();
        scene.rotateCameraY(18);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(0, 1, 4, 8, 5, 5), Direction.DOWN);
    }

    public static void introduce(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("factory_controller", "");
        showWall(scene, util);
        scene.idle(20);
        scene.overlay().showText(65).text("").pointAt(util.vector().blockSurface(util.grid().at(4, 3, 5), Direction.NORTH));
        scene.idle(75);

        BlockPos controller = util.grid().at(5, 1, 3);
        scene.addKeyframe();
        scene.world().hideSection(util.select().fromTo(0, 1, 4, 8, 5, 5), Direction.UP);
        scene.rotateCameraY(-18);
        scene.idle(15);
        scene.world().showSection(util.select().position(controller), Direction.DOWN);
        scene.idle(12);
        scene.overlay().showText(75).text("").pointAt(controller.getCenter()).placeNearTarget();
        scene.idle(80);
        scene.overlay().showControls(util.vector().topOf(controller), Pointing.DOWN, 30).rightClick();
        scene.idle(41);

        ResourceLocation layout = ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "gauge_wall");
        var wall = new PonderBoard(layout, "", NETWORKS, menu -> {
            for (var component : menu.components)
                if (component instanceof VirtualGaugeBehaviour gauge)
                    menu.setStock(gauge.position(), gauge.count);
        });
        var board = new ControllerSceneBuilder(scene, wall);
        scene.addKeyframe();
        board.open();
        // The dashboard labels zoom level zero as x1. Aim at a single cell to start at that scale.
        board.step(s -> s.focus(List.of(cell(8, 5)), 0, 0));
        scene.idle(10);
        board.callout(95, Anchor.cell(cell(8, 5)), "");
        scene.idle(105);

        scene.addKeyframe();
        var keys = Minecraft.getInstance().options;
        board.callout(75, Anchor.cell(cell(8, 5)), "", keys.keyUp, keys.keyLeft, keys.keyDown, keys.keyRight,
                CreateFactoryControllerClient.PAN_VIEW);
        board.travel(20, Anchor.fromCentre(48, -24));
        scene.idle(5);
        board.key(keys.keyUp);
        board.step(s -> s.focus(List.of(cell(8, 4)), 18, 0));
        scene.idle(58);
        board.callout(65, Anchor.cell(cell(8, 4)), "");
        scene.idle(16);
        board.gesture(30, ICON_SCROLL, "");
        board.step(s -> {
            var cells = s.menu.components.stream().map(VirtualComponentBehaviour::position).toList();
            int fit = (int) s.view.viewFitting(cells, 0).getZoomLevel();
            s.focus(cells, 30, fit == 0 ? -2 : fit);
        });
        scene.idle(30);
        board.hideCursor();
        scene.idle(35);
        board.close();
        scene.idle(12);

        scene.overlay().showText(100).text("").pointAt(controller.getCenter()).placeNearTarget().attachKeyFrame();
        scene.idle(105);
        for (int i = 0; i < 10; i++) {
            scene.world().incrementBlockBreakingProgress(controller);
            scene.idle(2);
        }
        var block = CFCBlocks.FACTORY_CONTROLLER.get();
        var item = scene.world().createItemEntity(controller.getCenter(), Vec3.ZERO, new ItemStack(block));
        scene.world().modifyEntity(item, e -> e.setNoGravity(true));
        scene.idle(12);
        BlockPos destination = controller.west(2);
        for (int tick = 1; tick <= 30; tick++) {
            double t = tick / 30.;
            Vec3 pos = controller.getCenter().lerp(destination.getCenter(), t).add(0, 2 * t * (1 - t), 0);
            scene.world().modifyEntity(item, e -> e.setPos(pos));
            scene.idle(1);
        }
        scene.idle(8);
        scene.world().modifyEntity(item, Entity::discard);
        scene.world().setBlock(destination, block.defaultBlockState(), false);
        scene.world().showSection(util.select().position(destination), Direction.DOWN);
        scene.idle(25);

        scene.addKeyframe();
        BlockPos lever = destination.north();
        scene.world().setBlock(lever, Blocks.LEVER.defaultBlockState()
                .setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, Direction.EAST), false);
        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(65).text("").pointAt(lever.getCenter().add(0, -.2, 0)).placeNearTarget();
        scene.idle(70);
        scene.overlay().showControls(lever.getCenter(), Pointing.DOWN, 20).rightClick();
        scene.idle(12);
        scene.world().toggleRedstonePower(util.select().fromTo(lever, destination));
        scene.effects().indicateRedstone(lever);
        scene.idle(12);
        scene.overlay().showText(65).text("").pointAt(destination.getCenter()).placeNearTarget();
        scene.idle(70);
        scene.overlay().showControls(util.vector().topOf(destination), Pointing.DOWN, 25).rightClick();
        scene.idle(36);

        var powered = new ControllerSceneBuilder(scene, wall);
        powered.open();
        powered.step(s -> {
            s.menu.controllerPowered = true;
            s.focus(List.of(cell(8, 5)), 0, 0);
        });
        scene.idle(10);
        powered.travel(20, cell(8, 5));
        scene.idle(80);
    }

    public static void place(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("placing_components", "");
        var first = cell(0, 0);
        var second = cell(1, 0);
        var last = cell(2, 0);
        var above = cell(0, -1);
        var board = dashboard(scene, util, new PonderBoard(null, "", List.of(), menu -> {
            ItemStack tuned = AllBlocks.FACTORY_GAUGE.asStack(16);
            RetuneCarriedPacket.apply(tuned, NETWORK);
            menu.playerInventory().setItem(0, tuned);
            menu.playerInventory().setItem(1, AllBlocks.FACTORY_GAUGE.asStack(16));
        }));
        board.focus(0, cell(-2, -1), cell(2, 1));
        scene.idle(20);

        scene.addKeyframe();
        board.callout(80, Anchor.cell(first), "");
        swapSlot(board, 0);
        placeGauge(board, first);
        swapSlot(board, 0);
        scene.idle(40);

        scene.addKeyframe();
        board.travel(18, NETWORK_SELECTOR);
        board.calloutLeft(70, NETWORK_SELECTOR, "");
        scene.idle(78);

        scene.addKeyframe();
        board.travel(16, Anchor.slot(1));
        board.callout(70, Anchor.slot(1), Placement.UPPER_LEFT, "");
        scene.idle(78);
        clickSlot(board, 1);
        board.travel(20, NETWORK_SELECTOR);
        board.calloutLeft(75, NETWORK_SELECTOR, "");
        scene.idle(38);
        board.gesture(20, ICON_SCROLL, shift());
        board.step(s -> s.view.scrollNetwork(-1));
        scene.idle(40);
        placeGauge(board, second);
        placeGauge(board, last);
        swapSlot(board, 1);
        scene.idle(20);

        scene.addKeyframe();
        board.travel(16, first);
        board.show(screen -> new SetItemScreen(screen, (VirtualGaugeBehaviour) screen.getMenu().componentAt(first)));
        scene.idle(12);
        var relocate = Anchor.on(SetItemScreen.class, SetItemScreen::getRelocateButton);
        board.calloutLeft(63, relocate, "");
        board.travel(18, relocate);
        scene.idle(45);
        board.showBoard();
        var moveKey = CreateFactoryControllerClient.RELOCATE_COMPONENT;
        board.callout(60, Anchor.cell(first), Placement.UPPER_LEFT, "", moveKey);
        board.travel(18, first);
        scene.idle(14);
        board.key(moveKey);
        board.step(s -> s.board.beginRelocateMode(first));
        scene.idle(40);
        board.calloutLeft(55, Anchor.cell(above), "");
        board.travel(22, above);
        scene.idle(12);
        board.step(s -> s.view.endPreview());
        board.edit(BoardSound.MOVE, menu -> menu.move(Map.of(first, above)));
        scene.idle(30);

        scene.addKeyframe();
        board.callout(58, Anchor.cell(last), Placement.ABOVE, "");
        board.travel(18, last);
        scene.idle(12);
        removeGauges(board, last);
        scene.idle(34);
        board.callout(60, Anchor.slot(2), "");
        scene.idle(70);

        scene.addKeyframe();
        var start = cell(-1, -1);
        board.travel(18, start);
        var select = CreateFactoryControllerClient.SELECTION_MODE;
        board.gesture(83, ICON_LMB, select.getTranslatedKeyMessage().getString());
        board.step(s -> s.view.startSelection(start));
        board.travel(25, last);
        board.calloutLeft(75, Anchor.cell(above), "", select, CreateFactoryControllerClient.DRAG_SELECTION);
        scene.idle(58);
        board.step(s -> s.view.finishSelection(last));
        scene.idle(25);

        scene.addKeyframe();
        var moved = cell(-1, 0);
        board.travel(12, second);
        board.calloutLeft(55, Anchor.cursor(), "");
        board.gesture(35, ICON_LMB, "");
        board.step(s -> s.view.startMove(second));
        board.travel(25, moved);
        scene.idle(10);
        board.step(s -> {
            s.menu.move(s.view.finishMove(moved));
            s.board.onPanelSync();
            ScreenSounds.play(BoardSound.MOVE);
        });
        scene.idle(25);
        board.calloutLeft(55, Anchor.cell(moved), "");
        scene.idle(20);
        removeGauges(board, moved, cell(-2, -1));
        scene.idle(45);

        scene.addKeyframe();
        board.travel(24, Anchor.help());
        board.calloutBelow(65, Anchor.help(), "");
        scene.idle(75);
    }

    public static void connect(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("connecting_components", "");
        var iron = cell(0, 0);
        var stick = cell(0, 2);
        var sword = cell(2, 1);
        var board = dashboard(scene, util, new PonderBoard(null, "", NETWORKS, menu -> {
            for (var pos : List.of(iron, stick, sword)) menu.addComponent(gauge(pos));
            menu.playerInventory().setItem(0, new ItemStack(Items.IRON_INGOT));
            menu.playerInventory().setItem(1, new ItemStack(Items.STICK));
            menu.playerInventory().setItem(2, new ItemStack(Items.IRON_SWORD));
        }));
        // Leave room below the components for the two-line connection preview.
        board.focus(0, iron, cell(2, 3));
        scene.idle(18);
        monitor(board, 0, iron);
        monitor(board, 1, stick);
        monitor(board, 2, sword);
        scene.idle(14);

        scene.addKeyframe();
        board.travel(18, sword);
        board.show(screen -> new ConfigureRecipeScreen(screen, sword));
        scene.idle(10);
        var connect = Anchor.on(ConfigureRecipeScreen.class, ConfigureRecipeScreen::getAddConnectionButton);
        board.calloutLeft(66, connect, "");
        board.travel(18, connect);
        scene.idle(48);
        board.showBoard();
        var connectKey = CreateFactoryControllerClient.START_CONNECTION;
        board.callout(60, Anchor.cell(sword), Placement.ABOVE, "", connectKey);
        for (var ingredient : List.of(iron, stick)) {
            boolean explain = ingredient.equals(iron);
            board.travel(18, sword);
            scene.idle(explain ? 14 : 6);
            board.key(connectKey);
            board.step(s -> s.board.beginConnectionMode(sword));
            scene.idle(explain ? 40 : 18);
            if (explain) board.callout(55, Anchor.cell(ingredient), Placement.UPPER_LEFT, "");
            board.travel(20, ingredient);
            scene.idle(explain ? 28 : 12);
            board.step(s -> s.view.endPreview());
            board.edit(BoardSound.CONNECT, menu -> menu.putConnection(new LogisticsConnection(ingredient, sword, 1)));
            scene.idle(18);
        }
        scene.addKeyframe();
        board.hideCursor();
        board.calloutLeft(85, Anchor.wire(iron, sword, LogisticsConnection.TYPE), "");
        scene.idle(95);

        scene.addKeyframe();
        board.travel(8, sword);
        board.show(screen -> new ConfigureRecipeScreen(screen, sword));
        board.travel(10, Anchor.help());
        board.calloutBelow(105, Anchor.help(), "");
        scene.idle(115);

        scene.addKeyframe();
        var logical = cell(1, 3);
        var arithmetic = cell(2, 3);
        var link = cell(3, 3);
        board.showBoard();
        board.edit(menu -> {
            menu.addComponent(new LogicalTubeBehaviour(null, logical, AllItems.ELECTRON_TUBE.get()));
            menu.addComponent(new ArithmeticTubeBehaviour(null, arithmetic, CFCItems.ARITHMETIC_TUBE.get()));
            menu.addComponent(new VirtualRedstoneLinkBehaviour(null, link, AllBlocks.REDSTONE_LINK.asItem()));
        });
        board.focus(0, iron, cell(3, 4));
        board.step(s -> s.board.beginConnectionMode(sword));
        board.callout(110, Anchor.cell(logical), Placement.UPPER_LEFT, "");
        for (var target : List.of(logical, arithmetic, link)) {
            board.travel(16, target);
            scene.idle(28);
        }

        scene.addKeyframe();
        board.callout(100, Anchor.cell(link), Placement.ABOVE, "");
        scene.idle(25);
        for (int i = 0; i < 2; i++) {
            board.gesture(16, ICON_SCROLL, shift());
            board.step(s -> s.view.cycleType(link, 1));
            scene.idle(42);
        }

        scene.addKeyframe();
        board.step(s -> s.view.endPreview());
        scene.idle(8);
        board.show(screen -> new ConfigureRedstoneLinkScreen(screen, link));
        board.travel(10, Anchor.help());
        board.calloutBelow(90, Anchor.help(), "");
        scene.idle(100);
    }

    static ControllerSceneBuilder dashboard(SceneBuilder scene, SceneBuildingUtil util, PonderBoard start) {
        scene.world().showSection(util.select().everywhere(), Direction.DOWN);
        var board = new ControllerSceneBuilder(scene, start);
        board.open();
        return board;
    }

    static VirtualComponentPosition cell(int x, int y) {
        return new VirtualComponentPosition(x, y);
    }

    static VirtualGaugeBehaviour gauge(VirtualComponentPosition pos) {
        return new VirtualGaugeBehaviour(null, pos, NETWORK, AllBlocks.FACTORY_GAUGE.asItem());
    }

    private static String shift() {
        return Component.translatable("key.keyboard.left.shift").getString();
    }

    private static void swapSlot(ControllerSceneBuilder board, int column) {
        board.travel(16, Anchor.slot(column));
        clickSlot(board, column);
    }

    private static void clickSlot(ControllerSceneBuilder board, int column) {
        board.step(s -> {
            var inventory = s.menu.playerInventory();
            ItemStack held = s.menu.getCarried();
            s.menu.setCarried(inventory.getItem(column));
            inventory.setItem(column, held);
        });
    }

    private static void placeGauge(ControllerSceneBuilder board, VirtualComponentPosition pos) {
        board.travel(18, pos);
        board.edit(BoardSound.place(AllBlocks.FACTORY_GAUGE.asItem()), menu -> {
            menu.applyNetworkSettings(NETWORKS);
            menu.addComponent(gauge(pos));
            menu.getCarried().shrink(1);
        });
    }

    private static void removeGauges(ControllerSceneBuilder board, VirtualComponentPosition... positions) {
        board.gesture(18, ICON_LMB, shift());
        board.edit(BoardSound.remove(AllBlocks.FACTORY_GAUGE.asItem()), menu -> {
            for (var pos : positions) menu.removeComponentAt(pos);
            menu.playerInventory().add(AllBlocks.FACTORY_GAUGE.asStack(positions.length));
        });
    }

    private static void monitor(ControllerSceneBuilder board, int column, VirtualComponentPosition pos) {
        swapSlot(board, column);
        board.travel(18, pos);
        board.edit(menu -> menu.gauge(pos).filter = menu.getCarried().copy());
        swapSlot(board, column);
    }

    public static void supply(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("component_supply", "");
        scene.configureBasePlate(0, 0, 3);
        var controller = util.grid().at(1, 1, 1);
        scene.showBasePlate();
        scene.world().showSection(util.select().position(controller), Direction.DOWN);
        var board = supplyScreen(scene);
        Anchor supply = Anchor.element(s -> s.view.inventory().getComponentSupplyTab());
        Anchor adjacent = Anchor.element(s -> s.view.inventory().getAdjacentContainersButton());
        scene.idle(15);
        expand(board, true);
        scene.idle(25);

        scene.addKeyframe();
        board.callout(70, supply, Placement.UPPER_LEFT, "");
        board.travel(30, supply);
        scene.idle(45);
        board.step(s -> s.view.inventory().setExpanded(false));
        board.componentSupply(true);
        board.clickSound();
        board.callout(75, supply, Placement.UPPER_LEFT, "");
        scene.idle(85);

        scene.addKeyframe();
        board.hideCursor();
        board.callout(80, Anchor.slot(4), Placement.ABOVE, "");
        scene.idle(85);
        board.callout(65, Anchor.slot(0), Placement.UPPER_LEFT, "");
        board.travel(18, Anchor.slot(0));
        scene.idle(54);

        scene.addKeyframe();
        board.callout(80, Anchor.slot(4), Placement.ABOVE, "");
        board.travel(20, EXPAND);
        scene.idle(65);
        board.step(s -> s.view.inventory().setExpanded(true));
        board.clickSound();
        board.travel(20, Anchor.slot(0));
        scene.idle(45);
        board.travel(14, Anchor.slot(1));
        scene.idle(45);
        expand(board, false);
        scene.idle(12);

        scene.addKeyframe();
        board.travel(16, adjacent);
        board.callout(100, adjacent, Placement.ABOVE, "");
        scene.idle(105);
        board.step(s -> s.board.setUseAdjacentContainers(true));
        board.clickSound();
        scene.idle(24);

        scene.addKeyframe();
        board.close();
        scene.idle(22);
        for (var side : Direction.Plane.HORIZONTAL) {
            var pos = controller.relative(side);
            scene.overlay().showOutline(PonderPalette.BLUE, pos, util.select().position(pos), 55);
        }
        scene.idle(60);
        BlockPos barrel = controller.east();
        scene.world().setBlock(barrel, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH), false);
        scene.world().modifyBlockEntity(barrel, BarrelBlockEntity.class, storage -> {
            for (int i = 0; i < 4; i++) {
                storage.setItem(i, AllBlocks.FACTORY_GAUGE.asStack(64));
                storage.setItem(i + 4, AllBlocks.REDSTONE_LINK.asStack(64));
            }
        });
        scene.world().showSection(util.select().position(barrel), Direction.DOWN);
        scene.idle(25);
        scene.overlay().showControls(util.vector().topOf(controller), Pointing.DOWN, 25).rightClick();
        scene.idle(36);
        var reopened = supplyScreen(scene);
        reopened.componentSupply(true);
        reopened.step(s -> {
            s.board.setUseAdjacentContainers(true);
            if (scene.getScene().getWorld().getBlockEntity(barrel) instanceof BarrelBlockEntity storage)
                s.menu.componentSupplyStock = new AdjacentContainerSource(List.of(new InvWrapper(storage))).snapshot();
        });
        reopened.travel(22, Anchor.slot(0));
        scene.idle(80);
    }

    private static void expand(ControllerSceneBuilder board, boolean expanded) {
        board.travel(18, EXPAND);
        board.step(s -> s.view.inventory().setExpanded(expanded));
        board.clickSound();
    }

    private static ControllerSceneBuilder supplyScreen(SceneBuilder scene) {
        var board = new ControllerSceneBuilder(scene, new PonderBoard(null, "", List.of(), menu -> {
            var stacks = List.of(
                    new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_SWORD), new ItemStack(Items.IRON_AXE),
                    AllItems.WRENCH.asStack(), new ItemStack(Items.BAKED_POTATO, 27), new ItemStack(Items.COBBLESTONE, 42),
                    AllBlocks.ANDESITE_CASING.asStack(16), new ItemStack(Items.OAK_PLANKS, 51), new ItemStack(Items.TORCH, 33),
                    new ItemStack(Items.IRON_INGOT, 17), AllBlocks.COGWHEEL.asStack(13), AllBlocks.SHAFT.asStack(24),
                    new ItemStack(Items.REDSTONE, 38), AllBlocks.FACTORY_GAUGE.asStack(16), new ItemStack(Items.STICK, 8),
                    AllItems.BRASS_INGOT.asStack(12), new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.GLASS, 48),
                    new ItemStack(Items.CHEST, 3), new ItemStack(Items.ANDESITE, 32), AllItems.BELT_CONNECTOR.asStack(7),
                    new ItemStack(Items.COPPER_INGOT, 23), new ItemStack(Items.COAL, 19), AllBlocks.GEARBOX.asStack(4),
                    new ItemStack(Items.LADDER, 16), AllBlocks.REDSTONE_LINK.asStack(8), AllBlocks.LARGE_COGWHEEL.asStack(6),
                    new ItemStack(Items.SPRUCE_LOG, 29), AllItems.ANDESITE_ALLOY.asStack(31), new ItemStack(Items.DIRT, 9),
                    new ItemStack(Items.SHEARS), AllBlocks.CHUTE.asStack(5), new ItemStack(Items.RAIL, 26),
                    AllItems.GOGGLES.asStack(), new ItemStack(Items.IRON_SHOVEL), new ItemStack(Items.BARREL, 2));
            for (int i = 0; i < stacks.size(); i++) menu.playerInventory().setItem(i, stacks.get(i));
        }));
        board.open();
        board.step(s -> {
            var hotbar = new LinkedHashSet<>(List.of(
                    ComponentSupplyCatalog.byId(AllBlocks.FACTORY_GAUGE.getId()),
                    ComponentSupplyCatalog.byId(AllBlocks.REDSTONE_LINK.getId())));
            hotbar.addAll(ComponentSupplyCatalog.entries());
            int i = 0;
            for (var entry : hotbar) {
                if (i == ComponentSupplyHotbar.SIZE) break;
                s.view.inventory().assignSlot(i++, entry);
            }
        });
        return board;
    }
}
