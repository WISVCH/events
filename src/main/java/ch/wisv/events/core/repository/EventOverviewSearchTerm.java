package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.event.EventStatus;
import ch.wisv.events.utils.LdapGroup;
import java.util.Collection;

/**
 * One word of an admin overview search. An event matches the term if its title or start date-time contains
 * {@code likePattern}, or its organizer/status is one of the given values.
 *
 * @param likePattern lower-case LIKE pattern with '\' as escape character, e.g. "%choco%"
 * @param groups      organizers whose display name contains the word (may be empty)
 * @param statuses    statuses whose name contains the word (may be empty)
 */
public record EventOverviewSearchTerm(String likePattern, Collection<LdapGroup> groups, Collection<EventStatus> statuses) {
}
