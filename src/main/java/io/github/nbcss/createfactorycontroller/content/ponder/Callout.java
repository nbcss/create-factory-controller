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
    private static final int CAPTION_WIDTH = 330;
    private static final int MAX_WIDTH = 160;
    private static final int MIN_WIDTH = 80;
    private static final int POINTER_LENGTH = 36;
    private static final int MIN_POINTER_LENGTH = 18;
    /** Between the pointer and the text of a box beside it; the box's border fills this. */
    private static final int BORDER = 3;
    /** How far the pointer runs along the box, as in ponder's own text boxes. */
    private static final int POINTER_OVERLAP = 10;
    /** Leaves room for an input prompt between the target and the text. */
    private static final int VERTICAL_GAP = 44;
    private static final int TAG_COLUMN = 62;
    private static final int MARGIN = 8;
    private static final int POINTER_SHADOW = 0xFF393939;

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
        Font font = Minecraft.getInstance().font;
        int colour = getPalette().getColorObject().scaleAlphaForText(fade).getRGB();
        if (target == null) {
            List<FormattedCharSequence> lines = split(font, Math.min(CAPTION_WIDTH, graphics.guiWidth() - 2 * MARGIN));
            int boxWidth = width(font, lines);
            drawBox(graphics, font, lines, (graphics.guiWidth() - boxWidth) / 2,
                    bottom - lines.size() * font.lineHeight - 1, boxWidth, true, colour, fade);
            return;
        }

        int x = (int) target.x, y = (int) target.y;
        Placement placement = choosePlacement(font, x, y, graphics.guiWidth(), bottom);
        boolean above = placement == Placement.ABOVE || placement == Placement.UPPER_LEFT;
        if (placement == Placement.ABOVE || placement == Placement.BELOW) {
            List<FormattedCharSequence> lines = split(font, MAX_WIDTH);
            int boxWidth = width(font, lines), boxHeight = lines.size() * font.lineHeight;
            int boxX = Math.max(MARGIN, Math.min(x - POINTER_OVERLAP, graphics.guiWidth() - boxWidth - MARGIN));
            int boxY = above ? y - VERTICAL_GAP - boxHeight : y + VERTICAL_GAP;
            int lineEnd = y + (int) ((above ? boxY + boxHeight + 1 - y : boxY - BORDER - y) * fade);
            graphics.fill(x, y, x + 1, lineEnd, colour);
            graphics.fill(x + 1, y, x + 2, lineEnd, POINTER_SHADOW);
            drawBox(graphics, font, lines, boxX, boxY, boxWidth, false, colour, fade);
            return;
        }

        boolean right = placement == Placement.RIGHT;
        int space = sideSpace(right, x, graphics.guiWidth());
        int length = Math.clamp(space - MIN_WIDTH, MIN_POINTER_LENGTH, POINTER_LENGTH);
        List<FormattedCharSequence> lines = split(font, Math.clamp(space - length, MIN_WIDTH, MAX_WIDTH));
        int boxWidth = width(font, lines), boxHeight = lines.size() * font.lineHeight;
        int boxX = right ? x + length : x - length - boxWidth;
        int boxY = Mth.clamp(above ? y - BORDER + 1 - boxHeight : y + BORDER, ControllerScreenElement.PONDER_TITLE_HEIGHT,
                bottom - boxHeight - MARGIN);
        boolean besideText = y >= boxY - 1 && y < boxY + boxHeight - 1;
        int reach = length + (besideText ? -BORDER : POINTER_OVERLAP);
        int lineEnd = x + (int) ((right ? reach : -reach) * fade);
        drawBox(graphics, font, lines, boxX, boxY, boxWidth, false, colour, fade);
        graphics.fill(Math.min(x, lineEnd), y, Math.max(x, lineEnd), y + 1, colour);
        graphics.fill(Math.min(x, lineEnd), y + 1, Math.max(x, lineEnd), y + 2, POINTER_SHADOW);
    }

    /** The wanted placement, or the first that leaves the target, its input prompt and the text clear of each other. */
    private Placement choosePlacement(Font font, int x, int y, int guiWidth, int bottom) {
        int height = split(font, MAX_WIDTH).size() * font.lineHeight;
        Placement second = placement == Placement.ABOVE ? Placement.RIGHT : Placement.BELOW;
        for (Placement option : List.of(placement, second, Placement.ABOVE, Placement.RIGHT, Placement.LEFT)) {
            boolean fits = switch (option) {
                case ABOVE -> y - VERTICAL_GAP - height >= ControllerScreenElement.PONDER_TITLE_HEIGHT;
                case BELOW -> y + VERTICAL_GAP + height <= bottom - MARGIN;
                default -> sideSpace(option == Placement.RIGHT, x, guiWidth) >= MIN_WIDTH + MIN_POINTER_LENGTH;
            };
            if (fits) return option;
        }
        return placement;
    }

    private static int sideSpace(boolean right, int x, int guiWidth) {
        return right ? guiWidth - MARGIN - x : x - TAG_COLUMN;
    }

    private List<FormattedCharSequence> split(Font font, int width) {
        return font.split(Component.literal(text.get()), width);
    }

    private static int width(Font font, List<FormattedCharSequence> lines) {
        return lines.stream().mapToInt(font::width).max().orElse(0);
    }

    private static void drawBox(GuiGraphics graphics, Font font, List<FormattedCharSequence> lines, int x, int y, int width,
                                boolean centred, int colour, float fade) {
        new BoxElement()
                .withBackground(PonderUI.BACKGROUND_FLAT)
                .gradientBorder(COLOR_WINDOW_BORDER)
                .at(x, y, 0)
                .withBounds(width, lines.size() * font.lineHeight - 1)
                .withAlpha(fade)
                .render(graphics);

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 100);
        for (int i = 0; i < lines.size(); i++) {
            int left = centred ? x + (width - font.width(lines.get(i))) / 2 : x;
            graphics.drawString(font, lines.get(i), left, y + i * font.lineHeight, colour, false);
        }
        graphics.pose().popPose();
    }
}
