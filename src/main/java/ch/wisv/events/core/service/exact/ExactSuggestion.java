package ch.wisv.events.core.service.exact;

/**
 * A suggested GL account or Btw-code for a product, with where the suggestion comes from.
 *
 * @param value  suggested value
 * @param source where it comes from, such as "Pizza Funghi (Bestuur)"
 * @param <T>    Integer for a GL account, ExactVatCode for a Btw-code
 */
public record ExactSuggestion<T>(T value, String source) {
}
