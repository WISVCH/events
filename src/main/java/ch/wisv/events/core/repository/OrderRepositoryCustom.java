package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.order.OrderOverviewRow;
import ch.wisv.events.core.model.order.OrderStatus;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Queries on orders that are built dynamically and therefore can't be a single {@code @Query}.
 */
public interface OrderRepositoryCustom {

    /**
     * One page of order summaries for the admin overview. Every pattern must match the reference, the customer's
     * name or e-mail, or the title of one of the ordered products (case-insensitive).
     *
     * @param patterns lower-case LIKE patterns with '\' as escape character, empty for all orders
     * @param statuses only orders with one of these statuses, null or empty for all
     * @param eventKey only orders containing a product of this event, null for all
     * @param pageable page and sort; supported sort properties are "createdAt", "amount" and "id"
     * @return page of OrderOverviewRow
     */
    Page<OrderOverviewRow> findOverview(List<String> patterns, List<OrderStatus> statuses, String eventKey, Pageable pageable);
}
