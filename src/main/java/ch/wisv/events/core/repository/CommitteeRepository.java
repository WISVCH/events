package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.committee.Committee;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * CommitteeRepository interface.
 */
public interface CommitteeRepository extends JpaRepository<Committee, String> {

    /**
     * All committees, by display name.
     *
     * @return List of Committees
     */
    List<Committee> findAllByOrderByDisplayNameAsc();

    /**
     * Number of events organized by a committee.
     *
     * @param name committee name
     *
     * @return number of events
     */
    @Query("select count(e) from Event e where e.organizedBy = :name")
    long countEvents(@Param("name") String name);

    /**
     * Number of events per organizing committee.
     *
     * @return rows of committee name and number of events
     */
    @Query("select e.organizedBy, count(e) from Event e where e.organizedBy is not null group by e.organizedBy")
    List<Object[]> countEventsPerCommittee();

    /**
     * Number of webhooks of a committee.
     *
     * @param name committee name
     *
     * @return number of webhooks
     */
    @Query("select count(w) from Webhook w where w.ldapGroup = :name")
    long countWebhooks(@Param("name") String name);

    /**
     * Remove a committee from every customer that is a member of it.
     *
     * @param name committee name
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "delete from customer_ldap_groups where ldap_groups = :name", nativeQuery = true)
    void deleteMemberships(@Param("name") String name);
}
