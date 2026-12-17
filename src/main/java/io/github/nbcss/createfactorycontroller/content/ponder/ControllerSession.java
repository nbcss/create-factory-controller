package io.github.nbcss.createfactorycontroller.content.ponder;

import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.blueprint.SchematicImport;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.gui.screen.ScreenSounds;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.BoardView;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.Viewport;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.enums.PonderGuiTextures;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2d;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;

/** The live state of one run through a controller scene. A replay starts a new one. */
public final class ControllerSession {
    private static final int MAX_ZOOM_LEVEL = 4;
    private static final ResourceLocation CURSOR_SPRITE =
            ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "ponder/cursor");

    public final PonderControllerMenu menu;
    /** Always alive: component screens draw it as their background. */
    public final FactoryControllerScreen board;
    public final BoardView view;
    private final PonderBlueprintContext blueprints = new PonderBlueprintContext(this);
    private Screen screen;
    private int width, height;

    private record Focus(Collection<VirtualComponentPosition> cells, int maxZoom) {}
    private final Glide<Focus> camera;
    private final Glide<Anchor> cursor = new Glide<>(null);
    @Nullable private Vector2d frameCursor;
    @Nullable private PonderGuiTextures clickIcon;
    private String keys = "";
    private int clickTicks;

    ControllerSession(PonderControllerMenu menu, int width, int height) {
        this.menu = menu;
        this.width = width;
        this.height = height;
        camera = new Glide<>(new Focus(menu.components.stream().map(VirtualComponentBehaviour::position).toList(), MAX_ZOOM_LEVEL));
        board = FactoryControllerScreen.withBlueprintContext(menu, Component.empty(), blueprints);
        view = new BoardView(board);
        show(board);
    }

    public Screen screen() {
        return screen;
    }

    public void setSchematicSelection(SchematicImport.Scan selection) {
        blueprints.selection = selection;
    }

    void show(Function<FactoryControllerScreen, Screen> componentScreen) {
        show(componentScreen.apply(board));
    }

    void showBoard() {
        ScreenSounds.panelClose();
        show(board);
    }

    public void show(Screen next) {
        if (cursor.to() != null && screen != null) {
            applyCamera(0);   // seeking can reach this step without rendering a frame
            Vector2d rest = cursorPosition(0);
            cursor.start(rest == null ? null : session -> rest, 0);
        }
        screen = next;
        asCurrentScreen(() -> next.init(Minecraft.getInstance(), width, height));
    }

    public void focus(Collection<VirtualComponentPosition> cells, int ticks) {
        focus(cells, ticks, MAX_ZOOM_LEVEL);
    }

    public void focus(Collection<VirtualComponentPosition> cells, int ticks, int maxZoom) {
        camera.start(new Focus(cells, maxZoom), ticks);
    }

    void moveCursor(@Nullable Anchor target, int ticks) {
        cursor.start(target, ticks);
    }

    void gesture(int ticks, @Nullable PonderGuiTextures icon, String keys) {
        this.keys = keys;
        clickIcon = icon;
        clickTicks = ticks;
    }

    void stepSearch(boolean backward) {
        applyCamera(0);
        focus(List.of(view.stepSearch(backward)), 8);
    }

    void tick() {
        menu.tick();
        camera.tick();
        cursor.tick();
        if (clickTicks > 0) clickTicks--;
        asCurrentScreen(screen::tick);
    }

    /** Applies the window size and the camera for this frame. */
    void prepareFrame(int width, int height, float partialTicks) {
        if (width != this.width || height != this.height) {
            this.width = width;
            this.height = height;
            asCurrentScreen(() -> screen.resize(Minecraft.getInstance(), width, height));
        }
        applyCamera(partialTicks);
        frameCursor = cursorPosition(partialTicks);
    }

    private void applyCamera(float partialTicks) {
        Viewport to = view.viewFitting(camera.to().cells(), camera.to().maxZoom());
        float progress = camera.progress(partialTicks);
        if (progress == 1) {
            view.setView(to);
            return;
        }
        Viewport from = view.viewFitting(camera.from().cells(), camera.from().maxZoom());
        Viewport now = new Viewport();
        now.setZoomLevel(Mth.lerp(progress, from.getZoomLevel(), to.getZoomLevel()));
        // Pan along with the zoom rather than the clock, so that every cell moves across the screen in a straight line.
        double pan = from.getZoomLevel() == to.getZoomLevel() ? progress
                : Mth.inverseLerp(1 / now.getZoomFactor(), 1 / from.getZoomFactor(), 1 / to.getZoomFactor());
        view.setView(now.setCenter(new Vector2d(from.getCenter()).lerp(to.getCenter(), pan)));
    }

    void renderScreen(GuiGraphics graphics, float partialTicks) {
        Vector2d mouse = frameCursor == null ? new Vector2d(-1) : frameCursor;
        asCurrentScreen(() -> screen.renderWithTooltip(graphics, (int) mouse.x, (int) mouse.y, partialTicks));
    }

    @Nullable
    private Vector2d cursorPosition(float partialTicks) {
        if (cursor.to() == null) return null;
        Vector2d to = cursor.to().locate(this);
        float progress = cursor.progress(partialTicks);
        if (to == null || progress == 1) return to;
        // A hidden cursor enters from the bottom of the screen.
        Vector2d from = cursor.from() == null ? null : cursor.from().locate(this);
        if (from == null) from = new Vector2d(width / 2., height);
        return from.lerp(to, progress, new Vector2d());
    }

    @Nullable
    Vector2d cursor() {
        return frameCursor;
    }

    void renderCursor(GuiGraphics graphics, ControllerScreenElement owner) {
        if (frameCursor == null) return;
        graphics.pose().pushPose();
        Vector2d point = owner.onScreen(frameCursor);
        graphics.pose().translate((int) point.x, (int) point.y, 0);
        if (clickTicks > 0) renderPrompt(graphics);
        graphics.pose().translate(0, 0, 250);
        graphics.blitSprite(CURSOR_SPRITE, 0, 0, 9, 14);
        graphics.pose().popPose();
    }

    /** Laid out like ponder's own input prompts. */
    private void renderPrompt(GuiGraphics graphics) {
        var font = Minecraft.getInstance().font;
        int iconSize = clickIcon == null ? 0 : 24;
        int keysWidth = keys.isEmpty() ? 0 : Math.max(12, font.width(keys) + 4);
        int height = Math.max(iconSize, 12);
        graphics.pose().pushPose();
        graphics.pose().translate(0, -6, 0);   // clear of the hover tooltip
        PonderUI.renderSpeechBox(graphics, 0, 0, keysWidth + iconSize, height, false, Pointing.DOWN, true);
        graphics.pose().translate(0, 0, 200);
        graphics.drawString(font, keys, (keysWidth - font.width(keys) + 1) / 2, (height - font.lineHeight) / 2 + 1, PonderPalette.WHITE.getColor(), false);
        if (clickIcon != null) {
            graphics.pose().translate(keysWidth, 0, 0);
            graphics.pose().scale(1.5f, 1.5f, 1.5f);
            clickIcon.render(graphics, 0, 0);
        }
        graphics.pose().popPose();
    }

    /** Some widgets read {@link Minecraft#screen}, or put their tooltip on it. */
    private void asCurrentScreen(Runnable action) {
        Minecraft mc = Minecraft.getInstance();
        Screen previous = mc.screen;
        mc.screen = screen;
        try {
            action.run();
        } finally {
            mc.screen = previous;
        }
    }
}
