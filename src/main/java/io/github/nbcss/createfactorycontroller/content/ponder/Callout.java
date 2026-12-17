package io.github.nbcss.createfactorycontroller.content.ponder;

import io.github.nbcss.createfactorycontroller.content.ponder.ControllerSceneBuilder.Placement;
import net.createmod.catnip.gui.element.BoxElement;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.TextWindowElement;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2d;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.function.Supplier;

/** A text box pointing at a spot in the demo GUI. A {@link TextWindowElement} so ponder's slow reading mode counts it. */
final class Callout extends TextWindowElement {
    static final int CAPTION_HEIGHT = 22;
    private static final int MAX_WIDTH = 160;
    private static final int MIN_WIDTH = 80;
    private static final int POINTER_LENGTH = 36;
    private static final int TAG_COLUMN = 62;
    private static final int MARGIN = 8;

    private final ControllerScreenElement owner;
    @Nullable private final Anchor anchor;
    private final Supplier<String> text;
    private final Placement placement;

    Callout(ControllerScreenElement owner, @Nullable Anchor anchor, Supplier<String> text, Placement placement) {
        this.owner = owner;
        this.anchor = anchor;
        this.text = text;
        this.placement = placement;
    }

    @Override
    public boolean isVisible() {
        return owner.isVisible() && super.isVisible();
    }

    /** Ponder draws overlay elements in no fixed order, so {@link ControllerScreenElement} calls {@link #draw} instead. */
    @Override
    public void render(@NonNull PonderScene scene,
                       @NonNull PonderUI screen,
                       @NonNull GuiGraphics graphics,
                       float partialTicks, float fade) {}

    void draw(ControllerSession session, GuiGraphics graphics, int bottom, float partialTicks) {
        if (owner.session() != session) return;
        float fade = getFade(partialTicks);
        if (fade < 1 / 16f) return;
        Vector2d target = anchor == null ? null : anchor.locate(session);
        if (anchor != null && target == null) return;
        if (target != null) target = owner.onScreen(target);
        int x = target == null ? graphics.guiWidth() / 2 : (int) target.x;
        int y = target == null ? 0 : (int) target.y;
        boolean right = placement == Placement.RIGHT;
        int space = right ? graphics.guiWidth() - MARGIN - x : x - TAG_COLUMN;
        // Shorten the pointer on narrow windows. If the text still won't fit, keep clear of hover tooltips.
        int length = Math.min(POINTER_LENGTH, space - MIN_WIDTH);
        if (placement == Placement.UPPER_LEFT && length >= 18)
            length = Math.max(18, Math.min(length, space - 100));
        boolean vertical = placement == Placement.BELOW || placement == Placement.ABOVE || length < 18;
        int width = target == null ? Math.min(330, graphics.guiWidth() - 2 * MARGIN) : MAX_WIDTH;
        if (target != null && !vertical)
            width = Math.min(width, space - length);
        Font font = Minecraft.getInstance().font;
        List<FormattedCharSequence> lines = font.split(Component.literal(text.get()), width);
        int boxWidth = lines.stream().mapToInt(font::width).max().orElse(0);
        int boxHeight = lines.size() * font.lineHeight;

        int colour = getPalette().getColorObject().scaleAlphaForText(fade).getRGB();
        int boxX = vertical ? Math.min(x, graphics.guiWidth() - boxWidth - MARGIN)
                : right ? x + length : x - length - boxWidth;
        boolean above = placement == Placement.ABOVE || placement == Placement.UPPER_LEFT;
        int gap = vertical ? POINTER_LENGTH : 5;
        int boxY = Mth.clamp(above ? y - gap - boxHeight : y + gap, ControllerScreenElement.PONDER_TITLE_HEIGHT,
                bottom - boxHeight - MARGIN);

        if (target == null) {
            boxX = x - boxWidth / 2;
            boxY = bottom - boxHeight - 1;
        } else if (vertical) {
            int lineEnd = y + (int) ((boxY + (above ? boxHeight : 0) - y) * fade);
            graphics.fill(x, y, x + 1, lineEnd, colour);
            graphics.fill(x + 1, y, x + 2, lineEnd, 0xFF393939);
        } else {
            int lineEnd = x + (int) (((right ? boxX : boxX + boxWidth) - x) * fade);
            graphics.fill(Math.min(x, lineEnd), y, Math.max(x, lineEnd), y + 1, colour);
            graphics.fill(Math.min(x, lineEnd), y + 1, Math.max(x, lineEnd), y + 2, 0xFF393939);
        }

        new BoxElement()
                .withBackground(PonderUI.BACKGROUND_FLAT)
                .gradientBorder(COLOR_WINDOW_BORDER)
                .at(boxX, boxY, 0)
                .withBounds(boxWidth, boxHeight - 1)
                .withAlpha(fade)
                .render(graphics);

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 100);
        for (int i = 0; i < lines.size(); i++) {
            int left = target == null ? x - font.width(lines.get(i)) / 2 : boxX;
            graphics.drawString(font, lines.get(i), left, boxY + i * font.lineHeight, colour, false);
        }
        graphics.pose().popPose();
    }
}
