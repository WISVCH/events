package ch.wisv.events.core.service.reminder;

import java.time.LocalDateTime;

/**
 * EventReminderService interface: reminder mails to ticket holders before an event starts, and the opt-out.
 */
public interface EventReminderService {

    /**
     * Send the reminder mail of every event whose reminder is due at {@code now}. Every ticket holder gets one mail
     * listing their tickets for that event; customers who opted out are skipped. Each event is reminded only once.
     *
     * @param now current moment
     *
     * @return number of mails sent
     */
    int sendDueReminders(LocalDateTime now);

    /**
     * Create the token that authorizes the unsubscribe link of a customer.
     *
     * @param customerKey key of the customer
     *
     * @return token
     */
    String createUnsubscribeToken(String customerKey);

    /**
     * Check, in constant time, whether a token belongs to the customer key.
     *
     * @param customerKey key of the customer, may be null
     * @param token       token from the link, may be null
     *
     * @return true if the token is valid for the customer key
     */
    boolean isValidUnsubscribeToken(String customerKey, String token);

    /**
     * Opt the customer out of (or back in to) reminder mails. Does nothing if there is no such customer.
     *
     * @param customerKey key of the customer
     * @param optOut      true to stop reminder mails
     */
    void setReminderOptOut(String customerKey, boolean optOut);
}
