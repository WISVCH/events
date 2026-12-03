package ch.wisv.events.admin.utils;

import ch.wisv.events.core.model.product.ProductOverviewRow;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * One row of the admin products overview table, as sent to DataTables. Values are pre-formatted the same way the
 * server-rendered table used to print them.
 *
 * @param key           product key, used for the view/edit/overview/delete links
 * @param title         product title (plain text; the page escapes it)
 * @param cost          price as printed before, e.g. "€ 1.234,50"
 * @param totalSold     sold count of the shared stock pool
 * @param reserved      reserved count
 * @param maxSold       maximum of the shared stock pool ("No limit" when unlimited)
 * @param progress      totalSold / maxSold in percent (100 when unlimited, may exceed 100)
 * @param progressLabel progress as printed before, e.g. "42.5%"
 */
public record ProductTableRow(
        String key,
        String title,
        String cost,
        long totalSold,
        int reserved,
        String maxSold,
        double progress,
        String progressLabel
) {

    /** Same format as Thymeleaf's {@code #numbers.formatDecimal(cost, 1, 'POINT', 2, 'COMMA')}. */
    private static final ThreadLocal<DecimalFormat> COST_FORMAT = ThreadLocal.withInitial(() -> {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        return new DecimalFormat("#,##0.00", symbols);
    });

    public static ProductTableRow of(ProductOverviewRow row) {
        double progress = row.calcProgress();
        return new ProductTableRow(
                row.key(),
                row.title(),
                "€ " + (row.cost() == null ? "" : COST_FORMAT.get().format(row.cost())),
                row.totalSold(),
                row.reserved(),
                row.maxSold() == null ? "No limit" : String.valueOf(row.maxSold()),
                progress,
                progress + "%"
        );
    }
}
