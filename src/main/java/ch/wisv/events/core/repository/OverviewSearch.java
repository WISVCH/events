package ch.wisv.events.core.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.data.domain.Sort;

/**
 * Helpers shared by the admin overview queries (events, products, customers): splitting a search box value into
 * words, turning a word into a LIKE pattern, and turning a {@link Sort} into a whitelisted JPQL order by.
 */
public final class OverviewSearch {

    /** A search word: either a "quoted phrase" or a run of non-whitespace. */
    private static final Pattern SEARCH_WORD = Pattern.compile("\"([^\"]*)\"|(\\S+)");

    /** Every word becomes a few LIKE conditions; cap them so a pasted paragraph can't build a huge query. */
    static final int MAX_SEARCH_WORDS = 8;

    private OverviewSearch() {
    }

    /**
     * Split a search box value into lower-case words. A "quoted phrase" is one word. At most
     * {@value #MAX_SEARCH_WORDS} words are returned.
     *
     * @param search search box value, may be null
     * @return words, empty when there is nothing to search for
     */
    public static List<String> words(String search) {
        List<String> words = new ArrayList<>();
        Matcher matcher = SEARCH_WORD.matcher(search == null ? "" : search.toLowerCase(Locale.ROOT));
        while (matcher.find() && words.size() < MAX_SEARCH_WORDS) {
            String word = matcher.group(1) != null ? matcher.group(1).trim() : matcher.group(2);
            if (!word.isEmpty()) {
                words.add(word);
            }
        }
        return words;
    }

    /**
     * A "contains" LIKE pattern for a word, with {@code \ % _} escaped. Use it with {@code escape '\'}.
     *
     * @param word lower-case word
     * @return pattern such as {@code %choco%}
     */
    public static String containsPattern(String word) {
        return "%" + word.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    /**
     * Search words as contains-patterns, see {@link #words(String)} and {@link #containsPattern(String)}.
     *
     * @param search search box value, may be null
     * @return LIKE patterns, empty when there is nothing to search for
     */
    public static List<String> containsPatterns(String search) {
        return words(search).stream().map(OverviewSearch::containsPattern).toList();
    }

    /**
     * Build a JPQL order by clause. Only properties in {@code sortable} are used, so client input never ends up in
     * the query.
     *
     * @param sort         requested sort
     * @param sortable     allowed sort properties mapped to their JPQL path
     * @param defaultOrder order by expressions to use when no allowed property was requested
     * @return clause starting with " order by "
     */
    static String orderBy(Sort sort, Map<String, String> sortable, String defaultOrder) {
        List<String> parts = new ArrayList<>();
        for (Sort.Order order : sort) {
            String path = sortable.get(order.getProperty());
            if (path != null) {
                parts.add(path + (order.isAscending() ? " asc" : " desc"));
            }
        }
        return " order by " + (parts.isEmpty() ? defaultOrder : String.join(", ", parts));
    }
}
