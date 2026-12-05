package io.github.nbcss.createfactorycontroller.content.render;

import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.gui.widget.VirtualComponentWidget;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2d;

import java.util.Set;

public class ComponentRenderingHelper {

    /** All placed component positions this frame, set once per render pass; passed to each widget via the params. */
    private Set<VirtualComponentPosition> occupiedCells = Set.of();

    public void setOccupiedCells(Set<VirtualComponentPosition> occupiedCells) {
        this.occupiedCells = occupiedCells;
    }

    /** Parameters passed to {@link VirtualComponentWidget} rendering methods. */
    public record RenderingParameters(
            GuiGraphics graphics,
            Vector2d mousePosition,
            boolean renderOverlay,
            ResourceIconRenderer.Batch batchRenderedItems,
            BatchedLabelRenderer.Batch batchRenderedLabels,
            Set<VirtualComponentPosition> occupiedCells

    ) implements VirtualComponentWidget.RenderingParameters {

        @Override
        public void addBatchRenderedItem(ItemStack stack, int x, int y) {
            batchRenderedItems.add(graphics.pose(), stack, x, y);
        }

        @Override
        public void addBatchRenderedLabel(FormattedCharSequence text, float x, float y, int color, boolean dropShadow) {
            batchRenderedLabels.add(graphics.pose(), text, x, y, color, dropShadow);
        }

        @Override
        public void addBatchRenderedLabel8xOutline(FormattedCharSequence text, float x, float y, int color, int outlineColor) {
            batchRenderedLabels.add8xOutline(graphics.pose(), text, x, y, color, outlineColor);
        }

    }

    public RenderingParameters params(GuiGraphics graphics, Vector2d mousePosition, boolean mouseOver) {
        return new RenderingParameters(graphics, mousePosition, mouseOver, ResourceIconRenderer.BATCH,
                BatchedLabelRenderer.BATCH, occupiedCells);
    }

    public void flushBuffers(GuiGraphics graphics) {
        graphics.flush();
        ResourceIconRenderer.BATCH.flush(graphics);
        BatchedLabelRenderer.BATCH.flush();
    }
}
