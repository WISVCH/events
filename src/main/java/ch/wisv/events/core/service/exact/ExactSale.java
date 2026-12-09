package ch.wisv.events.core.service.exact;

import ch.wisv.events.core.util.VatRate;
import java.math.BigDecimal;

/**
 * Sales of one product in the booked month, for one payment system.
 *
 * @param productId    product ID
 * @param committee    name of the committee organizing the product's event
 * @param eventTitle   title of the product's event
 * @param productTitle product title
 * @param vatRate      VAT rate set on the product
 * @param totalIncome  sum of the prices paid
 * @param totalAmount  number of units sold
 */
public record ExactSale(
        int productId,
        String committee,
        String eventTitle,
        String productTitle,
        VatRate vatRate,
        BigDecimal totalIncome,
        long totalAmount
) {
}
