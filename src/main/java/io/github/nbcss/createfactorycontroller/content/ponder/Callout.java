package io.github.nbcss.createfactorycontroller.content.ponder;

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
    private static final int POINTER_LENGTH = 28;
    private static final int MARGIN = 8;

    private final ControllerScreenElement owner;
    @Nullable private final Anchor anchor;
    private final Supplier<String> text;
    private final boolean vertical;

    Callout(ControllerScreenElement owner, @Nullable Anchor anchor, Supplier<String> text, boolean vertical) {
        this.owner = owner;
        this.anchor = anchor;
        this.text = text;
        this.vertical = vertical;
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
        Font font = Minecraft.getInstance().font;
        int width = target == null ? Math.min(330, graphics.guiWidth() - 2 * MARGIN) : MAX_WIDTH;
        List<FormattedCharSequence> lines = font.split(Component.literal(text.get()), width);
        int boxWidth = lines.stream().mapToInt(font::width).max().orElse(0);
        int boxHeight = lines.size() * font.lineHeight;

        int x = target == null ? graphics.guiWidth() / 2 : (int) target.x;
        int y = target == null ? 0 : (int) target.y;
        int colour = getPalette().getColorObject().scaleAlphaForText(fade).getRGB();
        boolean right = x + POINTER_LENGTH + boxWidth + MARGIN <= graphics.guiWidth();
        int boxX = vertical ? Math.min(x, graphics.guiWidth() - boxWidth - MARGIN)
                : right ? x + POINTER_LENGTH : Math.max(MARGIN, x - POINTER_LENGTH - boxWidth);
        int boxY = Mth.clamp(vertical ? y + POINTER_LENGTH : y + 5, MARGIN, bottom - boxHeight - MARGIN);

        if (target == null) {
            boxX = x - boxWidth / 2;
            boxY = bottom - boxHeight - 1;
        } else if (vertical) {
            int lineEnd = y + (int) ((boxY - y) * fade);
            graphics.fill(x, y, x + 1, lineEnd, colour);
            graphics.fill(x + 1, y, x + 2, lineEnd, 0xFF393939);
        } else {
            int lineEnd = x + (int) (((right ? boxX + boxWidth : boxX) - x) * fade);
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
