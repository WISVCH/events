package ch.wisv.events.core.service.exact;

/**
 * Builds the monthly Exact booking from the paid orders and writes the import file.
 */
public interface ExactExportService {

    /**
     * The booking for a month and payment system, for review.
     *
     * @param request month, payment system and figures entered by the treasurer
     *
     * @return booking
     */
    ExactBooking preview(ExactBookingRequest request);

    /**
     * The Exact import file (.xls) for a month and payment system.
     *
     * @param request month, payment system and figures entered by the treasurer
     *
     * @return the file
     *
     * @throws IllegalStateException if the booking is not complete yet
     */
    byte[] export(ExactBookingRequest request);

    /**
     * File name of the import file, "Verkoopboeking {system} {month} {year}.xls".
     *
     * @param request request
     *
     * @return file name
     */
    String fileName(ExactBookingRequest request);
}
