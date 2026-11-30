package ch.wisv.events.core.model.customer;

/**
 * Read-only summary of a Customer for overview tables. Built directly by a JPQL constructor expression, so loading it
 * does not load Customer entities.
 *
 * @param key              customer key
 * @param name             name
 * @param email            e-mail address
 * @param sub              CH Connect subject, null for customers without an account
 * @param verifiedChMember whether dienst2 verified the customer as a CH member
 */
public record CustomerOverviewRow(String key, String name, String email, String sub, boolean verifiedChMember) {
}
