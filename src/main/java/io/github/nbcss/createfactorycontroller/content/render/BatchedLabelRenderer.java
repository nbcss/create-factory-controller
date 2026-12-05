package io.github.nbcss.createfactorycontroller.content.render;

import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.nbcss.createfactorycontroller.mixin.FontAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.EmptyGlyph;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Batched text labels. Drawing through the shared GUI buffer flushes on every text render-type switch: per glyph
 * font page, and twice per {@link Font#drawInBatch8xOutline} (outline and fill types differ). Here each render type
 * gets its own buffer and labels are drawn in two passes, all 8x outlines then all texts (with their drop shadows):
 * one draw per font page per pass.
 */
public final class BatchedLabelRenderer {

    static final Batch BATCH = new Batch();

    private BatchedLabelRenderer() {}

    public static final class Batch {

        private record Label(Matrix4f pose, FormattedCharSequence text, float x, float y, int color, boolean dropShadow) {}

        private final ArrayList<Label> outlines = new ArrayList<>();   // color = outline colour
        private final ArrayList<Label> labels = new ArrayList<>();
        // Font pages are few and stable across reloads (memoized render types), so these buffers live for the session.
        private final Map<RenderType, ByteBufferBuilder> memory = new HashMap<>();
        private final Map<RenderType, BufferBuilder> started = new LinkedHashMap<>();
        private final MultiBufferSource source = type -> started.computeIfAbsent(type, t -> new BufferBuilder(
                memory.computeIfAbsent(t, k -> new ByteBufferBuilder(RenderType.TRANSIENT_BUFFER_SIZE)), t.mode(), t.format()));

        /** Captures the current pose; {@code (x, y)} is the text origin in that pose. */
        public void add(PoseStack pose, FormattedCharSequence text, float x, float y, int color, boolean dropShadow) {
            labels.add(new Label(new Matrix4f(pose.last().pose()), text, x, y, color, dropShadow));
        }

        /** {@link #add} with the {@link Font#drawInBatch8xOutline} look. */
        public void add8xOutline(PoseStack pose, FormattedCharSequence text, float x, float y, int color, int outlineColor) {
            Matrix4f matrix = new Matrix4f(pose.last().pose());
            outlines.add(new Label(matrix, text, x, y, outlineColor, false));
            labels.add(new Label(matrix, text, x, y, color, false));
        }

        public void flush() {
            if (labels.isEmpty()) return;
            Minecraft.getInstance().getProfiler().push("BatchedLabelRenderer");

            Font font = Minecraft.getInstance().font;
            if (!outlines.isEmpty()) {
                for (Label outline : outlines) renderOutline(font, outline);
                draw();
            }
            for (Label label : labels)
                font.drawInBatch(label.text(), label.x(), label.y(), label.color(), label.dropShadow(), label.pose(),
                        source, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            draw();
            outlines.clear();
            labels.clear();

            Minecraft.getInstance().getProfiler().pop();
        }

        /** The 8 offset copies of {@link Font#drawInBatch8xOutline}, glyph for glyph (per-glyph shadow offset). */
        private void renderOutline(Font font, Label outline) {
            FontAccessor access = (FontAccessor) font;
            boolean filterFishy = access.cfc$filterFishyGlyphs();
            int c = outline.color();
            if ((c & 0xFC000000) == 0) c |= 0xFF000000;   // Font#adjustColor
            float r = (c >> 16 & 0xFF) / 255f, g = (c >> 8 & 0xFF) / 255f, b = (c & 0xFF) / 255f, a = (c >>> 24) / 255f;

            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (dx == 0 && dy == 0) continue;
                    float[] x = {outline.x()};
                    int ox = dx, oy = dy;
                    outline.text().accept((pos, style, codePoint) -> {
                        FontSet set = access.cfc$getFontSet(style.getFont());
                        GlyphInfo info = set.getGlyphInfo(codePoint, filterFishy);
                        BakedGlyph glyph = style.isObfuscated() && codePoint != 32
                                ? set.getRandomGlyph(info) : set.getGlyph(codePoint);
                        boolean bold = style.isBold();
                        if (!(glyph instanceof EmptyGlyph)) {
                            float gx = x[0] + ox * info.getShadowOffset(), gy = outline.y() + oy * info.getShadowOffset();
                            VertexConsumer buffer = source.getBuffer(glyph.renderType(Font.DisplayMode.NORMAL));
                            glyph.render(style.isItalic(), gx, gy, outline.pose(), buffer, r, g, b, a, LightTexture.FULL_BRIGHT);
                            if (bold)
                                glyph.render(style.isItalic(), gx + info.getBoldOffset(), gy, outline.pose(), buffer,
                                        r, g, b, a, LightTexture.FULL_BRIGHT);
                        }
                        x[0] += info.getAdvance(bold);
                        return true;
                    });
                }
            }
        }

        /** {@code BufferSource#endBatch} per started type, depth test off like {@code GuiGraphics#flush}. */
        private void draw() {
            RenderSystem.disableDepthTest();
            for (Map.Entry<RenderType, BufferBuilder> entry : started.entrySet()) {
                MeshData mesh = entry.getValue().build();
                if (mesh == null) continue;
                RenderType type = entry.getKey();
                if (type.sortOnUpload()) mesh.sortQuads(memory.get(type), RenderSystem.getVertexSorting());
                type.draw(mesh);
            }
            started.clear();
            RenderSystem.enableDepthTest();
        }
    }
}
