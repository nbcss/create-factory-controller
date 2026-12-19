package io.github.nbcss.createfactorycontroller.content.render;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenCustomHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;


public final class ItemIconAtlas {

    private static final int MAX_CELL = 256, PAGE_CELLS = 32, KEEP_FRAMES = 20;
    /** How far an icon may reach past each edge, in icon widths. */
    private static final float PADDING = 0.5f, TOLERANCE = 0.002f;
    private static final Direction[] SIDES = Arrays.copyOf(Direction.values(), 7);
    private static final Map<Integer, Page> PAGES = new TreeMap<>();
    private static long frame;

    private ItemIconAtlas() {}

    private static final class Cell {
        final ItemStack stack;
        final int index;
        BakedModel model;
        float overflow;
        boolean ready;

        Cell(ItemStack stack, int index) {
            this.stack = stack;
            this.index = index;
        }
    }

    private static final class Page {
        final int size, margin, side, stride, cols, width, height, capacity;
        final Map<ItemStack, Cell> cells = new Object2ObjectOpenCustomHashMap<>(ItemStackLinkedSet.TYPE_AND_TAG);
        final List<Cell> pending = new ArrayList<>();
        final ByteBufferBuilder memory = new ByteBufferBuilder(RenderType.TRANSIENT_BUFFER_SIZE);
        TextureTarget target;
        BufferBuilder quads;
        long lastUsed, clearedFrame = -1;

        Page(int size, boolean padded) {
            this.size = size;
            margin = padded ? Mth.ceil(size * PADDING) : 0;
            side = size + 2 * margin;
            stride = side + 1;   // 1 px transparent gutter: linear filtering never samples a neighbour
            var window = Minecraft.getInstance().getWindow();
            width = Math.min(window.getWidth(), stride * PAGE_CELLS);
            height = Math.min(window.getHeight(), stride * PAGE_CELLS);
            cols = width / stride;
            capacity = cols * (height / stride);
        }

        void close() {
            if (target != null) target.destroyBuffers();
            memory.close();
        }
    }

    /** Queues the icon drawn by {@code pose} over {@code (x, y)..(x+16, y+16)}; false = not cached yet, draw it live. */
    public static boolean add(Matrix4f pose, ItemStack stack, BakedModel model, int x, int y) {
        return add(pose, stack, model, x, y, false);
    }

    private static boolean add(Matrix4f pose, ItemStack stack, BakedModel model, int x, int y, boolean padded) {
        int size = Mth.ceil(16 * pose.m00() * (float) Minecraft.getInstance().getWindow().getGuiScale());
        if (size < 1 || size > MAX_CELL) return false;
        Page page = PAGES.computeIfAbsent(padded ? size + MAX_CELL : size, key -> new Page(size, padded));
        if (page.capacity == 0) return false;
        page.lastUsed = frame;

        Cell cell = page.cells.get(stack);
        if (cell == null) {
            if (page.cells.size() == page.capacity) {
                if (page.clearedFrame == frame) return false;   // more distinct icons on screen than fit
                page.cells.clear();
                page.pending.clear();
                page.clearedFrame = frame;
            }
            cell = new Cell(stack.copy(), page.cells.size());
            page.cells.put(cell.stack, cell);
        }
        float room = padded ? PADDING : TOLERANCE;
        if (cell.model != model) {
            cell.model = model;
            cell.ready = false;
            cell.overflow = overflow(cell.stack, model);
            if (cell.overflow <= room) page.pending.add(cell);
        }
        if (cell.overflow > room)
            return !padded && cell.overflow <= PADDING && add(pose, stack, model, x, y, true);
        if (!cell.ready) return false;

        float cx = cell.index % page.cols * page.stride, cy = cell.index / page.cols * page.stride;
        float u0 = cx / page.width, u1 = (cx + page.side) / page.width;
        float v0 = 1 - cy / page.height, v1 = 1 - (cy + page.side) / page.height;   // framebuffer rows are bottom-up
        float m = 16f * page.margin / size, x0 = x - m, y0 = y - m, x1 = x + 16 + m, y1 = y + 16 + m;
        float[] c = RenderSystem.getShaderColor();
        float r = c[0] * c[3], g = c[1] * c[3], b = c[2] * c[3], a = c[3];
        if (page.quads == null)
            page.quads = new BufferBuilder(page.memory, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        page.quads.addVertex(pose, x0, y0, 150).setUv(u0, v0).setColor(r, g, b, a);
        page.quads.addVertex(pose, x0, y1, 150).setUv(u0, v1).setColor(r, g, b, a);
        page.quads.addVertex(pose, x1, y1, 150).setUv(u1, v1).setColor(r, g, b, a);
        page.quads.addVertex(pose, x1, y0, 150).setUv(u1, v0).setColor(r, g, b, a);
        return true;
    }

    /** Draws the queued icons. The shader colour (e.g. a ghost's alpha) was baked into the vertices by {@link #add}. */
    public static void flush() {
        for (Page page : PAGES.values()) {
            MeshData mesh = page.quads == null ? null : page.quads.build();
            page.quads = null;
            if (mesh == null) continue;
            float[] color = RenderSystem.getShaderColor().clone();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, page.target.getColorTextureId());
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            RenderSystem.disableDepthTest();
            BufferUploader.drawWithShader(mesh);
            RenderSystem.enableDepthTest();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
        }
    }

    /** Frame start (main target bound, no GUI state yet): drops idle pages and fills pending cells. */
    public static void prepare() {
        if (PAGES.isEmpty()) return;
        frame++;
        Minecraft mc = Minecraft.getInstance();
        boolean closed = PAGES.values().removeIf(page -> {
            if (frame - page.lastUsed <= KEEP_FRAMES) return false;
            page.close();
            return true;
        });
        if (closed) mc.getMainRenderTarget().bindWrite(true);   // destroyBuffers binds framebuffer 0
        if (PAGES.values().stream().allMatch(page -> page.pending.isEmpty())) return;

        mc.getProfiler().push("ItemIconAtlas");
        float far = ClientHooks.getGuiFarPlane();
        float[] color = RenderSystem.getShaderColor().clone();
        RenderSystem.backupProjectionMatrix();
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        modelView.translation(0, 0, 10000F - far);   // GameRenderer's GUI view
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        try {
            for (Page page : PAGES.values()) {
                if (page.pending.isEmpty()) continue;
                if (page.target == null) {
                    page.target = new TextureTarget(page.width, page.height, true, Minecraft.ON_OSX);
                    page.target.setClearColor(0, 0, 0, 0);
                    page.target.clear(Minecraft.ON_OSX);
                    page.target.setFilterMode(GL11.GL_LINEAR);
                }
                page.target.bindWrite(true);
                RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, page.width, page.height, 0, 1000, far),
                        VertexSorting.ORTHOGRAPHIC_Z);
                for (Cell cell : page.pending) {
                    int cx = cell.index % page.cols * page.stride, cy = cell.index / page.cols * page.stride;
                    RenderSystem.enableScissor(cx, page.height - cy - page.side, page.side, page.side);
                    RenderSystem.clearColor(0, 0, 0, 0);
                    RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
                    // GuiGraphics#renderItem's transform, scaled from 16 GUI units to the icon's pixel size.
                    PoseStack pose = new PoseStack();
                    pose.translate(cx + page.side / 2f, cy + page.side / 2f, 150);
                    pose.scale(page.size, -page.size, page.size);
                    if (cell.model.usesBlockLight()) Lighting.setupFor3DItems();
                    else Lighting.setupForFlatItems();
                    mc.getItemRenderer().render(cell.stack, ItemDisplayContext.GUI, false, pose, buffers,
                            LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, cell.model);
                    buffers.endBatch();
                    cell.ready = true;
                }
                page.pending.clear();
            }
        } finally {
            RenderSystem.disableScissor();
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
            modelView.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            mc.getMainRenderTarget().bindWrite(true);
            mc.getProfiler().pop();
        }
    }

    /**
     * How far the model reaches past the icon's edges, in icon widths. Infinite for icons that can't be cached because
     * their pixels change without the stack or resolved model changing.
     */
    private static float overflow(ItemStack stack, BakedModel model) {
        PoseStack pose = new PoseStack();
        model = model.applyTransform(ItemDisplayContext.GUI, pose, false);
        if (stack.hasFoil() || model.isCustomRenderer()) return Float.POSITIVE_INFINITY;
        pose.translate(-0.5f, -0.5f, -0.5f);
        float reach = 0.5f;
        Vector3f vertex = new Vector3f();
        RandomSource random = RandomSource.create();
        for (BakedModel pass : model.getRenderPasses(stack, true)) {
            for (Direction side : SIDES) {
                random.setSeed(42);
                for (BakedQuad quad : pass.getQuads(null, side, random)) {
                    if (quad.getSprite().contents().createTicker() != null) return Float.POSITIVE_INFINITY;
                    int[] data = quad.getVertices();
                    for (int i = IQuadTransformer.POSITION; i < data.length; i += IQuadTransformer.STRIDE) {
                        vertex.set(Float.intBitsToFloat(data[i]), Float.intBitsToFloat(data[i + 1]),
                                Float.intBitsToFloat(data[i + 2])).mulPosition(pose.last().pose());
                        reach = Math.max(reach, Math.max(Math.abs(vertex.x), Math.abs(vertex.y)));
                    }
                }
            }
        }
        return reach - 0.5f;
    }
}
