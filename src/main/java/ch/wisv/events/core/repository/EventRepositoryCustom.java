package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.event.EventOverviewRow;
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
     * @param pageable page and sort; supported sort properties are "title", "start" and "id" (others are ignored)
     * @return page of EventOverviewRow
     */
    Page<EventOverviewRow> findOverview(List<EventOverviewSearchTerm> terms, Pageable pageable);
}
