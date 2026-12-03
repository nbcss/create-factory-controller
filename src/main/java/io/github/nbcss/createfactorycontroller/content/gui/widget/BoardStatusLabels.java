package io.github.nbcss.createfactorycontroller.content.gui.widget;

import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerBlockEntity;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerMenu;
import io.github.nbcss.createfactorycontroller.content.helper.Rect2i;
import io.github.nbcss.createfactorycontroller.content.helper.TooltipBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.function.DoubleSupplier;
import java.util.function.IntPredicate;

/** The board's component count and zoom labels, right of the network selector. */
public class BoardStatusLabels implements ControllerScreenElement {
    private static final ResourceLocation CAPACITY_ICON = ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/capacity_icon");
    private static final int CAPACITY_ICON_SIZE = 8;
    private static final ResourceLocation ZOOM_ICON = ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/zoom_icon");
    private static final int ZOOM_ICON_SIZE = 10;
    private static final int COLOR = 0xFFE2E2E2, FULL_COLOR = 0xFFFF5555;

    private final FactoryControllerMenu menu;
    private final DoubleSupplier zoom;
    /** Whether something is drawn over the labels' row up to the given right edge; they then hide. */
    private final IntPredicate coveredUpTo;
    @Nullable private Rect2i capacityBounds, zoomBounds;

    public BoardStatusLabels(FactoryControllerMenu menu, DoubleSupplier zoom, IntPredicate coveredUpTo) {
        this.menu = menu;
        this.zoom = zoom;
        this.coveredUpTo = coveredUpTo;
    }

    public void render(GuiGraphics graphics, Font font, int x, int y) {
        int row1Y = y + font.lineHeight + 2;
        int count = menu.components.size();
        int max = FactoryControllerBlockEntity.maxComponents();
        String capacity = count + "/" + max;
        int capacityX = x + CAPACITY_ICON_SIZE + 3;
        String zoomText = String.format(Locale.ROOT, "%.2f", zoom.getAsDouble() / 2.0);
        if (zoomText.contains(".")) zoomText = zoomText.replaceAll("0+$", "").replaceAll("\\.$", "");
        zoomText = "x" + zoomText;
        int zoomX = x + ZOOM_ICON_SIZE + 1;
        if (coveredUpTo.test(Math.max(capacityX + font.width(capacity), zoomX + font.width(zoomText)))) {
            capacityBounds = zoomBounds = null;
            return;
        }
        graphics.blitSprite(CAPACITY_ICON, x, y + (font.lineHeight - CAPACITY_ICON_SIZE) / 2,
                CAPACITY_ICON_SIZE, CAPACITY_ICON_SIZE);
        graphics.drawString(font, capacity, capacityX, y, count >= max ? FULL_COLOR : COLOR, true);
        capacityBounds = Rect2i.fromXYWH(x, y, capacityX + font.width(capacity) - x, font.lineHeight);

        graphics.blitSprite(ZOOM_ICON, x, row1Y + (font.lineHeight - ZOOM_ICON_SIZE) / 2, ZOOM_ICON_SIZE, ZOOM_ICON_SIZE);
        graphics.drawString(font, zoomText, zoomX, row1Y, COLOR, true);
        zoomBounds = Rect2i.fromXYWH(x, row1Y, zoomX + font.width(zoomText) - x, font.lineHeight);
    }

    @Override
    public boolean isMouseOver(double x, double y) {
        return menu.hasSignal() && (contains(capacityBounds, x, y) || contains(zoomBounds, x, y));
    }

    @Override
    public List<FormattedCharSequence> tooltipAt(double x, double y) {
        String key = contains(capacityBounds, x, y) ? "createfactorycontroller.gui.capacity"
                : contains(zoomBounds, x, y) ? "createfactorycontroller.gui.zoom" : null;
        return key == null ? List.of() : TooltipBuilder.of(Minecraft.getInstance().font)
                .line(Component.translatable(key)).build();
    }

    private static boolean contains(@Nullable Rect2i bounds, double x, double y) {
        return bounds != null && bounds.contains((int) x, (int) y, Rect2i.Boundary.HALF_OPEN);
    }
}
