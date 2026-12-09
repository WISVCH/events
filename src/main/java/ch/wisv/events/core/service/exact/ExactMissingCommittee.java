package ch.wisv.events.core.service.exact;

import java.util.List;

/**
 * A committee with sales this month that has no GL account yet, and does not book per product.
 *
 * @param committee     committee name
 * @param committeeName committee display name
 * @param productTitles its products sold this month
 * @param glSuggestions suggested GL accounts, best first
 */
public record ExactMissingCommittee(
        String committee,
        String committeeName,
        List<String> productTitles,
        List<ExactSuggestion<Integer>> glSuggestions
) {

    /**
     * The best GL account suggestion.
     *
     * @return GL account, or null without suggestions
     */
    public Integer suggestedGlAccount() {
        return glSuggestions.isEmpty() ? null : glSuggestions.get(0).value();
    }
}
