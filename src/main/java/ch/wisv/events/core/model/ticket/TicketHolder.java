package ch.wisv.events.core.model.ticket;

/**
 * One ticket of an event with its owner's contact details, built by a JPQL constructor expression.
 *
 * @param customerId    owner id
 * @param customerName  owner name
 * @param customerEmail owner e-mail address
 * @param productTitle  title of the ticket's product
 * @param status        ticket status
 */
public record TicketHolder(
        Integer customerId,
        String customerName,
        String customerEmail,
        String productTitle,
        TicketStatus status
) {
}
