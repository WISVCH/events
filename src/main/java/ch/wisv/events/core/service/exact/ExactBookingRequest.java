package ch.wisv.events.core.service.exact;

import ch.wisv.events.core.model.exact.ExactPaymentSystem;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/**
 * What the treasurer asks for on the Exact export page: the month, the payment system, the figures that are not in
 * events, and optionally corrections of the header fields worked out from the month.
 */
@Getter
@Setter
public class ExactBookingRequest {

    /** Year of the booked month. */
    private int year;

    /** Booked month, 1-12. */
    private int month;

    /** Payment system to book. */
    private ExactPaymentSystem system = ExactPaymentSystem.MOLLIE;

    /** Amount Mollie paid out for the month (ontvangen bedrag); closes the booking with the transaction costs line. */
    private BigDecimal receivedAmount;

    /** Mollie top up amount, if there is one this month. */
    private BigDecimal topUpAmount;

    /** Number of top ups (aantal), optional. */
    private Integer topUpCount;

    /** Correction of the boekjaar; null means worked out from the month. */
    private Integer financialYear;

    /** Correction of the periode; null means worked out from the month. */
    private Integer period;

    /** Correction of the factuurdatum (dd/MM/yyyy); blank means the last day of the month. */
    private String invoiceDate;

    /** Correction of the kopregel; blank means "{system} payments {month}". */
    private String description;

    /**
     * Request for the previous month, for Mollie.
     */
    public ExactBookingRequest() {
        LocalDate previousMonth = LocalDate.now().minusMonths(1);
        this.year = previousMonth.getYear();
        this.month = previousMonth.getMonthValue();
    }
}
