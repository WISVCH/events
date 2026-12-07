package ch.wisv.events.core.model.ticket;

import java.time.LocalDateTime;

/**
 * Whether one customer showed up at one event they had a ticket for. Built by a JPQL constructor expression that
 * groups the customer's tickets for the event, so several tickets for the same event count once.
 *
 * @param customerId    customer id
 * @param customerKey   customer key, for the link to the customer page
 * @param customerName  customer name
 * @param customerEmail customer e-mail address
 * @param eventId       event id
 * @param eventTitle    event title
 * @param eventStart    event start
 * @param attended      1 if at least one of the customer's tickets for the event was scanned, else 0
 * @param maxCost       highest price of the customer's tickets for the event (0 means all were free)
 */
public record CustomerEventAttendance(
        Integer customerId,
        String customerKey,
        String customerName,
        String customerEmail,
        Integer eventId,
        String eventTitle,
        LocalDateTime eventStart,
        Integer attended,
        Double maxCost
) {

    public boolean showedUp() {
        return attended != null && attended > 0;
    }

    public boolean free() {
        return maxCost == null || maxCost == 0;
    }
}
