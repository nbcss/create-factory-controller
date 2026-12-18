package io.github.nbcss.createfactorycontroller.content.gui.screen.controller.states;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.nbcss.createfactorycontroller.ClientConfig;
import io.github.nbcss.createfactorycontroller.content.component.SearchQuery;
import io.github.nbcss.createfactorycontroller.content.component.VirtualComponentPosition;
import io.github.nbcss.createfactorycontroller.content.component.gauge.VirtualGaugeBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.requester.RedstoneRequesterBehaviour;
import io.github.nbcss.createfactorycontroller.content.gui.widget.ControllerScreenElement;
import io.github.nbcss.createfactorycontroller.content.gui.widget.VirtualComponentWidget;
import io.github.nbcss.createfactorycontroller.content.helper.Rect2i;
import io.github.nbcss.createfactorycontroller.content.render.TiledSpriteRenderer;
import net.minecraft.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2d;
import org.lwjgl.glfw.GLFW;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Board search: the search bar, the cached match set, and the veil that darkens every visible cell except matches.
 */
public final class SearchState implements ControllerScreenElement {
    private static final ResourceLocation FRAME = sprite("frame");
    private static final ResourceLocation ICON = sprite("search_icon");
    private static final ResourceLocation COUNTER = sprite("result_count");
    private static final ResourceLocation BUTTON = sprite("button_base");
    private static final ResourceLocation BUTTON_HOVERED = sprite("button_base_hovered");
    private static final ResourceLocation BUTTON_PRESSED = sprite("button_base_pressed");
    /** Glyphs right to left from the bar's right end, normal then hovered: clear, next, previous. */
    private static final ResourceLocation[][] GLYPHS = {
            {sprite("button_clear"), sprite("button_clear_hovered")},
            {sprite("button_next"), sprite("button_next_hovered")},
            {sprite("button_prev"), sprite("button_prev_hovered")}};
    private static final int CLEAR = 0, NEXT = 1, PREVIOUS = 2;
    private static final int IDLE_W = 21, BAR_W = 120, FRAME_H = 22, FACE_H = 20;
    private static final int ICON_SIZE = 16, GLYPH_SIZE = 5;
    private static final int BUTTON_W = 16, BUTTON_H = 15, BUTTON_GAP = 0, COUNTER_GAP = 1;
    private static final float EXPAND_MS = 120f;
    private static final int COUNTER_COLOR = 0xFF4C3E30;
    private static final int OUTLINE_COLOR = 0xFF90ADCD;
    /** Tooltip key suffixes, indexed like {@link #GLYPHS}. */
    private static final String[] BUTTON_TOOLTIPS = {"clear", "next", "previous"};
    /** Syntax help rows: the literal syntax, then its description key's suffix. */
    private static final String[][] HELP = {
            {"text", "plain"},
            {"@mod", "mod"},
            {"#tag", "tag"},
            {"&id", "id"},
            {"-term", "exclude"},
            {"a | b", "or"},
            {"\"two words\"", "quote"},
            {"!component:name", "component"},
            {"!#address", "address"},
            {"!unsatisfied", "unsatisfied"},
            {"!promised", "promised"}};
    private static final Style ERROR_STYLE = Style.EMPTY.withColor(0xFF5555);
    private static final int VEIL_Z = 400;
    private static final int MASK_Z = 500;
    /** Writes depth only; stamps matched cells so the veil fails the depth test over them. */
    private static final RenderType MASK = RenderType.create("createfactorycontroller_search_mask",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, RenderType.TRANSIENT_BUFFER_SIZE,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getPositionColorShader))
                    .setWriteMaskState(new RenderStateShard.WriteMaskStateShard(false, true))
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .createCompositeState(false));

    private static final Comparator<VirtualComponentPosition> READING_ORDER =
            Comparator.comparingInt(VirtualComponentPosition::y).thenComparingInt(VirtualComponentPosition::x);
    /** Above this many changed cells, one full pass beats re-testing them one by one. */
    private static final int INCREMENTAL_LIMIT = 32;
    /** Least time between full passes for a state-reading term ({@code !unsatisfied}, {@code !promised}). */
    private static final long STATE_REFRESH_MS = 1000;

    private final Supplier<Collection<VirtualComponentWidget>> components;
    private final Function<VirtualComponentPosition, VirtualComponentWidget> widgetAt;
    private final Consumer<VirtualComponentPosition> centreOn;
    /** Makes the box the screen's focused child. */
    private final Consumer<EditBox> focus;
    /** The view centre, in cells. */
    private final Supplier<Vector2d> viewCentre;
    @Nullable private EditBox box;
    /** The frame's right edge (shadow included) and top; it grows leftwards from there. */
    private int barRight, barY;
    /** 0 = idle icon, 1 = fully expanded; eased into the frame width. */
    private float progress;
    private long lastFrameMs;
    /** The counter plate's left edge, as last drawn (its width follows the text). */
    private int counterX;
    /** Matches for {@link #matchesNeedle}, in reading order (row, then column). */
    private final List<VirtualComponentPosition> order = new ArrayList<>();
    private final Set<VirtualComponentPosition> matches = new HashSet<>();
    @Nullable private String matchesNeedle;
    /** {@link #matchesNeedle} parsed; see {@link #parsed()}. */
    @Nullable private SearchQuery query;
    private final SearchSuggestions suggestions = new SearchSuggestions(this::boardAddresses);
    /** A full pass is due (term changed). */
    private boolean stale;
    /** Cells whose component appeared, vanished or was replaced since the last pass. */
    private final Set<VirtualComponentPosition> changed = new HashSet<>();
    /** A sync arrived since the last full pass, possibly changing runtime state in place. */
    private boolean stateDirty;
    private long lastFullPassMs;
    /** 1-based index into {@link #order} of the last centred match; 0 = none (reset on blur and term change). */
    private int cursor;

    public SearchState(Supplier<Collection<VirtualComponentWidget>> components,
                       Function<VirtualComponentPosition, VirtualComponentWidget> widgetAt,
                       Consumer<VirtualComponentPosition> centreOn, Consumer<EditBox> focus,
                       Supplier<Vector2d> viewCentre) {
        this.components = components;
        this.widgetAt = widgetAt;
        this.centreOn = centreOn;
        this.focus = focus;
        this.viewCentre = viewCentre;
    }

    private static ResourceLocation sprite(String name) {
        return ResourceLocation.fromNamespaceAndPath("createfactorycontroller", "factory_controller/search_bar/" + name);
    }

    /** Places the bar's right edge at {@code rightX} and its top at {@code topY}; returns the box to register.
     *  The box is kept across layouts, so the term and focus survive a resize. */
    public EditBox layout(Font font, int rightX, int topY) {
        barRight = rightX;
        barY = topY;
        if (box == null) {
            Component hint = Component.translatable("createfactorycontroller.gui.search");
            box = new EditBox(font, 0, 0, BAR_W - ICON_SIZE - 7, font.lineHeight, hint);
            box.setBordered(false);
            box.setMaxLength(128);
            box.setHint(hint.copy().withStyle(ChatFormatting.GRAY));
            box.setFormatter(this::format);
        }
        // At its expanded place even while collapsed (only revealed by the frame), so it never sits over other widgets.
        box.setPosition(barRight - BAR_W + ICON_SIZE + 3, barY + (FACE_H - font.lineHeight) / 2 + 1);
        return box;
    }

    /** Shows or hides the bar (a terminal without signal has no board to search). */
    public void setAvailable(boolean available) {
        if (box == null) return;
        box.visible = box.active = available;
        if (!available) box.setFocused(false);
    }

    public boolean isFocused() {
        return box != null && box.isFocused();
    }

    @Override
    /** Everything drawn: the frame with its shadow, the result row from the counter on (gaps included), and the
     *  open dropdown. */
    public boolean isMouseOver(double x, double y) {
        if (box == null || !box.visible) return false;
        boolean frame = x >= frameX() && x < barRight && y >= barY && y < barY + FRAME_H;
        boolean row = y >= buttonY() && y < buttonY() + BUTTON_H && x >= counterX && x < barRight && matches() != null;
        return frame || row || isOverSuggestions(x, y);
    }

    /** The open dropdown is drawn over everything, so nothing under it may react to the cursor. */
    public boolean isOverSuggestions(double x, double y) {
        return isFocused() && suggestions.isMouseOver(x, y);
    }

    private int frameWidth() {
        float t = 1 - progress;
        return Math.round(IDLE_W + (BAR_W - IDLE_W) * (1 - t * t * t));
    }

    private int frameX() {
        return barRight - frameWidth();
    }

    /** Over the frame's face at its current width. */
    private boolean isOverBar(double x, double y) {
        return box != null && box.visible && x >= frameX() && x < barRight - 1 && y >= barY && y < barY + FACE_H;
    }

    /** Over the magnifier while expanded, where it shows the syntax help. */
    private boolean isOverHelpIcon(double x, double y) {
        int iconX = frameX() + 2, iconY = barY + 2;
        return progress == 1 && isOverBar(x, y) && x >= iconX && x < iconX + ICON_SIZE && y >= iconY && y < iconY + ICON_SIZE;
    }

    @Override
    public List<FormattedCharSequence> tooltipAt(double x, double y) {
        int button = buttonAt(x, y);
        if (button >= 0) return List.of(Component.translatable("createfactorycontroller.gui.search."
                + BUTTON_TOOLTIPS[button]).getVisualOrderText());
        if (!isOverHelpIcon(x, y)) return List.of();
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(Component.translatable("createfactorycontroller.gui.search.help").getVisualOrderText());
        for (String[] entry : HELP)
            lines.add(Component.literal(entry[0]).withStyle(ChatFormatting.GRAY).append(" ")
                    .append(Component.translatable("createfactorycontroller.gui.search.help." + entry[1])
                            .withStyle(ChatFormatting.DARK_GRAY)).getVisualOrderText());
        return lines;
    }

    /** Whether the bar, when expanded, would reach {@code rightX} (plus a gap) and is not idle: the board's
     *  capacity / zoom labels then hide. */
    public boolean coversLabels(int rightX) {
        return box != null && box.visible && progress > 0 && barRight - BAR_W < rightX + 4;
    }

    private int buttonX(int button) {
        return barRight - (button + 1) * BUTTON_W - button * BUTTON_GAP;
    }

    private int buttonY() {
        return barY + FRAME_H;
    }

    /** The button under the cursor, or -1; the buttons only exist while a term is entered. */
    private int buttonAt(double x, double y) {
        if (y < buttonY() || y >= buttonY() + BUTTON_H || matches() == null) return -1;
        if (isOverSuggestions(x, y)) return -1;
        for (int button = 0; button < GLYPHS.length; button++)
            if (x >= buttonX(button) && x < buttonX(button) + BUTTON_W) return button;
        return -1;
    }

    /** Clicking the bar focuses it (right-click also clears it). Next/previous focus the bar too (so the counter keeps
     *  its place) and step through the matches. Clear empties and blurs it. Any other click blurs it. Returns whether the click was consumed. */
    @Override
    public boolean clickAt(double x, double y, int button) {
        if (box == null || !box.visible) return false;
        if (isFocused() && suggestions.mouseClicked(box, x, y)) return true;
        int pressed = buttonAt(x, y);
        if (pressed == CLEAR) {
            box.setValue("");
            box.setFocused(false);
            return true;
        }
        if (pressed >= 0 || isOverBar(x, y)) {
            focus.accept(box);
            if (pressed >= 0) step(pressed == PREVIOUS);   // cursor is 0 while unfocused: jumps to the nearest
            else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) box.setValue("");
            else box.mouseClicked(x, y, button);   // places the cursor
            return true;
        }
        box.setFocused(false);
        return false;
    }

    /** Centres the match nearest the view centre and points the cursor at it; no-op without matches. */
    private void centreNearest() {
        if (matches() == null || order.isEmpty()) return;
        Vector2d centre = viewCentre.get();
        cursor = nearest(centre.x, centre.y) + 1;
        centreOn.accept(order.get(cursor - 1));
    }

    /** Index of the match whose cell centre is nearest the cell-space point; {@code order} must be non-empty. */
    private int nearest(double x, double y) {
        int nearest = 0;
        double nearestDist = Double.MAX_VALUE;
        for (int i = 0; i < order.size(); i++) {
            double dx = order.get(i).x() + 0.5 - x, dy = order.get(i).y() + 0.5 - y;
            double dist = dx * dx + dy * dy;
            if (dist < nearestDist) {
                nearestDist = dist;
                nearest = i;
            }
        }
        return nearest;
    }

    public void setQuery(String term) {
        if (!term.isEmpty()) focusAll();
        box.setValue(term);
        if (term.isEmpty()) box.setFocused(false);
    }

    /** Centres the next (or previous) match, wrapping, or the nearest one before any step; no-op without matches. */
    public void step(boolean backward) {
        if (matches() == null || order.isEmpty()) return;
        if (cursor == 0) {
            centreNearest();
            return;
        }
        int size = order.size();
        cursor = backward ? (cursor <= 1 ? size : cursor - 1) : cursor % size + 1;
        centreOn.accept(order.get(cursor - 1));
    }

    /** Enter centres the next match (Shift: previous), or blurs when the term is empty; Esc clears and blurs.
     *  Swallows all keys while focused. */
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!isFocused()) return false;
        if (suggestions.keyPressed(box, keyCode)) return true;
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            if (matches() == null) box.setFocused(false);
            else step((modifiers & GLFW.GLFW_MOD_SHIFT) != 0);
        } else if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            box.setValue("");
            box.setFocused(false);
        } else {
            box.keyPressed(keyCode, scanCode, modifiers);
        }
        return true;
    }

    /** Ctrl+F, run ahead of the recipe viewer's key handler: focuses the bar with its text selected. When already
     *  focused, blurs it and passes the key on, so the viewer's Ctrl+F focuses its search; with no taker,
     *  {@link #shortcutPressed} re-focuses. Returns whether the key was consumed. */
    public boolean focusShortcut(int keyCode) {
        if (keyCode != GLFW.GLFW_KEY_F || !Screen.hasControlDown() || box == null || !box.visible) return false;
        if (box.isFocused()) {
            box.setFocused(false);
            return false;
        }
        focusAll();
        return true;
    }

    /** Shortcuts while the bar is unfocused: Esc clears a non-empty term (instead of closing the screen); Ctrl+F
     *  focuses the bar with its whole text selected. */
    public boolean shortcutPressed(int keyCode) {
        if (box == null || !box.visible || box.isFocused()) return false;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && !box.getValue().isEmpty()) {
            box.setValue("");
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_F && Screen.hasControlDown()) {
            focusAll();
            return true;
        }
        return false;
    }

    private void focusAll() {
        focus.accept(box);
        box.moveCursorToEnd(false);
        box.setHighlightPos(0);
    }

    /** A board sync: {@code cells} lost, gained or replaced their component; the rest may have changed runtime state
     *  in place. Only those cells are re-tested on next use; state-reading terms re-run fully, at most once a second. */
    public void componentsChanged(Set<VirtualComponentPosition> cells) {
        stateDirty = true;
        if (query != null && !query.isEmpty()) changed.addAll(cells);   // else the next term's full pass covers them
    }

    /** Positions matching the current term, or null when not searching. */
    @Nullable
    public Set<VirtualComponentPosition> matches() {
        if (box == null || !box.visible) return null;
        if (!box.isFocused()) cursor = 0;
        if (parsed().isEmpty()) return null;
        long now = Util.getMillis();
        boolean full = stale || changed.size() > INCREMENTAL_LIMIT
                || stateDirty && query.usesState() && now - lastFullPassMs >= STATE_REFRESH_MS;
        if (!full && changed.isEmpty()) return matches;
        VirtualComponentPosition current = cursor > 0 && cursor <= order.size() ? order.get(cursor - 1) : null;
        if (full) {
            order.clear();
            for (VirtualComponentWidget widget : components.get())
                if (query.matches(widget.behaviour())) order.add(widget.position());
            order.sort(READING_ORDER);
            matches.clear();
            matches.addAll(order);
            stale = stateDirty = false;
            lastFullPassMs = now;
        } else {
            for (VirtualComponentPosition cell : changed) {
                VirtualComponentWidget widget = widgetAt.apply(cell);
                boolean match = widget != null && query.matches(widget.behaviour());
                if (match == matches.contains(cell)) continue;
                int index = Collections.binarySearch(order, cell, READING_ORDER);
                if (match) {
                    order.add(-index - 1, cell);
                    matches.add(cell);
                } else {
                    order.remove(index);
                    matches.remove(cell);
                }
            }
        }
        changed.clear();
        // Stay on the stepped-to component (results can shift, e.g. !unsatisfied); if it dropped out, the nearest.
        cursor = current == null || order.isEmpty() ? 0 : nearest(current.x() + 0.5, current.y() + 0.5) + 1;
        return matches;
    }

    /** The bar's text parsed, re-parsed when it changed (which resets the cursor and marks the matches stale). */
    private SearchQuery parsed() {
        String needle = box.getValue();
        if (query == null || !needle.equals(matchesNeedle)) {
            query = SearchQuery.parse(needle);
            matchesNeedle = needle;
            stale = true;
            cursor = 0;
        }
        return query;
    }

    /** The box's text formatter: invalid tokens in red. {@code offset} is the index of {@code visible}'s first char. */
    private FormattedCharSequence format(String visible, int offset) {
        BitSet errors = parsed().errors();
        if (errors.isEmpty()) return FormattedCharSequence.forward(visible, Style.EMPTY);
        List<FormattedCharSequence> runs = new ArrayList<>();
        for (int i = 0; i < visible.length(); ) {
            boolean error = errors.get(offset + i);
            int next = error ? errors.nextClearBit(offset + i) : errors.nextSetBit(offset + i);
            int end = next < 0 ? visible.length() : Math.min(next - offset, visible.length());
            runs.add(FormattedCharSequence.forward(visible.substring(i, end), error ? ERROR_STYLE : Style.EMPTY));
            i = end;
        }
        return FormattedCharSequence.composite(runs);
    }

    /** Addresses set on the board's gauges and requesters, for the {@code !#} suggestions. */
    private Set<String> boardAddresses() {
        Set<String> addresses = new LinkedHashSet<>();
        for (VirtualComponentWidget widget : components.get()) {
            if (widget.behaviour() instanceof VirtualGaugeBehaviour gauge) addresses.add(gauge.recipeAddress);
            else if (widget.behaviour() instanceof RedstoneRequesterBehaviour requester)
                addresses.add(requester.getAddress());
        }
        return addresses;
    }

    @Override
    public boolean scrollAt(double x, double y, double delta) {
        return isFocused() && suggestions.mouseScrolled(x, y, delta);
    }

    /** Darkens {@code visibleArea} except matched cells (stamped into the depth buffer above the veil, so the single
     *  veil quad fails the depth test over them), then outlines the stepped-to match. Runs inside the canvas pose. */
    public void renderVeil(GuiGraphics graphics, Rect2i visibleArea, Collection<VirtualComponentWidget> visible,
                           Set<VirtualComponentPosition> matches, int cellSize) {
        for (VirtualComponentWidget component : visible) {
            VirtualComponentPosition cell = component.position();
            if (!matches.contains(cell)) continue;
            int x = cell.x() * cellSize, y = cell.y() * cellSize;
            // Opaque colour: position_color discards alpha 0, which would skip the depth write too.
            graphics.fill(MASK, x, y, x + cellSize, y + cellSize, MASK_Z, 0xFF000000);
        }
        graphics.flush();
        graphics.fill(visibleArea.minX(), visibleArea.minY(), visibleArea.maxX(), visibleArea.maxY(), VEIL_Z,
                ClientConfig.searchVeilOpacity() << 24);
        graphics.flush();
        RenderSystem.clear(256, Minecraft.ON_OSX);   // drop the mask so later canvas marks draw over matches

        switch (ClientConfig.searchHighlightMode()) {
            case FOCUS_ONLY -> {
                if (cursor > 0) outline(graphics, order.get(cursor - 1), cellSize, OUTLINE_COLOR);
            }
            case ALL -> {
                for (VirtualComponentWidget component : visible)
                    if (matches.contains(component.position())) outline(graphics, component.position(), cellSize, OUTLINE_COLOR);
            }
            case NONE -> {}
        }
        graphics.flush();
    }

    private static void outline(GuiGraphics graphics, VirtualComponentPosition cell, int cellSize, int color) {
        int x0 = cell.x() * cellSize, y0 = cell.y() * cellSize;
        int x1 = x0 + cellSize, y1 = y0 + cellSize;
        graphics.fill(x0, y0, x1, y0 + 1, color);
        graphics.fill(x0, y1 - 1, x1, y1, color);
        graphics.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
        graphics.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
    }

    /** The frame (expanded while hovered, focused or holding text), plus a {@code current/total} counter and the
     *  previous / next / clear buttons under its right end while a term is entered. */
    public void renderBar(GuiGraphics graphics, Font font, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        long elapsed = Math.min(now - lastFrameMs, 100);
        lastFrameMs = now;
        if (box == null || !box.visible) return;
        boolean expand = isOverBar(mouseX, mouseY) || box.isFocused() || !box.getValue().isEmpty();
        progress = !ClientConfig.enableSmoothAnimation() ? (expand ? 1 : 0)
                : Mth.clamp(progress + (expand ? elapsed : -elapsed) / EXPAND_MS, 0, 1);
        box.active = progress > 0;   // idle: the hidden box must not take clicks through the screen's children
        int frameX = frameX(), width = frameWidth();
        RenderSystem.enableBlend();   // neither renderer enables it; the sprites' shadows are translucent
        TiledSpriteRenderer.create(FRAME).render(graphics, frameX, barY, width, FRAME_H);
        graphics.blitSprite(ICON, frameX + 2, barY + 2, ICON_SIZE, ICON_SIZE);
        if (progress > 0) {
            graphics.enableScissor(frameX + ICON_SIZE + 2, barY + 2, barRight - 3, barY + FACE_H - 2);
            box.render(graphics, mouseX, mouseY, partialTick);
            graphics.disableScissor();
        }
        if (matches() != null) {
            RenderSystem.enableBlend();   // the box's text flush (render type clear state) turned it off again
            int y = buttonY(), hovered = buttonAt(mouseX, mouseY);
            boolean pressed = hovered >= 0 && GLFW.glfwGetMouseButton(
                    Minecraft.getInstance().getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
            for (int button = 0; button < GLYPHS.length; button++) {
                int x = buttonX(button), on = button == hovered ? 1 : 0;
                boolean down = pressed && on == 1;
                TiledSpriteRenderer.create(down ? BUTTON_PRESSED : on == 1 ? BUTTON_HOVERED : BUTTON)
                        .render(graphics, x, y, BUTTON_W, BUTTON_H);
                graphics.blitSprite(GLYPHS[button][on], x + 5, y + 4, GLYPH_SIZE, GLYPH_SIZE);
            }
            String counter = cursor + "/" + order.size();
            int textW = font.width(counter), counterW = textW + 8, x = counterX = buttonX(PREVIOUS) - COUNTER_GAP - counterW;
            TiledSpriteRenderer.create(COUNTER).render(graphics, x, y, counterW, BUTTON_H);
            graphics.drawString(font, counter, x + 4, y + 3, COUNTER_COLOR, false);
        }
        RenderSystem.disableBlend();
    }

    /** The suggestion dropdown, left-aligned with the expanded bar. Call after the screen's last depth clear (like
     *  tooltips), so its depth keeps JEI's later-drawn items from covering it. */
    public void renderSuggestions(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        if (box == null || !box.visible || !box.isFocused()) {
            suggestions.reset();
            return;
        }
        suggestions.render(graphics, font, box, barRight - BAR_W, barY + FACE_H, mouseX, mouseY);
    }
}
