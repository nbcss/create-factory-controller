package io.github.nbcss.createfactorycontroller.content.gui.screen.controller.states;

import com.simibubi.create.content.logistics.AddressEditBoxHelper;
import io.github.nbcss.createfactorycontroller.content.component.ComponentRegistry;
import io.github.nbcss.createfactorycontroller.content.component.SearchQuery;
import io.github.nbcss.createfactorycontroller.mixin.DestinationSuggestionsAccessor;
import net.createmod.catnip.data.IntAttached;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Dropdown under the search bar completing the {@code !} term at the cursor
 */
final class SearchSuggestions {
    private static final int ROW_H = 10;
    private static final int MAX_ROWS = 6;
    private static final int BG_COLOR = 0xE0000000;
    private static final int ROW_HOVER_COLOR = 0x30FFFFFF;
    private static final int TEXT_COLOR = 0xFFAAAAAA;
    private static final int SELECTED_COLOR = 0xFFFFFF00;

    private final Supplier<Set<String>> boardAddresses;
    private final List<String> options = new ArrayList<>();
    /** Addresses offered on {@code !#}, gathered on first use per focus. */
    @Nullable private List<String> addresses;
    /** Value + cursor the options were built for, and the one Esc dismissed. */
    @Nullable private String builtFor, dismissedFor;
    private int tokenStart, tokenEnd;
    /** Option chosen with Up/Down, or -1. */
    private int selected = -1;
    private int scroll;
    private int x, y, width;

    SearchSuggestions(Supplier<Set<String>> boardAddresses) {
        this.boardAddresses = boardAddresses;
    }

    /** Drops the options and the gathered addresses (the bar lost focus). */
    void reset() {
        options.clear();
        addresses = null;
        builtFor = dismissedFor = null;
    }

    private void update(EditBox box) {
        String key = box.getCursorPosition() + ":" + box.getValue();
        if (key.equals(builtFor)) return;
        builtFor = key;
        options.clear();
        selected = -1;
        scroll = 0;
        if (key.equals(dismissedFor)) return;
        String value = box.getValue();
        int[] token = SearchQuery.tokenAt(value, box.getCursorPosition());
        if (token == null) return;
        tokenStart = token[0];
        tokenEnd = token[1];
        String typed = value.substring(tokenStart, box.getCursorPosition()).toLowerCase(Locale.ROOT);
        String sign = typed.startsWith("-") ? "-" : "", term = typed.substring(sign.length());
        if (!term.startsWith("!")) return;
        String current = value.substring(tokenStart, tokenEnd).toLowerCase(Locale.ROOT);
        if (term.startsWith(SearchQuery.ADDRESS))
            offer(sign + SearchQuery.ADDRESS, addresses(), term.substring(SearchQuery.ADDRESS.length()), current);
        else if (term.startsWith(SearchQuery.COMPONENT))
            offer(sign + SearchQuery.COMPONENT, ComponentRegistry.types().stream()
                            .flatMap(type -> type.items().stream())
                            .map(BuiltInRegistries.ITEM::get).filter(item -> item != Items.AIR)
                            .map(item -> new ItemStack(item).getHoverName().getString()).distinct().toList(),
                    term.substring(SearchQuery.COMPONENT.length()), current);
        else
            for (String special : SearchQuery.SPECIALS) {
                String option = sign + special;
                if (option.startsWith(typed) && !option.equals(current)) options.add(option);
            }
    }

    /** Adds {@code prefix + value} (quoted when it holds a space) for each value containing the typed part. */
    private void offer(String prefix, List<String> values, String typedPart, String current) {
        String part = typedPart.replace("\"", "");
        for (String value : values) {
            String option = prefix + (value.contains(" ") ? "\"" + value + "\"" : value);
            if (value.toLowerCase(Locale.ROOT).contains(part) && !option.toLowerCase(Locale.ROOT).equals(current))
                options.add(option);
        }
    }

    private List<String> addresses() {
        if (addresses == null) {
            Set<String> found = new LinkedHashSet<>(boardAddresses.get());
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen != null) {
                // A throwaway box: Create's suggestion widget takes over its box's text formatter.
                EditBox scratch = new EditBox(mc.font, 0, 0, 0, 0, Component.empty());
                List<IntAttached<String>> clipboard = ((DestinationSuggestionsAccessor)
                        AddressEditBoxHelper.createSuggestions(mc.screen, scratch, false, null)).cfc$getViableStations();
                clipboard.stream().sorted(Comparator.comparingInt(IntAttached::getFirst))
                        .forEach(entry -> found.add(entry.getValue()));
            }
            found.removeIf(String::isBlank);
            addresses = new ArrayList<>(found);
        }
        return addresses;
    }

    private boolean isOpen() {
        return !options.isEmpty();
    }

    private int rows() {
        return Math.min(options.size(), MAX_ROWS);
    }

    boolean isMouseOver(double mouseX, double mouseY) {
        return isOpen() && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + rows() * ROW_H;
    }

    private int rowAt(double mouseX, double mouseY) {
        return isMouseOver(mouseX, mouseY) ? scroll + (int) ((mouseY - y) / ROW_H) : -1;
    }

    void render(GuiGraphics graphics, Font font, EditBox box, int left, int top, int mouseX, int mouseY) {
        update(box);
        if (!isOpen()) return;
        width = options.stream().mapToInt(font::width).max().orElse(0) + 4;
        x = left + 2;
        y = top;
        int hovered = rowAt(mouseX, mouseY);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        graphics.fill(x, y, x + width, y + rows() * ROW_H, BG_COLOR);
        for (int row = 0; row < rows(); row++) {
            int index = scroll + row, rowY = y + row * ROW_H;
            if (index == hovered) graphics.fill(x, rowY, x + width, rowY + ROW_H, ROW_HOVER_COLOR);
            graphics.drawString(font, options.get(index), x + 2, rowY + 1,
                    index == selected ? SELECTED_COLOR : TEXT_COLOR, false);
        }
        graphics.pose().popPose();
    }

    /** Returns whether the key was used. */
    boolean keyPressed(EditBox box, int keyCode) {
        update(box);
        if (!isOpen()) return false;
        switch (keyCode) {
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN -> {
                int size = options.size();
                selected = keyCode == GLFW.GLFW_KEY_DOWN ? (selected + 1) % size : (selected <= 0 ? size : selected) - 1;
                scroll = Math.clamp(scroll, selected - MAX_ROWS + 1, selected);
            }
            case GLFW.GLFW_KEY_TAB -> accept(box, Math.max(selected, 0));
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (selected < 0) return false;
                accept(box, selected);
            }
            case GLFW.GLFW_KEY_ESCAPE -> {
                dismissedFor = builtFor;
                options.clear();
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    boolean mouseClicked(EditBox box, double mouseX, double mouseY) {
        int row = rowAt(mouseX, mouseY);
        if (row < 0) return false;
        accept(box, row);
        return true;
    }

    boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!isMouseOver(mouseX, mouseY)) return false;
        scroll = Math.clamp(scroll - (int) Math.signum(delta), 0, Math.max(0, options.size() - MAX_ROWS));
        return true;
    }

    private void accept(EditBox box, int index) {
        String option = options.get(index), value = box.getValue(), rest = value.substring(tokenEnd);
        // A finished term gets a space after it; a bare prefix (!component:, !#) stays open for its value.
        if (!option.endsWith(SearchQuery.COMPONENT) && !option.endsWith(SearchQuery.ADDRESS)) {
            if (rest.isEmpty() || !Character.isWhitespace(rest.charAt(0))) rest = " " + rest;
            option += " ";
            rest = rest.substring(1);
        }
        box.setValue(value.substring(0, tokenStart) + option + rest);
        box.setCursorPosition(tokenStart + option.length());
        box.setHighlightPos(box.getCursorPosition());
    }
}
