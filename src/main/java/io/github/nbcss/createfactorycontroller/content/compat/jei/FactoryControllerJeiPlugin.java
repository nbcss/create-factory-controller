package io.github.nbcss.createfactorycontroller.content.compat.jei;

import io.github.nbcss.createfactorycontroller.CreateFactoryController;
import io.github.nbcss.createfactorycontroller.content.compat.ResourceKeys;
import io.github.nbcss.createfactorycontroller.content.compat.viewer.IngredientDropTarget;
import io.github.nbcss.createfactorycontroller.content.compat.viewer.RecipeViewer;
import io.github.nbcss.createfactorycontroller.content.gui.screen.ConfigureRedstoneLinkScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.controller.FactoryControllerScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.NetworkSettingsScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.RedstoneRequesterSettingsScreen;
import io.github.nbcss.createfactorycontroller.content.gui.screen.SetItemScreen;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.Optional;

/**
 * JEI integration. Only loaded when JEI is present (JEI scans for {@code @JeiPlugin}); references
 * only JEI API types (a {@code compileOnly} dependency), so a JEI-less client never classloads this.
 *
 * <p>Registers a ghost-ingredient handler on each {@link IngredientDropTarget} screen so the player can drag an
 * ingredient from JEI's list straight onto its ghost slots — no real item required. Extra areas need no handler here:
 * Create's JEI plugin reads {@code getExtraAreas()} of every Create-style screen.</p>
 *
 * <p>Also backs {@link RecipeViewer} with the runtime, so screens can open recipe pages.</p>
 */
@JeiPlugin
public class FactoryControllerJeiPlugin implements IModPlugin {

    private static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath(CreateFactoryController.MODID, "jei");

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(SetItemScreen.class, new GhostHandler<>());
        registration.addGhostIngredientHandler(ConfigureRedstoneLinkScreen.class, new GhostHandler<>());
        registration.addGhostIngredientHandler(FactoryControllerScreen.class, new GhostHandler<>());
        registration.addGhostIngredientHandler(NetworkSettingsScreen.class, new GhostHandler<>());
        registration.addGhostIngredientHandler(RedstoneRequesterSettingsScreen.class, new GhostHandler<>());
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        RecipeViewer.setHandler(new RecipeViewer.Handler() {
            private ItemStack lastFilter = ItemStack.EMPTY;
            private boolean lastHasRecipes;

            @Override
            public boolean hasRecipes(ItemStack filter) {
                if (!ItemStack.isSameItemSameComponents(filter, lastFilter)) {
                    lastFilter = filter.copy();
                    lastHasRecipes = outputFocus(filter).map(focus -> runtime.getRecipeManager().createRecipeCategoryLookup()
                            .limitFocus(List.of(focus)).get().findAny().isPresent()).orElse(false);
                }
                return lastHasRecipes;
            }

            @Override
            public void showRecipes(ItemStack filter) {
                outputFocus(filter).ifPresent(focus -> runtime.getRecipesGui().show(focus));
            }

            private Optional<IFocus<?>> outputFocus(ItemStack filter) {
                return runtime.getIngredientManager().createTypedIngredient(ResourceKeys.ingredientOf(filter), true).<IFocus<?>>map(typed ->
                        runtime.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT, typed));
            }
        });
    }

    @Override
    public void onRuntimeUnavailable() {
        RecipeViewer.setHandler(null);
    }

    /**
     * JEI queries targets only when the hovered list ingredient changes and once at drag start, then follows the
     * returned areas as the screen moves them.
     */
    private static class GhostHandler<T extends Screen & IngredientDropTarget> implements IGhostIngredientHandler<T> {
        @Override
        public <I> @NotNull List<Target<I>> getTargetsTyped(@NonNull T screen, @NotNull ITypedIngredient<I> ingredient,
                                                            boolean doStart) {
            return screen.dropTargets(ingredient.getIngredient()).stream().<Target<I>>map(target -> new Target<>() {
                @Override
                public @NonNull Rect2i getArea() {
                    return target.area();
                }

                @Override
                public void accept(@NonNull I dropped) {
                    target.onDrop().run();
                }
            }).toList();
        }

        @Override
        public void onComplete() {}
    }
}
