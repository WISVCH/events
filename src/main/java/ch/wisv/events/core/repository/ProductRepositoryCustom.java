package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.product.ProductOverviewRow;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Queries on products that are built dynamically and therefore can't be a single {@code @Query}.
 */
public interface ProductRepositoryCustom {

    /**
     * One page of product summaries for the admin overview, with the stock pool counts computed in the database (no
     * Product entities are loaded). Every pattern must match the title (case-insensitive).
     *
     * @param titlePatterns lower-case LIKE patterns with '\' as escape character, empty for all products
     * @param period        only products of upcoming events (not ended at {@code now}), of past events, or all
     *                      products; products without an event only appear under {@link EventOverviewPeriod#ALL}
     * @param now           the moment that separates upcoming from past; unused for ALL
     * @param pageable      page and sort; supported sort properties are "title", "eventStart", "cost" and "id"
     *                      (others are ignored)
     * @return page of ProductOverviewRow
     */
    Page<ProductOverviewRow> findOverview(
            List<String> titlePatterns, EventOverviewPeriod period, LocalDateTime now, Pageable pageable
    );
}
