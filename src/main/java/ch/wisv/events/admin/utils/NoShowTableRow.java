package ch.wisv.events.admin.utils;

import ch.wisv.events.core.service.attendance.NoShowSummary;
import ch.wisv.events.utils.Formats;

/**
 * One row of the admin no-shows table, as sent to DataTables.
 *
 * @param customerKey       customer key, for the link to the customer page
 * @param name              customer name (plain text; the page escapes it)
 * @param email             customer e-mail address
 * @param events            events the customer had a ticket for
 * @param showedUp          events where one of their tickets was scanned
 * @param noShows           events where none of their tickets was scanned
 * @param showUpPercentage  showedUp / events in percent
 * @param lastNoShow        title and date of the most recent no-show, e.g. "LunCH lecture (Tue 1 Dec 2026, 12:40)"
 * @param lastNoShowSortKey date of the most recent no-show in ISO format, for sorting
 */
public record NoShowTableRow(
        String customerKey,
        String name,
        String email,
        int events,
        int showedUp,
        int noShows,
        int showUpPercentage,
        String lastNoShow,
        String lastNoShowSortKey
) {

    public static NoShowTableRow of(NoShowSummary summary) {
        return new NoShowTableRow(
                summary.customerKey(),
                summary.name(),
                summary.email(),
                summary.events(),
                summary.showedUp(),
                summary.noShows(),
                summary.showUpPercentage(),
                summary.lastNoShowTitle() + " (" + Formats.FMT.dateTime(summary.lastNoShowStart()) + ")",
                summary.lastNoShowStart() == null ? "" : summary.lastNoShowStart().toString()
        );
    }
}
