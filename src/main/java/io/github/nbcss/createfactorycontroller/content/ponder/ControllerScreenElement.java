package io.github.nbcss.createfactorycontroller.content.ponder;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import io.github.nbcss.createfactorycontroller.content.gui.screen.ConfigureRedstoneLinkScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.ScreenSounds;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.createmod.ponder.api.element.PonderSceneElement;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.AnimatedOverlayElementBase;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.neoforged.neoforge.client.ClientHooks;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector2d;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Draws a live controller screen (the board, or a component screen over it) inside a ponder scene. The screen is drawn
 * with the scene's blocks, so that ponder's title lands on top of it; callouts and cursor are drawn with the overlay.
 */
public class ControllerScreenElement extends AnimatedOverlayElementBase implements PonderSceneElement {
    static final int PONDER_TITLE_HEIGHT = 63;
    private static final int SCREEN_TOP = 24;
    private static final int PONDER_CONTROLS_HEIGHT = 56;
    private static final int MIN_SCREEN_HEIGHT = 216;
    private static final int FADE_TICKS = 5;
    private static final int DEPTH = 390;
    private static final int BACKDROP_TOP = 0xC0101010;
    private static final int BACKDROP_BOTTOM = 0xD0101010;

    private static RenderTarget target;
    private static boolean muted;

    private final PonderBoard start;
    @Nullable private ControllerSession session;
    private boolean closing;
    private int fadeAge;
    /** Ponder skips the overlay in identify mode; the screen then hides too, to show the blocks being identified. */
    private boolean overlayDrawn;
    private boolean skipRequested, skipping;

    public ControllerScreenElement(PonderBoard start) {
        this.start = start;
        setVisible(false);
    }

    @Nullable
    ControllerSession session() {
        return session;
    }

    void open(PonderScene scene) {
        reset(scene);
        PonderControllerMenu menu = start.load();
        if (menu == null) return;
        session = new ControllerSession(menu, width(), height());
        setVisible(true);
    }

    /** Whether the sound about to play belongs to a step the viewer is skipping over. */
    public static boolean isMuted() {
        return muted;
    }

    /** Runs a step of the scene, silently while skipping: a skip runs all its steps at once. */
    void run(Runnable step) {
        muted = skipping;
        try {
            step.run();
        } finally {
            muted = false;
        }
    }

    /** Called ahead of every skipped tick. */
    @Override
    public void whileSkipping(PonderScene scene) {
        skipRequested = true;
    }

    @Override
    public void reset(PonderScene scene) {
        setVisible(false);
        session = null;
        fade.startWithValue(0);
        closing = false;
        fadeAge = 0;
    }

    void close() {
        if (session == null || closing) return;
        ScreenSounds.controllerClose();
        closing = true;
        fadeAge = 0;
    }

    @Override
    public void tick(PonderScene scene) {
        skipping = skipRequested;
        skipRequested = false;
        if (session == null) return;
        boolean fadedByPonder = fadeAge > FADE_TICKS && getFade(0) == 0 && getFade(1) == 0;
        if (fadedByPonder || closing && fadeAge == FADE_TICKS) {
            reset(scene);
            return;
        }
        // One extra tick at the end settles the interpolation.
        if (fadeAge <= FADE_TICKS) {
            float progress = Math.min(1, ++fadeAge / (float) FADE_TICKS);
            setFade(closing ? 1 - progress : progress);
        }
        run(session::tick);
    }

    @Override
    public void renderFirst(PonderLevel world, MultiBufferSource buffer, GuiGraphics graphics, float partialTicks) {}

    @Override
    public void renderLayer(PonderLevel world, MultiBufferSource buffer, RenderType type, GuiGraphics graphics,
                            float partialTicks) {}

    @Override
    public void renderLast(PonderLevel world, MultiBufferSource buffer, GuiGraphics graphics, float partialTicks) {
        ControllerSession session = this.session;
        float fade = getFade(partialTicks);
        if (session == null || fade <= 0 || !overlayDrawn) return;
        overlayDrawn = false;
        session.prepareFrame(width(), height(), partialTicks);
        graphics.flush();
        if (buffer instanceof SuperRenderTypeBuffer blocks) blocks.draw();

        // Ponder's scene projection is shifted; screens need the normal GUI one.
        Matrix4f sceneProjection = RenderSystem.getProjectionMatrix();
        VertexSorting sceneSorting = RenderSystem.getVertexSorting();
        Window window = Minecraft.getInstance().getWindow();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, window.getGuiScaledWidth(),
                window.getGuiScaledHeight(), 0, 1000, ClientHooks.getGuiFarPlane()), VertexSorting.ORTHOGRAPHIC_Z);
        renderOffscreen(session, partialTicks);
        drawTarget(fade);
        RenderSystem.setProjectionMatrix(sceneProjection, sceneSorting);
    }

    @Override
    public void render(PonderScene scene, PonderUI ui, GuiGraphics graphics, float partialTicks, float fade) {
        ControllerSession session = this.session;
        overlayDrawn = true;
        if (session == null || fade <= 0) return;
        graphics.flush();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);   // written by drawTarget
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 500);
        scene.forEachVisible(Callout.class, callout -> callout.draw(session, graphics, bottom(), partialTicks));
        graphics.pose().translate(0, 0, 150);
        if (fade == 1) session.renderCursor(graphics, this);
        graphics.pose().popPose();
    }

    /** Scissoring ignores the pose and the screens clear depth mid-frame, so they get their own target at identity pose. */
    private void renderOffscreen(ControllerSession session, float partialTicks) {
        Minecraft mc = Minecraft.getInstance();
        RenderTarget main = mc.getMainRenderTarget();
        if (target == null) target = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        else if (target.width != main.width || target.height != main.height)
            target.resize(main.width, main.height, Minecraft.ON_OSX);

        float w = width(), h = mc.getWindow().getGuiScaledHeight(), left = left();
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, target.frameBufferId);
        GlStateManager._glBlitFrameBuffer(
                Math.round(main.width * left / w), Math.round(main.height * (1 - bottom() / h)),
                Math.round(main.width * (1 - left / w)), Math.round(main.height * (1 - SCREEN_TOP / h)),
                0, Math.round(target.height * (1 - height() / h)), target.width, target.height,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
        target.bindWrite(true);
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        Lighting.setupFor3DItems();

        try {
            GuiGraphics graphics = new GuiGraphics(mc, mc.renderBuffers().bufferSource()) {
                @Override
                public int guiHeight() {
                    return height() - Callout.CAPTION_HEIGHT;
                }
            };
            session.renderScreen(graphics, partialTicks);
            graphics.flush();

            RenderSystem.colorMask(false, false, false, true);
            RenderSystem.clearColor(0, 0, 0, 1);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        } finally {
            RenderSystem.colorMask(true, true, true, true);
            main.bindWrite(true);
        }
    }

    /** Also writes depth, just below the title's, to hide what ponder still draws of the world after this. */
    private void drawTarget(float fade) {
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1, 1, 1, fade);
        int w = width(), h = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        float left = left();

        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder backdrop = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        addBackdrop(backdrop, 0, 0, w, SCREEN_TOP, BACKDROP_TOP, BACKDROP_TOP);
        addBackdrop(backdrop, 0, bottom(), w, h, BACKDROP_BOTTOM, BACKDROP_BOTTOM);
        if (left > 0) {
            addBackdrop(backdrop, 0, SCREEN_TOP, left, bottom(), BACKDROP_TOP, BACKDROP_BOTTOM);
            addBackdrop(backdrop, w - left, SCREEN_TOP, w, bottom(), BACKDROP_TOP, BACKDROP_BOTTOM);
        }
        BufferUploader.drawWithShader(backdrop.buildOrThrow());

        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, target.getColorTextureId());
        float v = 1 - (float) height() / h;
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.addVertex(left, SCREEN_TOP, DEPTH).setUv(0, 1);
        buffer.addVertex(left, bottom(), DEPTH).setUv(0, v);
        buffer.addVertex(w - left, bottom(), DEPTH).setUv(1, v);
        buffer.addVertex(w - left, SCREEN_TOP, DEPTH).setUv(1, 1);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
    }

    private static void addBackdrop(BufferBuilder buffer, float x0, float y0, float x1, float y1, int top, int bottom) {
        buffer.addVertex(x0, y0, DEPTH).setColor(top);
        buffer.addVertex(x0, y1, DEPTH).setColor(bottom);
        buffer.addVertex(x1, y1, DEPTH).setColor(bottom);
        buffer.addVertex(x1, y0, DEPTH).setColor(top);
    }

    private static int width() {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth();
    }

    private static int bottom() {
        return Minecraft.getInstance().getWindow().getGuiScaledHeight() - PONDER_CONTROLS_HEIGHT;
    }

    /** Only shrink the demo when the available space would clip the component screens. */
    private int height() {
        // The link editor stacks its frequency panel above a full inventory, with the help tooltip at the top.
        int minimum = session != null && session.screen() instanceof ConfigureRedstoneLinkScreen ? 240 : MIN_SCREEN_HEIGHT;
        return Math.max(minimum, bottom() - SCREEN_TOP);
    }

    private float scale() {
        return (bottom() - SCREEN_TOP) / (float) height();
    }

    private float left() {
        return (1 - scale()) * width() / 2;
    }

    /** Keep captions, gestures and cursor at normal GUI scale while following the scaled demo. */
    Vector2d onScreen(Vector2d point) {
        float scale = scale();
        return new Vector2d(point).mul(scale).add(left(), SCREEN_TOP);
    }
}
