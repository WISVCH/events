package ch.wisv.events.core.service.attendance;

import java.time.LocalDateTime;

/**
 * How often one customer showed up at events they had a ticket for.
 *
 * @param customerKey     customer key
 * @param name            customer name
 * @param email           customer e-mail address
 * @param events          number of events the customer had a ticket for (counted once per event)
 * @param showedUp        number of those events where at least one of their tickets was scanned
 * @param lastNoShowTitle title of the most recent event they did not show up at, null if none
 * @param lastNoShowStart start of that event, null if none
 */
public record NoShowSummary(
        String customerKey,
        String name,
        String email,
        int events,
        int showedUp,
        String lastNoShowTitle,
        LocalDateTime lastNoShowStart
) {

    public int noShows() {
        return events - showedUp;
    }

    /** Share of the events the customer showed up at, in percent, rounded to a whole number. */
    public int showUpPercentage() {
        return events == 0 ? 0 : Math.round(showedUp * 100f / events);
    }
}
