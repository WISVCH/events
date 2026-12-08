package ch.wisv.events.admin.utils;

import ch.wisv.events.core.model.event.EventOverviewRow;
import ch.wisv.events.utils.Formats;
import java.time.LocalDateTime;

/**
 * One row of the admin events overview table, as sent to DataTables. Values are pre-formatted for display.
 *
 * @param key              event key, used for the view/edit/overview/delete links
 * @param title            event title (plain text; the page escapes it)
 * @param start            start date-time, e.g. "Sat 1 Aug 2027, 09:00" ({@link Formats#dateTime})
 * @param timing           "Now" while the event runs, "Today" or "Within a week" before it starts, otherwise empty
 * @param status           publication status, e.g. "Not published" ({@link ch.wisv.events.core.model.event.EventStatus#getDisplayName})
 * @param organizedBy      display name of the organizing committee
 * @param sold             tickets sold
 * @param target           target number of attendees
 * @param soldProgress     sold / target in percent, capped at 100
 * @param reservedProgress reserved / target in percent, capped at 100
 */
public record EventTableRow(
        String key,
        String title,
        String start,
        String timing,
        String status,
        String organizedBy,
        long sold,
        Integer target,
        double soldProgress,
        double reservedProgress
) {

    public static EventTableRow of(EventOverviewRow row, LocalDateTime now, java.util.function.Function<String, String> committeeName) {
        return new EventTableRow(
                row.key(),
                row.title(),
                Formats.FMT.dateTime(row.start()),
                timing(row.start(), row.ending(), now),
                row.published() == null ? "" : row.published().getDisplayName(),
                row.organizedBy() == null ? "" : committeeName.apply(row.organizedBy()),
                row.sold(),
                row.target(),
                row.calcSoldProgress(),
                row.calcReservedProgress()
        );
    }

    /**
     * Short label that makes events that are running or about to start stand out in the overview.
     *
     * @param start  event start
     * @param ending event end
     * @param now    current date-time
     * @return "Now", "Today", "Within a week" or ""
     */
    static String timing(LocalDateTime start, LocalDateTime ending, LocalDateTime now) {
        if (start == null || ending == null || ending.isBefore(now)) {
            return "";
        }
        if (!start.isAfter(now)) {
            return "Now";
        }
        if (start.toLocalDate().equals(now.toLocalDate())) {
            return "Today";
        }
        if (start.isBefore(now.plusDays(7))) {
            return "Within a week";
        }
        return "";
    }
}
