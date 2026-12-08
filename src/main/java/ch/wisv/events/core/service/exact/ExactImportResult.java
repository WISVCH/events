package ch.wisv.events.core.service.exact;

import java.util.List;

/**
 * What an import of the old script's config.json did.
 *
 * @param committees      number of committee accounts saved
 * @param mappings        number of product GL accounts and Btw-codes saved
 * @param membershipTypes number of membership types saved
 * @param skipped         entries that were not imported, with the reason
 */
public record ExactImportResult(int committees, int mappings, int membershipTypes, List<String> skipped) {
}
