package io.github.nbcss.createfactorycontroller.content.gui.screen;

import io.github.nbcss.createfactorycontroller.content.gui.widget.TooltipScrollList;
import io.github.nbcss.createfactorycontroller.content.gui.widget.InteractiveAreaWidget;
import io.github.nbcss.createfactorycontroller.content.helper.TooltipBuilder;

import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.nbcss.createfactorycontroller.ClientConfig;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Client-only overlay for picking the controller's board background texture.
 */
@OnlyIn(Dist.CLIENT)
@IPNIgnore
public class ControllerSettingScreen extends ControllerOverlayScreen {

    private static final ResourceLocation PANEL_TEX =
        ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "textures/gui/settings.png");
    private static final int PANEL_W = 205, PANEL_H = 88;

    /** The resource folder (under assets/<namespace>/) scanned for background textures. */
    private static final String BACKGROUND_DIR = "textures/gui/controller_background";

    // Selector box + preview slot geometry (panel-relative), derived from the settings.png recesses.
    private static final int PREVIEW_X = 22, PREVIEW_Y = 28;
    private static final int SELECTOR_X = 46, SELECTOR_Y = 29, SELECTOR_W = 138, SELECTOR_H = 16;

    /** Available background names (no path prefix / .png suffix); just the current selection until the async
     *  scan (see {@link #scanOptionsAsync}) lands the full sorted set. */
    private final List<String> options = new ArrayList<>();
    private int selected;
    /** The applied background's name, tracked independently of {@link #options} so a scan landing after the
     *  player has already scrolled/reset can still re-resolve the right index. */
    private String currentName;
    /** Set on {@link #removed()} so a scan that lands after the screen is gone doesn't touch state. */
    private boolean disposed = false;

    public ControllerSettingScreen(FactoryControllerScreen controller) {
        super(controller, Component.translatable("createfactorycontroller.gui.controller_settings"));
        currentName = ClientConfig.getControllerBackground();
        options.add(currentName);   // only known option until the scan resolves
        selected = 0;
        scanOptionsAsync();
    }

    /** Lists the .png files under {@link #BACKGROUND_DIR} in our namespace off the render thread. */
    private void scanOptionsAsync() {
        Util.backgroundExecutor().execute(() -> {
            List<String> found = Minecraft.getInstance().getResourceManager()
                    .listResources(BACKGROUND_DIR, loc ->
                            loc.getNamespace().equals(CreateFactoryController.MODID) &&
                                    loc.getPath().endsWith(".png"))
                    .keySet().stream()
                    .map(ResourceLocation::getPath)
                    .map(p -> p.substring(BACKGROUND_DIR.length() + 1, p.length() - ".png".length()))
                    .sorted()
                    .toList();
            Minecraft.getInstance().execute(() -> applyScannedOptions(found));
        });
    }

    private void applyScannedOptions(List<String> found) {
        if (disposed || found.isEmpty()) return;
        options.clear();
        options.addAll(found);
        selected = Math.max(0, options.indexOf(currentName));
    }

    @Override
    protected void init() {
        super.init();
        centerPanel(PANEL_W, PANEL_H);

        addIconButton(panelX + 158, panelY + 64, AllIcons.I_CONFIG_RESET, this::resetToDefault)
                .setToolTip(CreateLang.translate("gui.factory_panel.reset").component());
        addIconButton(panelX + 180, panelY + 64, AllIcons.I_CONFIRM, this::onClose)
                .setToolTip(CommonComponents.GUI_DONE);

        addRenderableWidget(new InteractiveAreaWidget(
                panelX + SELECTOR_X, panelY + SELECTOR_Y, SELECTOR_W, SELECTOR_H,
                () -> options.isEmpty() ? List.of() : selectorTooltip())
                .onScroll((scrollX, scrollY) -> {
                    scrollSelection(scrollY);
                    return true;
                }));
    }

    // ── Selection ─────────────────────────────────────────────────────────────

    private ResourceLocation textureOf(String name) {
        return ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID,
            BACKGROUND_DIR + "/" + name + ".png");
    }

    /** Applies the current index to the live config */
    private void applySelection() {
        if (selected >= 0 && selected < options.size()) {
            currentName = options.get(selected);
            ClientConfig.setControllerBackground(currentName);
        }
    }

    private void scrollSelection(double scrollY) {
        if (options.isEmpty()) return;
        int next = Mth.clamp(selected - (int) Math.signum(scrollY), 0, options.size() - 1);
        if (next == selected) return;
        selected = next;
        applySelection();
        ScreenSounds.scroll();
    }

    private void resetToDefault() {
        String def = ClientConfig.defaultControllerBackground();
        currentName = def;
        int idx = options.indexOf(def);
        if (idx >= 0) selected = idx;
        ClientConfig.setControllerBackground(def);
    }

    private List<FormattedCharSequence> selectorTooltip() {
        TooltipBuilder lines = TooltipBuilder.of(font)
                .line(Component.translatable("createfactorycontroller.gui.controller_settings")
                        .withColor(ScrollInput.HEADER_RGB.getRGB()));

        for (int i : TooltipScrollList.rows(options.size(), selected)) {
            if (i == TooltipScrollList.MARKER) {
                lines.line(Component.literal("> ...").withStyle(ChatFormatting.GRAY));
                continue;
            }
            lines.selector(Component.literal(options.get(i)), i == selected);
        }

        return lines.line(CreateLang.translate("gui.scrollInput.scrollToSelect")
                        .style(ChatFormatting.DARK_GRAY).style(ChatFormatting.ITALIC).component())
                .build();
    }

    // ── Render ─────────────────────────────────────────────────────────────────

    @Override
    protected void renderPanel(@NotNull GuiGraphics gfx, float partialTick, int mouseX, int mouseY) {
        gfx.blit(PANEL_TEX, panelX, panelY, 0, 0, PANEL_W, PANEL_H, PANEL_W, PANEL_H);

        // Preview of the current selection (textures are 16px; drawn 16×16 into the slot).
        if (!options.isEmpty())
            gfx.blit(textureOf(options.get(selected)), panelX + PREVIEW_X, panelY + PREVIEW_Y, 0, 0, 16, 16, 16, 16);

        gfx.enableScissor(panelX + SELECTOR_X, panelY + SELECTOR_Y,
                panelX + SELECTOR_X + SELECTOR_W - 4, panelY + SELECTOR_Y + SELECTOR_H);
        String name = options.isEmpty() ? "—" : options.get(selected);
        int textY = panelY + SELECTOR_Y + (SELECTOR_H - font.lineHeight) / 2 + 1;
        gfx.drawString(font, name, panelX + SELECTOR_X + 4, textY, 0xFFFFFF, true);
        gfx.disableScissor();
    }

    @Override
    protected void renderForeground(@NotNull GuiGraphics gfx, int mouseX, int mouseY, float partialTicks) {
        drawTitle(gfx, title, panelX + PANEL_W / 2, 0x3D3C48);
        super.renderForeground(gfx, mouseX, mouseY, partialTicks);
    }

    @Override
    public void removed() {
        ClientConfig.save();
        disposed = true;   // drop a scan that lands after this screen is gone
        super.removed();
    }
}
