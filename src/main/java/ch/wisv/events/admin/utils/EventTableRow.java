package ch.wisv.events.admin.utils;

import ch.wisv.events.core.model.event.EventOverviewRow;
import ch.wisv.events.utils.Formats;

/**
 * One row of the admin events overview table, as sent to DataTables. Values are pre-formatted for display.
 *
 * @param key              event key, used for the view/edit/overview/delete links
 * @param title            event title (plain text; the page escapes it)
 * @param start            start date-time, e.g. "Sat 1 Aug 2027, 09:00" ({@link Formats#dateTime})
 * @param status           publication status as printed before (enum name)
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
        String status,
        String organizedBy,
        long sold,
        Integer target,
        double soldProgress,
        double reservedProgress
) {

    public static EventTableRow of(EventOverviewRow row) {
        return new EventTableRow(
                row.key(),
                row.title(),
                Formats.FMT.dateTime(row.start()),
                row.published() == null ? "" : row.published().name(),
                row.organizedBy() == null ? "" : row.organizedBy().getName(),
                row.sold(),
                row.target(),
                row.calcSoldProgress(),
                row.calcReservedProgress()
        );
    }
}
