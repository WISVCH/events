package ch.wisv.events.core.service.committee;

import ch.wisv.events.core.exception.normal.CommitteeInvalidException;
import ch.wisv.events.core.model.committee.Committee;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * CommitteeService interface. Templates reach it as {@code @committees}.
 */
public interface CommitteeService {

    /**
     * All committees, by display name.
     *
     * @return List of Committees
     */
    List<Committee> getAll();

    /**
     * The committees to offer in a form: the active ones, plus the current value if that one is inactive.
     *
     * @param current name of the committee currently chosen, may be null
     *
     * @return List of Committees, by display name
     */
    List<Committee> getSelectable(String current);

    /**
     * Get a committee by name.
     *
     * @param name committee name, any case
     *
     * @return the committee, if it exists
     */
    Optional<Committee> get(String name);

    /**
     * Whether a committee with this name exists.
     *
     * @param name committee name, may be null
     *
     * @return true if it exists
     */
    boolean exists(String name);

    /**
     * Display name of a committee, or the name itself if no such committee exists.
     *
     * @param name committee name, may be null
     *
     * @return display name, empty for null
     */
    String displayName(String name);

    /**
     * Names of the committees whose name or display name contains a word.
     *
     * @param word lower-case search word
     *
     * @return List of committee names
     */
    List<String> namesMatching(String word);

    /**
     * The committees a user belongs to, from the groups in their login.
     *
     * @param groups group names from the groups claim; unknown groups are ignored
     *
     * @return List of committee names
     */
    List<String> fromGroups(Collection<String> groups);

    /**
     * Create a committee.
     *
     * @param name        group name as the CH login sends it; stored in upper case
     * @param displayName name shown in the admin panel
     *
     * @return the new committee
     *
     * @throws CommitteeInvalidException when a value is invalid or the committee exists
     */
    Committee create(String name, String displayName) throws CommitteeInvalidException;

    /**
     * Change the display name and active flag of a committee. The name cannot change.
     *
     * @param name        committee name
     * @param displayName new display name
     * @param active      whether the committee is offered for new events and webhooks
     *
     * @return the changed committee
     *
     * @throws CommitteeInvalidException when a value is invalid or the committee does not exist
     */
    Committee update(String name, String displayName, boolean active) throws CommitteeInvalidException;

    /**
     * Delete a committee that no event or webhook uses. Customers lose their membership of it.
     *
     * @param name committee name
     *
     * @throws CommitteeInvalidException when the committee does not exist or is still used
     */
    void delete(String name) throws CommitteeInvalidException;

    /**
     * Number of events per organizing committee.
     *
     * @return number of events by committee name; committees without events are missing
     */
    Map<String, Long> countEventsPerCommittee();
}
