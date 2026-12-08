package ch.wisv.events.core.service.exact;

import ch.wisv.events.core.model.exact.ExactVatCode;
import java.util.List;

/**
 * A product the treasurer still has to give a Btw-code or, in a committee that books per product, a GL account. One
 * per committee and product title, however many products of the month share them.
 *
 * @param committee      committee name
 * @param committeeName  committee display name
 * @param productTitle   product title
 * @param eventTitles    events the product was sold for this month
 * @param needsGlAccount whether the product's own GL account is missing
 * @param needsVatCode   whether a Btw-code is missing
 * @param glSuggestions  suggested GL accounts, best first
 * @param vatSuggestions suggested Btw-codes, best first
 */
public record ExactMissingMapping(
        String committee,
        String committeeName,
        String productTitle,
        List<String> eventTitles,
        boolean needsGlAccount,
        boolean needsVatCode,
        List<ExactSuggestion<Integer>> glSuggestions,
        List<ExactSuggestion<ExactVatCode>> vatSuggestions
) {

    /**
     * The best GL account suggestion.
     *
     * @return GL account, or null without suggestions
     */
    public Integer suggestedGlAccount() {
        return glSuggestions.isEmpty() ? null : glSuggestions.get(0).value();
    }

    /**
     * The best Btw-code suggestion.
     *
     * @return Btw-code, or null without suggestions
     */
    public ExactVatCode suggestedVatCode() {
        return vatSuggestions.isEmpty() ? null : vatSuggestions.get(0).value();
    }
}
