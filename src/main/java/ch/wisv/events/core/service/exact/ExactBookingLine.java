package ch.wisv.events.core.service.exact;

import ch.wisv.events.core.model.exact.ExactVatCode;
import java.math.BigDecimal;

/**
 * One line of an Exact booking.
 *
 * @param kind          what the line books
 * @param glAccount     Grootboekrekening; null when not known yet
 * @param description   Omschrijving
 * @param vatCode       Btw-code; null when not known yet
 * @param amount        Bedrag
 * @param count         Aantal; null leaves the cell empty
 * @param committee     committee name of the sold product, null for lines that are not product sales
 * @param committeeName display name of that committee
 * @param eventTitle    event of the sold product
 * @param productTitle  title of the sold product
 */
public record ExactBookingLine(
        Kind kind,
        Integer glAccount,
        String description,
        ExactVatCode vatCode,
        BigDecimal amount,
        Integer count,
        String committee,
        String committeeName,
        String eventTitle,
        String productTitle
) {

    /** What a line books. */
    public enum Kind {
        /** Sales of a product. */
        SALE,
        /** Current-year part of a membership sale. */
        MEMBERSHIP_CURRENT_YEAR,
        /** Reserve part of a membership sale. */
        MEMBERSHIP_RESERVE,
        /** Mollie top up. */
        TOP_UP,
        /** Mollie transaction costs, closing the booking to the received amount. */
        TRANSACTION_COSTS
    }

    /**
     * Whether the line has a GL account and a Btw-code, so it can be written to the file.
     *
     * @return boolean
     */
    public boolean complete() {
        return glAccount != null && vatCode != null;
    }
}
