package io.github.nbcss.createfactorycontroller.content.gui.widget;

import com.ibm.icu.util.LocaleMatcher;
import com.ibm.icu.util.ULocale;
import com.mojang.logging.LogUtils;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.render.TinyButtonHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A general help button appearing in the top-right corner of a window.
 * Opens a URL in browser to a documentation page.
 */
public class HelpButton extends GraphicButton {

    public static final int WIDTH = 9;
    public static final int HEIGHT = 9;

    /**
     * Suggested tooltip width.
     */
    public static final int TOOLTIP_WIDTH = 200;

    private static final ResourceLocation ICON_SPRITE = ResourceLocation.fromNamespaceAndPath(
            CreateFactoryController.MODID, "tiny_button/help");


    public HelpButton(int x, int y, String colorPaletteName, String docPath) {
        super(x, y, WIDTH, HEIGHT, () -> {
            Util.getPlatform().openUri(getDocUrl(docPath));
            return true;
        });
        enableClickSound(true);

        var colorPalette = TinyButtonHelper.getColorPalette(colorPaletteName);

        addGraphic(DISPLAY_NORMAL | DISPLAY_HOVER, TinyButtonHelper.getBaseSprite(colorPaletteName));
        addGraphic(DISPLAY_PRESS, TinyButtonHelper.getBaseSprite(colorPaletteName), WIDTH, HEIGHT, -WIDTH, -HEIGHT);
        addGraphic(DISPLAY_HOVER, 0x44FFFFFF, 1, 1, 7, 7);
        addGraphic(DISPLAY_NORMAL, ICON_SPRITE, colorPalette.fgColor(), 2, 2, 5, 5);
        addGraphic(DISPLAY_HOVER | DISPLAY_PRESS, ICON_SPRITE, colorPalette.fgHoverColor(), 2, 2, 5, 5);

        addTooltip(Component.translatable("createfactorycontroller.gui.help.open_wiki"));
        addTooltip(Component.literal(getDocUrl(docPath)).withStyle(ChatFormatting.BLUE));
    }

    @Override
    public GraphicButton addTooltip(@Nullable Component line) {
        tooltip.wrapped(line, TOOLTIP_WIDTH);
        return this;
    }

    @Override
    protected void renderWidget(@NotNull GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        super.renderWidget(gfx, mouseX, mouseY, partialTick);
        Minecraft mc = Minecraft.getInstance();
        if (isHovered() && mc.screen != null && !mc.mouseHandler.isLeftPressed())
            mc.screen.setTooltipForNextRenderPass(tooltip.build(), DefaultTooltipPositioner.INSTANCE, false);
    }

    /** Empty, as the button registers its own tooltip when drawn. */
    @Override
    public List<FormattedCharSequence> tooltipAt(double x, double y) {
        return List.of();
    }

    private static final String DOC_URL_BASE = "https://nbcss.github.io/create-factory-controller/manual/";
    private static final List<String> DOC_LANGUAGES =
            Optional.of("/assets/createfactorycontroller/help_button_doc_languages.txt").map(resourcePath -> {
                try (InputStream input = HelpButton.class.getResourceAsStream(resourcePath)) {
                    if (input == null) throw new FileNotFoundException();
                    return List.of(new String(input.readAllBytes(), StandardCharsets.UTF_8).strip().split("\\s*,\\s*"));
                } catch (IOException ex) {
                    LogUtils.getLogger().error("Failed to read {}", resourcePath, ex);
                    return null;
                }
            }).orElse(List.of("en"));

    private static final LocaleMatcher DOC_LOCALE_MATCHER = LocaleMatcher.builder()
            .setSupportedULocales(DOC_LANGUAGES.stream().map(ULocale::new).toList()).build();

    private static String getDocUrl(String path) {
        String gameLanguage = Minecraft.getInstance().getLanguageManager().getSelected();
        String docLanguage = DOC_LOCALE_MATCHER.getBestMatch(new ULocale(gameLanguage))
                .toLanguageTag().toLowerCase(Locale.ROOT);
        return DOC_URL_BASE + docLanguage + '/' + path;
    }
}
