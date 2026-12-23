package io.github.nbcss.createfactorycontroller.content.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class TinyButtonHelper {

    private static final ResourceLocation BASE_SPRITE_PREFIX = ResourceLocation.fromNamespaceAndPath(
            CreateFactoryController.MODID, "tiny_button/base_");

    public static ResourceLocation getBaseSprite(String colorPaletteName) {
        return BASE_SPRITE_PREFIX.withSuffix(colorPaletteName);
    }

    private static final ResourceLocation COLOR_PALETTE_DIR = ResourceLocation.fromNamespaceAndPath(
            CreateFactoryController.MODID, "textures/tiny_button/palettes");

    /**
     * Color palettes loaded from textures by {@link reloadClientResources}.
     */
    private static Map<String, ColorPalette> COLOR_PALETTES = Map.of();

    public record ColorPalette(int highlightColor, int fgColor, int fgHoverColor) {
        private static int toArgb(int abgr) {
            return abgr & 0xFF000000 | abgr << 16 & 0xFF0000 | abgr & 0xFF00 | abgr >> 16 & 0xFF;
        }
        ColorPalette(NativeImage image) {
            this(
                    toArgb(image.getPixelRGBA(0, 0)),
                    toArgb(image.getPixelRGBA(3, 0)),
                    toArgb(image.getPixelRGBA(4, 0)));
        }
        public static final ColorPalette DEFAULT = new ColorPalette(0xFFFFFFFF, 0xFF000000, 0xFFFFFFFF);
    }

    public static ColorPalette getColorPalette(String colorPaletteName) {
        return COLOR_PALETTES.getOrDefault(colorPaletteName, ColorPalette.DEFAULT);
    }

    /** Whether palette {@code name} has both its colours and its permuted base sprite. */
    public static boolean hasPalette(String name) {
        return COLOR_PALETTES.containsKey(name) && !MissingTextureAtlasSprite.getLocation().equals(
                Minecraft.getInstance().getGuiSprites().getSprite(getBaseSprite(name)).contents().name());
    }

    /**
     * Load color palettes from {@code createfactorycontroller:tiny_button/palettes/{name}.png}.
     * Registered in {@link RegisterClientReloadListenersEvent}.
     */
    public static CompletableFuture<Void> reloadClientResources(
            PreparableReloadListener.PreparationBarrier preparationBarrier,
            ResourceManager resourceManager,
            ProfilerFiller preparationsProfiler,
            ProfilerFiller reloadProfiler,
            Executor backgroundExecutor,
            Executor gameExecutor) {
        return CompletableFuture.supplyAsync(() ->
                        resourceManager.listResources(COLOR_PALETTE_DIR.getPath(), id ->
                                        id.getNamespace().equals(COLOR_PALETTE_DIR.getNamespace()) && id.getPath().endsWith(".png"))
                                .entrySet().stream()
                                .flatMap(resource -> {
                                    String path = resource.getKey().getPath();
                                    String name = path.substring(COLOR_PALETTE_DIR.getPath().length() + 1, path.length() - 4);
                                    if (name.equals("key")) return Stream.empty();
                                    ColorPalette content;
                                    try (InputStream inputStream = resource.getValue().open()) {
                                        try (var image = NativeImage.read(inputStream)) {
                                            content = new ColorPalette(image);
                                        }
                                    } catch (IOException ex) {
                                        LogUtils.getLogger().warn("Failed to read {}", resource.getKey(), ex);
                                        return Stream.empty();
                                    }
                                    return Stream.of(Map.entry(name, content));
                                }).collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)), backgroundExecutor)
                .thenCompose(preparationBarrier::wait)
                .thenAcceptAsync(data -> COLOR_PALETTES = data, gameExecutor);
    }

    private TinyButtonHelper() {}
}
