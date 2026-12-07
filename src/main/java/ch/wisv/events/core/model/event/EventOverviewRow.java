package ch.wisv.events.core.model.event;

import ch.wisv.events.utils.LdapGroup;
import java.time.LocalDateTime;

/**
 * Read-only summary of an Event for overview tables. Built directly by a JPQL constructor expression, so loading it
 * does not load the Event entity or its products: sold and reserved are summed in the database.
 *
 * @param key         event key
 * @param title       event title
 * @param start       event start
 * @param ending      event end
 * @param published   publication status
 * @param organizedBy organizing committee
 * @param target      target number of attendees
 * @param sold        sum of {@code sold} over the event's products (same as {@link Event#getSold()})
 * @param reserved    sum of {@code reserved} over the event's products (same as {@link Event#getReserved()})
 */
public record EventOverviewRow(
        String key,
        String title,
        LocalDateTime start,
        LocalDateTime ending,
        EventStatus published,
        LdapGroup organizedBy,
        Integer target,
        long sold,
        long reserved
) {

    /** Same calculation as {@link Event#calcSoldProgress()}. */
    public double calcSoldProgress() {
        return calcProgress(sold);
    }

    /** Same calculation as {@link Event#calcReservedProcess()}. */
    public double calcReservedProgress() {
        return calcProgress(reserved);
    }

    private double calcProgress(double amount) {
        if (target == null) {
            return 0.d;
        }
        // Deliberately identical to Event#calcProgress, including target == 0 (Infinity -> 100%, NaN -> 0%).
        return Math.min(Math.round(((amount / (double) target) * 100.d) * 100.d) / 100.d, 100.d);
    }
}
