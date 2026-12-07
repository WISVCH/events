package ch.wisv.events.core.service.attendance;

import java.util.List;

/**
 * A customer with tickets for an event of which none has been scanned.
 *
 * @param name     customer name
 * @param email    customer e-mail address
 * @param tickets  number of tickets the customer has for the event
 * @param products titles of the products of those tickets, without duplicates
 */
public record NotCheckedIn(String name, String email, int tickets, List<String> products) {
}
