package io.github.nbcss.createfactorycontroller.mixin;

import com.simibubi.create.content.trains.schedule.DestinationSuggestions;
import net.createmod.catnip.data.IntAttached;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(DestinationSuggestions.class)
public interface DestinationSuggestionsAccessor {
    /** Create's address suggestions (clipboards in the inventory and nearby), each with its sort priority. */
    @Accessor("viableStations")
    List<IntAttached<String>> cfc$getViableStations();
}
