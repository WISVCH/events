package ch.wisv.events.core.service.exact;

import java.math.BigDecimal;
import java.util.List;

/**
 * A monthly booking for Exact, as shown for review and written to the import file.
 *
 * @param request  what was asked for
 * @param header   fields repeated on every line
 * @param lines             booking lines
 * @param missingCommittees committees with sales that still need a GL account
 * @param missing           products that still need a Btw-code or their own GL account
 * @param problems          what else keeps the file from being written, such as a setting that is not filled in
 * @param warnings          things worth checking that do not block the file
 */
public record ExactBooking(
        ExactBookingRequest request,
        ExactBookingHeader header,
        List<ExactBookingLine> lines,
        List<ExactMissingCommittee> missingCommittees,
        List<ExactMissingMapping> missing,
        List<String> problems,
        List<String> warnings
) {

    /**
     * Whether every line is complete and nothing else is missing, so the file can be written.
     *
     * @return boolean
     */
    public boolean complete() {
        return problems.isEmpty() && missingCommittees.isEmpty() && missing.isEmpty()
                && lines.stream().allMatch(ExactBookingLine::complete);
    }

    /**
     * Sum of all line amounts.
     *
     * @return total
     */
    public BigDecimal total() {
        return lines.stream().map(ExactBookingLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
