package ch.wisv.events.core.model.order;

import java.time.LocalDateTime;

/**
 * Read-only summary of an Order for the admin overview, read without loading Order entities (and their eager order
 * lines).
 *
 * @param publicReference order reference
 * @param createdAt       when the order was created
 * @param ownerKey        customer key, null for orders without a customer
 * @param ownerName       customer name, null for orders without a customer
 * @param amount          total amount
 * @param status          order status
 * @param products        the order lines, e.g. "Casino Night Ticket (1x), Dinner (2x)"
 */
public record OrderOverviewRow(
        String publicReference,
        LocalDateTime createdAt,
        String ownerKey,
        String ownerName,
        Double amount,
        OrderStatus status,
        String products
) {
}
