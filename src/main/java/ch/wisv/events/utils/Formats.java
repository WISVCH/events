package ch.wisv.events.utils;

import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.product.Product;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAccessor;
import java.util.Locale;

/**
 * Human-readable formatting of dates, money and percentages, so pages never show raw values such as
 * "2027-08-01T09:00" or "71.8475073313783". Available in every template as {@code #fmt} (see {@link FormatDialect}).
 */
public class Formats {

    /** Shared instance, for use outside templates. */
    public static final Formats FMT = new Formats();

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private static final DateTimeFormatter DAY_DATE_TIME = DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm", Locale.ENGLISH);

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm:ss", Locale.ENGLISH);

    /**
     * A date, e.g. "7 Dec 2026".
     *
     * @param value LocalDate or LocalDateTime, may be null
     * @return formatted date, empty for null
     */
    public String date(TemporalAccessor value) {
        return value == null ? "" : DATE.format(value);
    }

    /**
     * A moment with its weekday, e.g. "Mon 7 Dec 2026, 17:00".
     *
     * @param value may be null
     * @return formatted date and time, empty for null
     */
    public String dateTime(LocalDateTime value) {
        return value == null ? "" : DAY_DATE_TIME.format(value);
    }

    /**
     * A period, e.g. "Mon 7 Dec 2026, 17:00–22:00", or "Fri 29 Jan 2027, 12:00 – Sun 31 Jan 2027, 18:00" when it
     * spans several days.
     *
     * @param start may be null
     * @param end   may be null
     * @return formatted period
     */
    public String dateTimeRange(LocalDateTime start, LocalDateTime end) {
        if (start == null) {
            return dateTime(end);
        }
        if (end == null || end.equals(start)) {
            return dateTime(start);
        }
        if (end.toLocalDate().equals(start.toLocalDate())) {
            return dateTime(start) + "–" + TIME.format(end);
        }
        return dateTime(start) + " – " + dateTime(end);
    }

    /**
     * A moment to the second, for records such as when an order was paid, e.g. "30 Nov 2026, 12:59:22".
     *
     * @param value may be null
     * @return formatted timestamp, empty for null
     */
    public String timestamp(LocalDateTime value) {
        return value == null ? "" : TIMESTAMP.format(value);
    }

    /**
     * An amount of money, e.g. "€ 29.020,00".
     *
     * @param value may be null
     * @return formatted amount, empty for null
     */
    public String money(Number value) {
        if (value == null) {
            return "";
        }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        return "€ " + new DecimalFormat("#,##0.00", symbols).format(value.doubleValue());
    }

    /**
     * A percentage with at most one decimal, e.g. "71.8%" or "10%".
     *
     * @param value percentage (71.84 means 71.84%), may be null
     * @return formatted percentage, empty for null
     */
    public String percent(Number value) {
        if (value == null) {
            return "";
        }
        DecimalFormat format = new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT));
        format.setRoundingMode(RoundingMode.HALF_UP);
        String formatted = format.format(value.doubleValue());
        return ("-0".equals(formatted) ? "0" : formatted) + "%";
    }

    /**
     * The size of a percentage change without its sign, for text that already says "more" or "less", e.g. "0.5%".
     *
     * @param value percentage change, may be null
     * @return formatted absolute percentage, empty for null
     */
    public String percentAbs(Number value) {
        return value == null ? "" : percent(Math.abs(value.doubleValue()));
    }

    /**
     * A product's title prefixed with its event, e.g. "Alumni BBQ - Alumnus Registration", so a ticket says which event
     * it is for. Gives just the product title when the product has no event or its title already names the event.
     *
     * @param product product, may be null
     * @return title with event, empty for null
     */
    public String productTitle(Product product) {
        if (product == null) {
            return "";
        }
        Event event = product.getEvent() != null || product.getParentProduct() == null
                ? product.getEvent()
                : product.getParentProduct().getEvent();
        String title = product.getTitle() == null ? "" : product.getTitle();
        if (event == null || event.getTitle() == null || event.getTitle().isBlank()
                || title.toLowerCase(Locale.ROOT).contains(event.getTitle().toLowerCase(Locale.ROOT))) {
            return title;
        }

        return event.getTitle() + " - " + title;
    }
}
