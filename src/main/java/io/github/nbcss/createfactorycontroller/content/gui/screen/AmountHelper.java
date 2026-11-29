package io.github.nbcss.createfactorycontroller.content.gui.screen;

import io.github.nbcss.createfactorycontroller.ClientConfig;
import io.github.nbcss.createfactorycontroller.content.ResourceType;
import io.github.nbcss.createfactorycontroller.content.render.SpriteNumbersRender;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** Scroll-to-adjust and slot-count rendering for target amounts. */
@OnlyIn(Dist.CLIENT)
public final class AmountHelper {

    private AmountHelper() {}

    /**
     * Scrolls {@code cur} one notch in {@code dir} by the held modifiers, clamped to {@code min..max}..
     */
    public static int scroll(ResourceType type, int cur, int dir, int stackSize, int min, int max) {
        boolean shift = Screen.hasShiftDown(), ctrl = Screen.hasControlDown();
        if (type.isBulk()) return bulkStep(cur, dir, shift, ctrl, min, max);
        int next = ctrl ? snapToStack(cur, dir, stackSize) : shift ? shiftStep(cur, dir, stackSize) : cur + dir;
        return Mth.clamp(next, min, max);
    }

    /** Moves {@code cur} to the next full-stack multiple of {@code ss} in direction {@code dir}. */
    public static int snapToStack(int cur, int dir, int ss) {
        return dir > 0 ? (cur / ss + 1) * ss : (cur - 1) / ss * ss;
    }

    /** {@code cur ± 10}, but snapped to the stack boundary it would cross when {@code cur} isn't already on one. */
    public static int shiftStep(int cur, int dir, int ss) {
        int next = cur + dir * 10;
        if (cur % ss != 0) {
            int boundary = dir > 0 ? (cur / ss + 1) * ss : (cur / ss) * ss;
            if (dir > 0 ? next > boundary : next < boundary) next = boundary;
        }
        return next;
    }

    /** Bulk (mB / GU): ±1000, shift ±10, ctrl ±1; a plain step from an off-boundary value lands on the boundary. */
    public static int bulkStep(int cur, int dir, boolean shift, boolean ctrl, int min, int max) {
        int next = cur + dir * (ctrl ? 1 : shift ? 10 : 1000);
        if (!shift && !ctrl && cur % 1000 != 0) {
            int boundary = dir > 0 ? (cur / 1000 + 1) * 1000 : (cur / 1000) * 1000;
            if (dir > 0 ? next > boundary : next < boundary) next = boundary;
        }
        return Mth.clamp(next, min, max);
    }

    /** Suffix for an item amount spanning more than one stack. */
    public static MutableComponent stackBreakdown(int count, int ss) {
        int stacks = count / ss, overflow = count % ss;
        return Component.literal(" | " + stacks + "▤" + (overflow > 0 ? " +" + overflow : ""))
                .withStyle(ChatFormatting.DARK_GRAY);
    }

    public static void drawCount(GuiGraphics gfx, Font font, ItemStack stack, int itemX, int itemY, int amount,
                                 ResourceType type, String compactPrefix) {
        if (!ClientConfig.compactRecipeCountFont()) {
            gfx.renderItemDecorations(font, stack, itemX, itemY, type.formatShort(amount));
            return;
        }
        String text = type.isBulk() ? type.formatShort(amount) : SpriteNumbersRender.abbreviate(amount);
        if (!compactPrefix.isEmpty()) text = compactPrefix + text.trim();
        gfx.pose().pushPose();
        gfx.pose().translate(0, 0, 200);
        SpriteNumbersRender.drawCount(gfx, text, itemX, itemY);
        gfx.pose().popPose();
    }
}
