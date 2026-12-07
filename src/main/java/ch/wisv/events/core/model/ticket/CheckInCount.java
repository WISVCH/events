package ch.wisv.events.core.model.ticket;

/**
 * How many tickets of an event are checked in, for the door staff's running count.
 *
 * @param checkedIn tickets that have been scanned
 * @param total     all tickets of the event
 */
public record CheckInCount(long checkedIn, long total) {
}
