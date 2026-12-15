package io.github.nbcss.createfactorycontroller.content.compat.emi;

import com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.EmiDragDropHandler;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.neoforge.NeoForgeEmiStack;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.jemi.JemiStack;
import dev.emi.emi.jemi.JemiUtil;
import io.github.nbcss.createfactorycontroller.content.block.FactoryControllerMenu;
import io.github.nbcss.createfactorycontroller.content.compat.ResourceKeys;
import io.github.nbcss.createfactorycontroller.content.compat.viewer.IngredientDropTarget;
import io.github.nbcss.createfactorycontroller.content.compat.viewer.RecipeViewer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

import java.util.List;

/**
 * EMI integration. Only loaded when EMI is present (EMI scans for {@code @EmiEntrypoint}). With JEI installed too, EMI
 * stops JEI from calling the JEI plugin of any mod with an EMI plugin, so this one serves both viewers then.
 */
@EmiEntrypoint
public class FactoryControllerEmiPlugin implements EmiPlugin {

    @Override
    public void register(EmiRegistry registry) {
        registry.addGenericExclusionArea((screen, out) -> {
            if (!(screen instanceof AbstractSimiContainerScreen<?> s) || !(s.getMenu() instanceof FactoryControllerMenu)) return;
            for (Rect2i area : s.getExtraAreas())
                out.accept(new Bounds(area.getX(), area.getY(), area.getWidth(), area.getHeight()));
        });
        registry.addGenericDragDropHandler(new DropHandler());
        RecipeViewer.setHandler(new RecipeViewer.Handler() {
            @Override
            public boolean hasRecipes(ItemStack filter) {
                return !EmiApi.getRecipeManager().getRecipesByOutput(stackOf(filter)).isEmpty();
            }

            @Override
            public void showRecipes(ItemStack filter) {
                EmiApi.displayRecipes(stackOf(filter));
            }

            private EmiStack stackOf(ItemStack filter) {
                Object ingredient = ResourceKeys.ingredientOf(filter);
                if (ingredient instanceof FluidStack fluid) return NeoForgeEmiStack.of(fluid);
                if (ingredient instanceof EmiStack stack) return stack;
                // EMI knows another mod's resource only through JEI (see DropHandler#ingredientOf).
                if (!(ingredient instanceof ItemStack) && ModList.get().isLoaded("jei")) return JemiUtil.getStack(ingredient);
                return EmiStack.of(filter);
            }
        });
    }

    private static class DropHandler implements EmiDragDropHandler<Screen> {
        /** EMI's own drop highlight. */
        private static final int HIGHLIGHT = 0x8822BB33;

        @Override
        public boolean dropStack(Screen screen, EmiIngredient stack, int x, int y) {
            for (IngredientDropTarget.Target target : targets(screen, stack)) {
                if (!target.area().contains(x, y)) continue;
                target.onDrop().run();
                return true;
            }
            return false;
        }

        @Override
        public void render(Screen screen, EmiIngredient dragged, GuiGraphics gfx, int mouseX, int mouseY, float delta) {
            for (IngredientDropTarget.Target target : targets(screen, dragged)) {
                Rect2i area = target.area();
                gfx.fill(area.getX(), area.getY(), area.getX() + area.getWidth(), area.getY() + area.getHeight(), HIGHLIGHT);
            }
        }

        private static List<IngredientDropTarget.Target> targets(Screen screen, EmiIngredient dragged) {
            if (!(screen instanceof IngredientDropTarget target) || dragged.getEmiStacks().isEmpty()) return List.of();
            return target.dropTargets(ingredientOf(dragged.getEmiStacks().getFirst()));
        }

        private static Object ingredientOf(EmiStack stack) {
            if (stack.getKey() instanceof Fluid fluid) {
                // EMI lists fluids with amount 0, which would make an empty stack.
                FluidStack result = new FluidStack(fluid, FluidType.BUCKET_VOLUME);
                result.applyComponents(stack.getComponentChanges());
                return result;
            }
            // Another JEI ingredient type (e.g. gas), which EMI's API only exposes by id.
            if (stack instanceof JemiStack<?> jei) return jei.ingredient;
            ItemStack item = stack.getItemStack();
            return item.isEmpty() ? stack : item;
        }
    }
}
