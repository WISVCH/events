package ch.wisv.events.core.repository;

import java.util.Locale;

/**
 * Which events the admin events overview shows, relative to now.
 */
public enum EventOverviewPeriod {
    /** Every event. */
    ALL,
    /** Events that have not ended yet, including events that are running now. */
    UPCOMING,
    /** Events that have ended. */
    PAST;

    /**
     * Parse a request parameter such as "upcoming"; anything unknown, blank or null means {@link #ALL}.
     *
     * @param value request parameter value
     * @return the matching period, or ALL
     */
    public static EventOverviewPeriod fromParameter(String value) {
        if (value == null) {
            return ALL;
        }
        for (EventOverviewPeriod period : values()) {
            if (period.name().equals(value.trim().toUpperCase(Locale.ROOT))) {
                return period;
            }
        }
        return ALL;
    }
}
