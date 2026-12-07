package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.event.EventOverviewRow;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Queries on events that are built dynamically and therefore can't be a single {@code @Query}.
 */
public interface EventRepositoryCustom {

    /**
     * One page of event summaries for the admin overview, with sold/reserved summed over the products in the database
     * (no Event entities or products are loaded). Every search term must match (AND); a term matches the title, the
     * start date-time, the organizer or the status (OR).
     *
     * @param terms    search terms, empty for all events
     * @param period   only upcoming (not ended at {@code now}) or past (ended before {@code now}) events, or all
     * @param now      the moment that separates upcoming from past; unused for {@link EventOverviewPeriod#ALL}
     * @param pageable page and sort; supported sort properties are "title", "start" and "id" (others are ignored)
     * @return page of EventOverviewRow
     */
    Page<EventOverviewRow> findOverview(
            List<EventOverviewSearchTerm> terms, EventOverviewPeriod period, LocalDateTime now, Pageable pageable
    );
}
