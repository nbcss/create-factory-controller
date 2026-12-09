package io.github.nbcss.createfactorycontroller.api;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * One world factory panel being imported by {@link SchematicImporter}: the world inputs, and the gauge settings the
 * importer may change in {@link SchematicImporter#read}.
 */
public final class SchematicPanel {

    private final FactoryPanelBehaviour panel;
    private final String stockType;
    private final CompoundTag panelTag;
    private final HolderLookup.Provider registries;

    /** The board filter. Cleared when the gauge doesn't accept it. */
    public ItemStack filter = ItemStack.EMPTY;
    /** Target stock in base units (items, mB, GU, …). */
    public long target;
    /** Preferred unit; null or another type's unit means the filter type's default. Switched to the other unit of
     *  the pair when it can't hold {@link #target} exactly. */
    @Nullable public ThresholdUnit unit;
    /** Amount produced per request, in base units. */
    public int recipeOutput = 1;
    public String recipeAddress = "";
    public int promiseClearingInterval;
    /** Mechanical-crafting slot layout; empty for a regular gauge. */
    public List<ItemStack> craftingArrangement = List.of();

    public SchematicPanel(FactoryPanelBehaviour panel, String stockType, CompoundTag panelTag,
                          HolderLookup.Provider registries) {
        this.panel = panel;
        this.stockType = stockType;
        this.panelTag = panelTag;
        this.registries = registries;
    }

    /** The world panel (its block entity is a {@code FactoryPanelBlockEntity}). */
    public FactoryPanelBehaviour panel() {
        return panel;
    }

    /** The slot's Deployer-API custom stock type ({@code CustomPanels}), or "" for Create's own panels. */
    public String stockType() {
        return stockType;
    }

    /** The panel's saved slot tag (its block entity tag's entry for the slot), where mods keep their own data. */
    public CompoundTag panelTag() {
        return panelTag;
    }

    public HolderLookup.Provider registries() {
        return registries;
    }
}
