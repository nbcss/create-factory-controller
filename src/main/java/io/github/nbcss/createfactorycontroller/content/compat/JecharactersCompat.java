package io.github.nbcss.createfactorycontroller.content.compat;

import me.towdium.jecharacters.utils.Match;
import net.neoforged.fml.ModList;

/**
 * The seam to the optional Just Enough Characters mod (modid {@code jecharacters})
 */
public final class JecharactersCompat {
    private static final boolean LOADED = ModList.get().isLoaded("jecharacters");

    private JecharactersCompat() {}

    public static boolean contains(String text, String needle) {
        return LOADED ? Jech.contains(text, needle) : text.contains(needle);
    }

    private static final class Jech {
        static boolean contains(String text, String needle) {
            return Match.contains(text, needle);
        }
    }
}
