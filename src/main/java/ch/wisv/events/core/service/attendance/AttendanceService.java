package ch.wisv.events.core.service.attendance;

import ch.wisv.events.core.model.event.Event;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Who showed up at events, based on scanned tickets.
 */
public interface AttendanceService {

    /**
     * Customers who did not show up at one or more events they had a ticket for. Only events that ended before
     * {@code now}, started at or after {@code since}, and where at least one ticket was scanned count: at events
     * without scanning every ticket holder would look like a no-show.
     *
     * @param since     only events that started at or after this moment
     * @param freeOnly  only count events for which all of the customer's tickets were free
     * @param minEvents only customers with a ticket for at least this many (counted) events
     * @param now       the current moment
     * @return customers with at least one no-show, most no-shows first, then lowest show-up rate
     */
    List<NoShowSummary> getNoShows(LocalDateTime since, boolean freeOnly, int minEvents, LocalDateTime now);

    /**
     * Customers with tickets for the event of which none has been scanned yet, sorted by name.
     *
     * @param event the event
     * @return one entry per customer
     */
    List<NotCheckedIn> getNotCheckedIn(Event event);
}
