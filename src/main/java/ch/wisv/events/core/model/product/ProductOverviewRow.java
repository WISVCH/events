package ch.wisv.events.core.model.product;

import java.time.LocalDateTime;

/**
 * Read-only summary of a Product for overview tables. Built directly by a JPQL constructor expression, so loading it
 * does not load Product entities or their (eager) associations.
 *
 * @param key       product key
 * @param title     product title
 * @param cost      price
 * @param reserved  reserved count of this product itself (same as {@link Product#getReserved()})
 * @param totalSold sold count of the shared stock pool (same as {@link Product#getTotalSold()}): for a child product
 *                  that of its parent, otherwise its own sold plus that of its child products
 * @param maxSold   maximum of the shared stock pool, null for unlimited (same as {@link Product#getMaxSold()})
 * @param eventKey    key of the product's event, null if it has none
 * @param eventTitle  title of the product's event, null if it has none
 * @param eventStart  start of the product's event, null if it has none
 * @param eventEnding end of the product's event, null if it has none
 */
public record ProductOverviewRow(
        String key,
        String title,
        Double cost,
        int reserved,
        long totalSold,
        Integer maxSold,
        String eventKey,
        String eventTitle,
        LocalDateTime eventStart,
        LocalDateTime eventEnding
) {

    /** Same calculation as {@link Product#calcProgress()}, including no cap at 100%. */
    public double calcProgress() {
        if (maxSold == null) {
            return 100.d;
        } else if (totalSold == 0) {
            return 0.d;
        }

        return Math.round((((double) totalSold / (double) maxSold) * 100.d) * 100.d) / 100.d;
    }
}
