package ch.wisv.events.core.repository;

import ch.wisv.events.core.admin.Attendance;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.event.EventStatus;
import ch.wisv.events.core.model.product.Product;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * EventRepository interface.
 */
public interface EventRepository extends JpaRepository<Event, Integer>, EventRepositoryCustom {

    /**
     * Find Events that ending after a certain dateTime, so all upcoming events.
     *
     * @param dateTime DateTime an event should ending after
     *
     * @return list of Events
     */
    List<Event> findByEndingAfterOrderByStartAsc(LocalDateTime dateTime);

    /**
     * Method findAllByPublished ...
     *
     * @param published of type EventStatus
     *
     * @return List
     */
    List<Event> findAllByPublishedAndEndingIsAfter(EventStatus published, LocalDateTime ending);

    /**
     * Find all sales-visible events (upcoming from start of day, with a status that sales shows).
     *
     * @param dateTime of type LocalDateTime
     * @param statuses of type EventStatus collection
     *
     * @return list of events
     */
    @Query("select e from Event e where e.ending >= :dateTime and e.published in :statuses order by e.start asc")
    List<Event> findAllSalesVisibleEvents(
            @Param("dateTime") LocalDateTime dateTime,
            @Param("statuses") Collection<EventStatus> statuses
    );

    /**
     * Find all sales-visible events for specific organizing LDAP groups.
     *
     * @param dateTime of type LocalDateTime
     * @param statuses of type EventStatus collection
     * @param groups   committee names
     *
     * @return list of events
     */
    @Query("select e from Event e where e.ending >= :dateTime and e.published in :statuses and e.organizedBy in :groups order by e.start asc")
    List<Event> findAllSalesVisibleEventsByOrganizedByIn(
            @Param("dateTime") LocalDateTime dateTime,
            @Param("statuses") Collection<EventStatus> statuses,
            @Param("groups") Collection<String> groups
    );

    /**
     * Find an Event by key.
     *
     * @param key key of an Event
     *
     * @return list of Events
     */
    Optional<Event> findByKey(String key);

    /**
     * Find all Event with ending between a period of time.
     *
     * @param start  of type LocalDateTime
     * @param ending of type LocalDateTime
     *
     * @return List
     */
    List<Event> findAllByEndingBetween(LocalDateTime start, LocalDateTime ending);

    /**
     * Find all Event with start between a period of time.
     *
     * @param after  of type LocalDateTime
     * @param before of type LocalDateTime
     *
     * @return the count of all
     */
    long countAllByStartIsAfterAndStartIsBefore(LocalDateTime after, LocalDateTime before);

    /**
     * Find all Event with start between a period of time.
     *
     * @param after  of type LocalDateTime
     * @param before of type LocalDateTime
     *
     * @return List of Events
     */
    List<Event> findAllByStartIsAfterAndStartIsBefore(LocalDateTime after, LocalDateTime before);

    /**
     * Method findByProductsContaining ...
     *
     * @param product of type Product
     *
     * @return Optional
     */
    Optional<Event> findByProductsContaining(Product product);

    @Query(value =
            "select count(*) as ticketsCount, sum(status) as scannedCount, avg(status)*100 as percentageScanned " +
                    "from Ticket A INNER JOIN (Select distinct products_id FROM ticket T1 INNER JOIN (Select products_id from " +
                    "event_products EP INNER JOIN " +
                    "(Select id from event e where e.ending between :startDate and :endDate) E " +
                    "ON E.id=EP.event_id) T2 ON T1.product_id=T2.products_id) B " +
                    "ON A.product_id=B.products_id;", nativeQuery = true) //TODO fix proper date
    Attendance getAttendanceFromEventsInDateRange(@Param("startDate") LocalDateTime start,
                                                  @Param("endDate") LocalDateTime End);

    @Query(value =
            "select count(*) as ticketsCount, coalesce(sum(status), 0) as scannedCount, coalesce(avg(status),0 ) * 100 as percentageScanned " +
                    "from Ticket A INNER JOIN (Select distinct products_id FROM ticket T1 INNER JOIN (Select products_id from " +
                    "event_products EP INNER JOIN " +
                    "(Select :event_id as id) E " +
                    "ON E.id=EP.event_id) T2 ON T1.product_id=T2.products_id) B " +
                    "ON A.product_id=B.products_id;", nativeQuery = true)
    Attendance getAttendanceFromEvent(@Param("event_id") Integer event_id);

    /**
     * Find the events whose reminder mail is due: a reminder is set, it was not sent yet, and {@code now} lies in
     * [start - reminderHoursBefore, start).
     *
     * @param now current moment
     *
     * @return List of Events, by start
     */
    @Query("select e from Event e where e.reminderHoursBefore > 0 and e.reminderSentAt is null "
            + "and e.start > :now and e.start - (e.reminderHoursBefore) hour <= :now order by e.start asc")
    List<Event> findAllDueForReminder(@Param("now") LocalDateTime now);

    /**
     * Mark the reminder of an event as sent, but only if no one else did so already. The update is atomic, so of two
     * concurrent callers only one gets 1 back.
     *
     * @param id     event id
     * @param sentAt moment the reminder is sent
     *
     * @return 1 if this call claimed the reminder, 0 if it was already claimed
     */
    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("update Event e set e.reminderSentAt = :sentAt where e.id = :id and e.reminderSentAt is null")
    int claimReminder(@Param("id") Integer id, @Param("sentAt") LocalDateTime sentAt);
}
