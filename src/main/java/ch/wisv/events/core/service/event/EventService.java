package ch.wisv.events.core.service.event;

import ch.wisv.events.core.admin.Attendance;
import ch.wisv.events.core.exception.normal.EventInvalidException;
import ch.wisv.events.core.exception.normal.EventNotFoundException;
import ch.wisv.events.core.model.document.Document;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.event.EventOverviewRow;
import ch.wisv.events.core.model.product.Product;
import ch.wisv.events.core.repository.EventOverviewPeriod;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * EventService.
 */
public interface EventService {

    /**
     * One page of event summaries for the admin overview, without loading Event entities or their products.
     *
     * @param search   free text, split into words that must all match the title, start date-time, organizer name
     *                 or status (case-insensitive); null/blank = all
     * @param period   only upcoming or past events (relative to {@code now}), or all
     * @param now      the moment that separates upcoming from past events
     * @param pageable page and sort (sort on Event fields such as "start" or "title")
     * @return page of EventOverviewRow
     */
    Page<EventOverviewRow> getOverview(String search, EventOverviewPeriod period, LocalDateTime now, Pageable pageable);

    /**
     * Get the count of all events.
     *
     * @return the eventcount
     */
    long count();

    /**
     * Get all Events between a lowerBound and upperBound.
     *
     * @param lowerBound of type LocalDateTime
     * @param upperBound of type LocalDateTime
     *
     * @return number of events
     */
    long getCountOfAllBetween(LocalDateTime lowerBound, LocalDateTime upperBound);

    /**
     * Get all Events between a lowerBound and upperBound.
     *
     * @param lowerBound of type LocalDateTime
     * @param upperBound of type LocalDateTime
     *
     * @return List of Events
     */
    List<Event> getAllBetween(LocalDateTime lowerBound, LocalDateTime upperBound);

    /**
     * Get all upcoming Events.
     *
     * @return List of Events
     */
    List<Event> getUpcoming();

    /**
     * Get Event by key.
     *
     * @param key key of an Event
     *
     * @return Event
     *
     * @throws EventNotFoundException when Event is not found
     */
    Event getByKey(String key) throws EventNotFoundException;

    /**
     * Get all Events that are connected to the same Product.
     *
     * @param product of type Product
     *
     * @return List of Events
     *
     * @throws EventNotFoundException when Event is not found
     */
    Event getByProduct(Product product) throws EventNotFoundException;

    /**
     * Method getPreviousEventsLastTwoWeeks returns the previousEventsLastTwoWeeks of this EventService object.
     *
     * @return List of Events
     */
    List<Event> getPreviousEventsLastTwoWeeks();

    /**
     * Add a new Event by a EventRequest.
     *
     * @param event Event
     *
     * @throws EventInvalidException when Event is invalid
     */
    void create(Event event) throws EventInvalidException;

    /**
     * Update event by Event.
     *
     * @param event Event
     *
     * @return the persisted Event with the updates applied
     *
     * @throws EventNotFoundException when Event is not found
     * @throws EventInvalidException  when Event is invalid
     */
    Event update(Event event) throws EventNotFoundException, EventInvalidException;

    /**
     * Delete an Event.
     *
     * @param event Event
     */
    void delete(Event event);

    /**
     * Add document image to Event.
     *
     * @param event    of type Event
     * @param document of type Document
     */
    void addDocumentImage(Event event, Document document);

    /**
     * Get attendance by Event
     *
     * @param event Event
     * @return Attendance of event
     */
    Attendance getAttendance(Event event);
}
