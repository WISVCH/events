package ch.wisv.events.core.service.exact;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Finds similarly named products, for suggestions. Uses the same measure as Python's difflib (twice the longest
 * common subsequence over the total length), without regard to case, so the suggestions match those of the script
 * the treasurer used before.
 */
public final class ExactNameMatcher {

    /** Names scoring below this are not similar enough to suggest, as in difflib.get_close_matches. */
    static final double CUTOFF = 0.6;

    private ExactNameMatcher() {
    }

    /**
     * Similarity of two names, from 0 (nothing in common) to 1 (equal, ignoring case and surrounding spaces).
     *
     * @param a name
     * @param b name
     *
     * @return similarity
     */
    public static double similarity(String a, String b) {
        String x = normalize(a);
        String y = normalize(b);
        if (x.isEmpty() && y.isEmpty()) {
            return 1.0;
        }
        int[] previous = new int[y.length() + 1];
        int[] current = new int[y.length() + 1];
        for (int i = 1; i <= x.length(); i++) {
            for (int j = 1; j <= y.length(); j++) {
                current[j] = x.charAt(i - 1) == y.charAt(j - 1)
                        ? previous[j - 1] + 1
                        : Math.max(previous[j], current[j - 1]);
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return 2.0 * previous[y.length()] / (x.length() + y.length());
    }

    /**
     * The items whose name is most like the given name, most similar first.
     *
     * @param name   name to match
     * @param items  candidates
     * @param nameOf name of a candidate
     * @param limit  maximum number of results
     * @param <T>    candidate type
     *
     * @return at most limit candidates scoring at least {@link #CUTOFF}
     */
    public static <T> List<T> closest(String name, Collection<T> items, Function<T, String> nameOf, int limit) {
        record Scored<T>(T item, double score) {
        }
        return items.stream()
                .map(item -> new Scored<>(item, similarity(name, nameOf.apply(item))))
                .filter(scored -> scored.score() >= CUTOFF)
                .sorted(Comparator.comparingDouble((Scored<T> scored) -> scored.score()).reversed())
                .limit(limit)
                .map(Scored::item)
                .toList();
    }

    private static String normalize(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }
}
