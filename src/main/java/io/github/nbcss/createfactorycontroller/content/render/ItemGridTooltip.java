package io.github.nbcss.createfactorycontroller.content.render;

import com.simibubi.create.content.logistics.BigItemStack;
import io.github.nbcss.createfactorycontroller.api.ResourceType;
import io.github.nbcss.createfactorycontroller.content.gui.screen.AmountHelper;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jspecify.annotations.NonNull;

import java.util.List;

/** Tooltip rows of item icons with slot-style counts, {@link #COLUMNS} per row. */
@OnlyIn(Dist.CLIENT)
public record ItemGridTooltip(List<BigItemStack> stacks) implements ClientTooltipComponent {

    private static final int COLUMNS = 6;
    private static final int CELL = 18;

    @Override
    public int getHeight() {
        return (stacks.size() + COLUMNS - 1) / COLUMNS * CELL + 2;
    }

    @Override
    public int getWidth(@NonNull Font font) {
        return Math.min(stacks.size(), COLUMNS) * CELL;
    }

    @Override
    public void renderImage(@NonNull Font font, int x, int y, @NonNull GuiGraphics gfx) {
        for (int i = 0; i < stacks.size(); i++) {
            BigItemStack b = stacks.get(i);
            int itemX = x + i % COLUMNS * CELL + 1, itemY = y + i / COLUMNS * CELL + 1;
            ResourceIconRenderer.render(gfx, b.stack, itemX, itemY);
            AmountHelper.drawCount(gfx, font, b.stack, itemX, itemY, b.count, ResourceType.of(b.stack), "");
        }
    }
}
