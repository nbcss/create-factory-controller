package io.github.nbcss.createfactorycontroller.content.ponder;

import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.enums.PonderGuiTextures;
import net.createmod.ponder.foundation.instruction.TextInstruction;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;


public final class ControllerSceneBuilder {
    public enum Placement { LEFT, UPPER_LEFT, RIGHT, ABOVE, BELOW }

    private final SceneBuilder scene;
    private final ControllerScreenElement element;

    public ControllerSceneBuilder(SceneBuilder scene, PonderBoard board) {
        this.scene = scene;
        element = new ControllerScreenElement(board);
    }

    /** Opens the board with every component in view. */
    public void open() {
        scene.addInstruction(element::open);
    }

    public void close() {
        scene.addInstruction(s -> element.close());
    }

    /** Opens a component screen over the board. */
    public void show(Function<FactoryControllerScreen, Screen> componentScreen) {
        step(session -> session.show(componentScreen));
    }

    public void showBoard() {
        step(ControllerSession::showBoard);
    }

    /** Changes the board as a server update would. */
    public void edit(Consumer<PonderControllerMenu> change) {
        step(session -> {
            change.accept(session.menu);
            session.menu.updateStatuses();
            session.board.onPanelSync();
        });
    }

    /** Switches the inventory panel between the player inventory and Component Supply. */
    public void componentSupply(boolean enabled) {
        step(session -> session.board.setComponentSupplyMode(enabled));
    }

    /** Moves the camera to fit the given cells. */
    public void focus(int ticks, VirtualComponentPosition... cells) {
        step(session -> session.focus(List.of(cells), ticks));
    }

    public void moveCursor(int ticks, Anchor target) {
        step(session -> session.moveCursor(target, ticks));
    }

    public void travel(int ticks, Anchor target) {
        moveCursor(ticks, target);
        scene.idle(ticks);
    }

    public void travel(int ticks, VirtualComponentPosition cell) {
        travel(ticks, Anchor.cell(cell));
    }

    public void hideCursor() {
        step(session -> session.moveCursor(null, 0));
    }

    /** Shows a mouse button next to the cursor for a moment. */
    public void click(PonderGuiTextures icon) {
        gesture(12, icon, "");
    }

    public void gesture(int ticks, @Nullable PonderGuiTextures icon, String keys) {
        step(session -> session.gesture(ticks, icon, keys));
    }

    public void key(KeyMapping key) {
        gesture(18, null, key.getTranslatedKeyMessage().getString());
    }

    public void caption(int ticks, KeyMapping... keys) {
        callout(ticks, null, Placement.BELOW, "", keys);
    }

    /** Shows a text box beside the target. */
    public void callout(int ticks, Anchor target, String text, KeyMapping... keys) {
        callout(ticks, target, Placement.RIGHT, text, keys);
    }

    /** Keeps the target's tooltip or the rest of the demonstration visible on its right. */
    public void calloutLeft(int ticks, Anchor target, String text, KeyMapping... keys) {
        callout(ticks, target, Placement.LEFT, text, keys);
    }

    /** Shows a text box under the target, leaving what is beside it visible. */
    public void calloutBelow(int ticks, Anchor target, String text) {
        callout(ticks, target, Placement.BELOW, text);
    }

    public void callout(int ticks, @Nullable Anchor target, Placement side, String text, KeyMapping... keys) {
        Object[] names = Arrays.stream(keys).map(key -> key.getTranslatedKeyMessage().getString()).toArray();
        Callout callout = new Callout(element, target, scene.getScene().registerText(text, names), side);
        scene.addInstruction(new TextInstruction(callout, ticks));
    }

    public void step(Consumer<ControllerSession> action) {
        scene.addInstruction(s -> {
            ControllerSession session = element.session();
            if (session != null) action.accept(session);
        });
    }
}
