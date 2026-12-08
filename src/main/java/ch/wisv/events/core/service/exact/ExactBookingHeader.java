package ch.wisv.events.core.service.exact;

/**
 * Fields repeated on every line of an Exact booking.
 *
 * @param financialYear        Boekjaar
 * @param period               Periode
 * @param description          Omschrijving: kopregel
 * @param invoiceDate          Factuurdatum, dd/MM/yyyy
 * @param paymentConditionCode Code betalingsconditie
 * @param relationCode         relatiecode of the payment system; null when not set up
 */
public record ExactBookingHeader(
        int financialYear,
        int period,
        String description,
        String invoiceDate,
        String paymentConditionCode,
        Integer relationCode
) {
}
