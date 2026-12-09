package io.github.nbcss.createfactorycontroller.content.gui.screen;

import com.simibubi.create.content.logistics.box.PackageStyles;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.api.ResourceType;
import io.github.nbcss.createfactorycontroller.content.component.gauge.VirtualGaugeBehaviour;
import io.github.nbcss.createfactorycontroller.content.render.TinyButtonHelper;
import io.github.nbcss.createfactorycontroller.api.client.GaugeScreenStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;


/**
 * Per-gauge-type look of the gauge screens.
 */
@OnlyIn(Dist.CLIENT)
public record GaugeStyleData(TextureRegion setFilterBg, Recipe recipe, String helpPalette,
                             @Nullable String filterHint) {

    /** Region at ({@code u},{@code v}) of a {@code sheetW}×{@code sheetH} texture, drawn at the screen's panel size. */
    public record TextureRegion(ResourceLocation texture, int u, int v, int sheetW, int sheetH) {
        static TextureRegion of(AllGuiTextures t) {
            return new TextureRegion(t.location, t.getStartX(), t.getStartY(), 256, 256);
        }

        static TextureRegion of(@Nullable GaugeScreenStyle.Region r, TextureRegion fallback) {
            return r == null || !installed(r.texture()) ? fallback
                    : new TextureRegion(r.texture(), r.u(), r.v(), r.sheetWidth(), r.sheetHeight());
        }

        public void blit(GuiGraphics gfx, int x, int y, int width, int height) {
            gfx.blit(texture, x, y, u, v, width, height, sheetW, sheetH);
        }
    }

    /** Request-timer charge-up animation: {@code frames} stacked {@code width}×{@code height} frames, drawn at panel-relative ({@code x},{@code y}). */
    public record ArrowAnimation(ResourceLocation texture, int x, int y, int width, int height, int frames) {}

    /**
     * Recipe screen background and what's drawn on it. The interval label is drawn right-aligned at panel-relative
     * ({@code intervalRightX}, {@code intervalY}); {@code intervalArea} is the panel-relative hover/scroll hitbox
     * that shows and adjusts it. {@code promiseBox} is the item id of the package drawn in the open-promise slot.
     */
    public record Recipe(TextureRegion bg, ArrowAnimation arrow, Rect2i intervalArea, int intervalRightX, int intervalY,
                         @Nullable ResourceLocation promiseBox) {

        /** The open-promise slot's package: {@code promiseBox} if registered, else Create's default box. */
        public ItemStack promiseBoxStack() {
            return promiseBox != null && BuiltInRegistries.ITEM.containsKey(promiseBox)
                    ? new ItemStack(BuiltInRegistries.ITEM.get(promiseBox)) : PackageStyles.getDefaultBox();
        }
    }

    public static final GaugeStyleData DEFAULT = new GaugeStyleData(
            TextureRegion.of(AllGuiTextures.FACTORY_GAUGE_SET_ITEM),
            new Recipe(new TextureRegion(ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID,
                    "textures/gui/configure_recipe.png"), 0, 0, 200, 184),
                    new ArrowAnimation(ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID,
                            "textures/gui/gauge_arrow_animation.png"), 140, 47, 15, 17, 15),
                    new Rect2i(140, 47, 15, 17), 154, 58, null),
            "logistics", null);

    private static final Map<ResourceType, GaugeScreenStyle> BY_TYPE = new HashMap<>();
    private static final Map<String, GaugeScreenStyle> BY_GAUGE = new HashMap<>();

    /** See {@link io.github.nbcss.createfactorycontroller.api.client.RegisterGaugeScreenStylesEvent}. */
    public static void register(ResourceType type, GaugeScreenStyle style) {
        BY_TYPE.put(type, style);
    }

    public static void register(String gaugeId, GaugeScreenStyle style) {
        BY_GAUGE.put(gaugeId, style);
    }

    /** {@code gauge}'s registered style over its measured type's, over the item look. */
    public static GaugeStyleData of(@Nullable VirtualGaugeBehaviour gauge) {
        if (gauge == null) return DEFAULT;
        GaugeStyleData style = DEFAULT;
        GaugeScreenStyle type = BY_TYPE.get(gauge.measuredType());
        if (type != null) style = style.with(type);
        GaugeScreenStyle own = BY_GAUGE.get(gauge.typeId());
        return own != null ? style.with(own) : style;
    }

    /** This look with {@code screen}'s installed parts applied; a moved arrow without a label carries the hitbox. */
    private GaugeStyleData with(GaugeScreenStyle screen) {
        GaugeScreenStyle.Arrow a = screen.arrow();
        ArrowAnimation arrow = a != null && installed(a.texture())
                ? new ArrowAnimation(a.texture(), a.x(), a.y(), a.width(), a.height(), a.frames()) : recipe.arrow;
        GaugeScreenStyle.IntervalLabel label = screen.intervalLabel();
        Rect2i intervalArea = label != null
                ? new Rect2i(label.hitX(), label.hitY(), label.hitWidth(), label.hitHeight())
                : arrow != recipe.arrow ? new Rect2i(arrow.x(), arrow.y(), arrow.width(), arrow.height())
                : recipe.intervalArea;
        String palette = screen.helpPalette();
        return new GaugeStyleData(TextureRegion.of(screen.setFilterBackground(), setFilterBg),
                new Recipe(TextureRegion.of(screen.recipeBackground(), recipe.bg), arrow, intervalArea,
                        label != null ? label.rightX() : recipe.intervalRightX,
                        label != null ? label.y() : recipe.intervalY,
                        screen.packageItem() != null ? screen.packageItem() : recipe.promiseBox),
                palette != null && TinyButtonHelper.hasPalette(palette) ? palette : helpPalette,
                screen.filterHint() != null ? screen.filterHint() : filterHint);
    }

    private static boolean installed(ResourceLocation texture) {
        return Minecraft.getInstance().getResourceManager().getResource(texture).isPresent();
    }
}
