package ch.wisv.events.admin.utils;

import ch.wisv.events.core.model.order.OrderOverviewRow;
import ch.wisv.events.utils.Formats;

/**
 * One row of the admin orders overview table, as sent to DataTables. Values are pre-formatted for display.
 *
 * @param key          order reference, used for the link to the order page
 * @param reference    short reference as shown, e.g. "0d338747"
 * @param date         creation date, e.g. "30 Nov 2026"
 * @param customerKey  customer key for the link to the customer page, empty when there is no customer
 * @param customerName customer name, empty when there is no customer
 * @param products     the order lines, e.g. "Casino Night Ticket (1x)"
 * @param amount       total amount, e.g. "€ 3,70"
 * @param status       status name, used for the badge colour, e.g. "PAID"
 * @param statusLabel  status in words, e.g. "Paid"
 */
public record OrderTableRow(
        String key,
        String reference,
        String date,
        String customerKey,
        String customerName,
        String products,
        String amount,
        String status,
        String statusLabel
) {

    public static OrderTableRow of(OrderOverviewRow row) {
        String reference = row.publicReference() == null ? "" : row.publicReference();
        return new OrderTableRow(
                reference,
                reference.length() > 8 ? reference.substring(0, 8) : reference,
                Formats.FMT.date(row.createdAt()),
                row.ownerKey() == null ? "" : row.ownerKey(),
                row.ownerName() == null ? "" : row.ownerName(),
                row.products(),
                Formats.FMT.money(row.amount()),
                row.status() == null ? "" : row.status().name(),
                row.status() == null ? "" : row.status().getDisplayName()
        );
    }
}
