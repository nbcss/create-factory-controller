package io.github.nbcss.createfactorycontroller.content.component;

import com.simibubi.create.content.logistics.box.PackageItem;
import io.github.nbcss.createfactorycontroller.content.compat.JecharactersCompat;
import io.github.nbcss.createfactorycontroller.content.compat.fluids.FluidCompat;
import io.github.nbcss.createfactorycontroller.content.component.gauge.VirtualGaugeBehaviour;
import io.github.nbcss.createfactorycontroller.content.component.requester.RedstoneRequesterBehaviour;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class SearchQuery {
    private static final Pattern TOKEN = Pattern.compile("-?(?:!(?:#|component:)?|[@#&])?\".*?(?:\"|$)|\\S+");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern MOD_NAME_WORDS = Pattern.compile("(?=[A-Z_-])|\\s+");
    private static final Map<String, List<String>> MOD_STRINGS = new HashMap<>();
    public static final String COMPONENT = "!component:", ADDRESS = "!#",
            UNSATISFIED = "!unsatisfied", PROMISED = "!promised";
    public static final List<String> SPECIALS = List.of(COMPONENT, ADDRESS, UNSATISFIED, PROMISED);

    private final List<List<String>> alternatives;
    /** Character indices of the text that belong to invalid tokens. */
    private final BitSet errors;
    /** Reads synced runtime state (a {@link #isStateTerm}), which changes without the component being replaced. */
    private final boolean usesState;

    private SearchQuery(List<List<String>> alternatives, BitSet errors) {
        this.alternatives = alternatives;
        this.errors = errors;
        usesState = alternatives.stream().flatMap(List::stream)
                .anyMatch(token -> isStateTerm(token.startsWith("-") ? token.substring(1) : token));
    }

    public static SearchQuery parse(String text) {
        List<List<String>> alternatives = new ArrayList<>();
        BitSet errors = new BitSet();
        Matcher matcher = TOKEN.matcher(text);
        for (int start = 0; start <= text.length(); ) {
            int end = text.indexOf('|', start);
            if (end < 0) end = text.length();
            List<String> tokens = new ArrayList<>();
            matcher.region(start, end);
            while (matcher.find()) {
                String token = matcher.group().toLowerCase(Locale.ROOT);
                boolean closed = token.chars().filter(c -> c == '"').count() % 2 == 0;
                boolean exclude = token.startsWith("-");
                token = (exclude ? token.substring(1) : token).replace("\"", "");
                boolean valid = !token.isEmpty() && !(token.length() == 1 && isPrefix(token.charAt(0)))
                        && (!token.startsWith("!") || isSpecial(token));
                if (!valid || !closed) errors.set(matcher.start(), matcher.end());
                if (valid) tokens.add(exclude ? "-" + token : token);
            }
            if (!tokens.isEmpty()) alternatives.add(tokens);
            start = end + 1;
        }
        return new SearchQuery(alternatives, errors);
    }

    public boolean isEmpty() {
        return alternatives.isEmpty();
    }

    public BitSet errors() {
        return errors;
    }

    public boolean usesState() {
        return usesState;
    }

    /** Start and end of the token holding {@code cursor} (end inclusive), or null between tokens. */
    public static int @Nullable [] tokenAt(String text, int cursor) {
        int start = text.lastIndexOf('|', cursor - 1) + 1, end = text.indexOf('|', cursor);
        Matcher matcher = TOKEN.matcher(text).region(start, end < 0 ? text.length() : end);
        while (matcher.find())
            if (matcher.start() < cursor && cursor <= matcher.end()) return new int[]{matcher.start(), matcher.end()};
        return null;
    }

    private static boolean isPrefix(char c) {
        return c == '@' || c == '#' || c == '&' || c == '!';
    }

    /** A complete {@code !} term: the address with any value, a component with a value, or the keyword. */
    private static boolean isSpecial(String token) {
        return token.startsWith(ADDRESS) || token.startsWith(COMPONENT) && token.length() > COMPONENT.length()
                || isStateTerm(token);
    }

    private static boolean isStateTerm(String token) {
        return token.equals(UNSATISFIED) || token.equals(PROMISED);
    }

    public boolean matches(VirtualComponentBehaviour behaviour) {
        String name = behaviour.getName().getString().toLowerCase(Locale.ROOT);
        String customName = behaviour.getCustomName().toLowerCase(Locale.ROOT);
        List<ItemStack> items = behaviour.searchItems();
        for (List<String> tokens : alternatives) {
            boolean itemOnly = false, componentWanted = false, componentMatched = false;
            for (String token : tokens) {
                itemOnly |= token.startsWith("!") || token.startsWith("-!");
                if (token.startsWith(COMPONENT)) {
                    componentWanted = true;
                    componentMatched |= matchesSpecial(token, behaviour);
                }
            }
            if (componentWanted && !componentMatched) continue;
            boolean all = true;
            for (String token : tokens) {
                if (token.startsWith(COMPONENT)) continue;
                boolean exclude = token.startsWith("-");
                if (matchesToken(exclude ? token.substring(1) : token, name, customName, items, behaviour, itemOnly) == exclude) {
                    all = false;
                    break;
                }
            }
            if (all) return true;
        }
        return false;
    }

    private static boolean matchesToken(String token, String name, String customName, List<ItemStack> items,
                                        VirtualComponentBehaviour behaviour, boolean itemOnly) {
        char prefix = token.charAt(0);
        if (prefix == '!') return matchesSpecial(token, behaviour);
        if (!isPrefix(prefix)) {
            if (!itemOnly && JecharactersCompat.contains(name, token)
                    || JecharactersCompat.contains(customName, token)) return true;
            for (ItemStack stack : items)
                if (JecharactersCompat.contains(FluidCompat.filterName(stack).getString().toLowerCase(Locale.ROOT), token))
                    return true;
            return false;
        }
        String needle = prefix == '@' ? WHITESPACE.matcher(token.substring(1)).replaceAll("") : token.substring(1);
        for (ItemStack stack : items) {
            FluidStack fluid = FluidCompat.getFilterFluid(stack);
            ResourceLocation id = fluid.isEmpty()
                    ? BuiltInRegistries.ITEM.getKey(stack.getItem())
                    : BuiltInRegistries.FLUID.getKey(fluid.getFluid());
            boolean hit = switch (prefix) {
                case '@' -> modStrings(id.getNamespace()).stream().anyMatch(s -> s.contains(needle));
                case '#' -> (fluid.isEmpty() ? stack.getTags() : fluid.getFluidHolder().tags())
                        .map(TagKey::location).anyMatch(tag -> tag.toString().contains(needle));
                default -> id.toString().contains(needle);
            };
            if (hit) return true;
        }
        return false;
    }

    private static boolean matchesSpecial(String token, VirtualComponentBehaviour behaviour) {
        if (token.startsWith(COMPONENT)) {
            String value = token.substring(COMPONENT.length());
            return behaviour.typeId().toLowerCase(Locale.ROOT).contains(value)
                    || JecharactersCompat.contains(behaviour.getName().getString().toLowerCase(Locale.ROOT), value);
        }
        if (token.startsWith(ADDRESS)) {
            String address = behaviour instanceof VirtualGaugeBehaviour gauge ? gauge.recipeAddress
                    : behaviour instanceof RedstoneRequesterBehaviour requester ? requester.getAddress() : null;
            if (address == null) return false;
            address = address.toLowerCase(Locale.ROOT);
            String value = token.substring(2);
            if (value.isEmpty()) return !address.isBlank();
            return value.contains("*") ? PackageItem.matchAddress(address, value) : JecharactersCompat.contains(address, value);
        }
        if (!(behaviour instanceof VirtualGaugeBehaviour gauge)) return false;
        if (token.equals(PROMISED)) return gauge.promisedCount > 0;
        // Stock below demand, promised or not.
        return token.equals(UNSATISFIED) && gauge.getTargetCount() > 0 && !gauge.satisfied && !gauge.waitingForNetwork;
    }

    /** A mod's id, display name and JEI-style short names (word initials, then first two letters), spaces removed. */
    private static List<String> modStrings(String modId) {
        return MOD_STRINGS.computeIfAbsent(modId, id -> {
            List<String> strings = new ArrayList<>(List.of(id));
            ModList.get().getModContainerById(id).ifPresent(container -> {
                String display = container.getModInfo().getDisplayName();
                strings.add(WHITESPACE.matcher(display.toLowerCase(Locale.ROOT)).replaceAll(""));
                String[] words = Stream.of(MOD_NAME_WORDS.split(display)).filter(w -> !w.isEmpty()).toArray(String[]::new);
                if (words.length > 1) {
                    StringBuilder initials = new StringBuilder(), pairs = new StringBuilder();
                    for (String word : words) {
                        initials.append(word.charAt(0));
                        pairs.append(word, 0, Math.min(2, word.length()));
                    }
                    strings.add(initials.toString().toLowerCase(Locale.ROOT));
                    strings.add(pairs.toString().toLowerCase(Locale.ROOT));
                }
            });
            return strings;
        });
    }
}
