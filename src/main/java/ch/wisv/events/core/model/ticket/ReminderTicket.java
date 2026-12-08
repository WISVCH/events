package ch.wisv.events.core.model.ticket;

/**
 * One ticket for an event reminder mail, with its owner's contact details, built by a JPQL constructor expression.
 *
 * @param customerId    owner id
 * @param customerKey   owner key, used in the unsubscribe link
 * @param customerName  owner name
 * @param customerEmail owner e-mail address
 * @param productTitle  title of the ticket's product
 * @param ticketKey     key of the ticket
 */
public record ReminderTicket(
        Integer customerId,
        String customerKey,
        String customerName,
        String customerEmail,
        String productTitle,
        String ticketKey
) {
}
