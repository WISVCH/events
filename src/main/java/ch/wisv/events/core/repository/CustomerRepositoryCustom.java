package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.customer.CustomerOverviewRow;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Queries on customers that are built dynamically and therefore can't be a single {@code @Query}.
 */
public interface CustomerRepositoryCustom {

    /**
     * One page of customer summaries for the admin overview (no Customer entities are loaded). Every pattern must
     * match the name, e-mail or sub (case-insensitive).
     *
     * @param patterns lower-case LIKE patterns with '\' as escape character, empty for all customers
     * @param pageable page and sort; supported sort properties are "name", "email" and "id" (others are ignored)
     * @return page of CustomerOverviewRow
     */
    Page<CustomerOverviewRow> findOverview(List<String> patterns, Pageable pageable);
}
