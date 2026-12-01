package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.product.ProductOverviewRow;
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
     * @param pageable      page and sort; supported sort properties are "title", "cost" and "id" (others are ignored)
     * @return page of ProductOverviewRow
     */
    Page<ProductOverviewRow> findOverview(List<String> titlePatterns, Pageable pageable);
}
