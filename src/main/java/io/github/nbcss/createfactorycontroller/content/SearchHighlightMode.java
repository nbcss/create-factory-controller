package io.github.nbcss.createfactorycontroller.content;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;
import org.jspecify.annotations.NonNull;

import java.util.Locale;

/** Which board-search results get an outline in the Controller GUI. */
public enum SearchHighlightMode implements TranslatableEnum {
    FOCUS_ONLY,
    NONE,
    ALL;

    @Override
    public @NonNull Component getTranslatedName() {
        return Component.translatable("createfactorycontroller.config.search_highlight_mode."
                + name().toLowerCase(Locale.ROOT));
    }
}
