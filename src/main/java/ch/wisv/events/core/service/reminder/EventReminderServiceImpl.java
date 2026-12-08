package ch.wisv.events.core.service.reminder;

import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.ticket.ReminderTicket;
import ch.wisv.events.core.repository.CustomerRepository;
import ch.wisv.events.core.repository.EventRepository;
import ch.wisv.events.core.repository.TicketRepository;
import ch.wisv.events.core.service.mail.MailService;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * EventReminderService implementation.
 *
 * <p>Not transactional on purpose: an event's reminder is claimed with an atomic conditional update that commits
 * before any mail is sent. A crash or a second instance can therefore never send the same reminder twice; at worst a
 * crash in the middle of an event means some of its ticket holders get no reminder.
 */
@Service
@Slf4j
public class EventReminderServiceImpl implements EventReminderService {

    /** HMAC algorithm of the unsubscribe token. */
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    /** Prefix of the signed value, so the secret cannot be used to forge tokens for another purpose. */
    private static final String TOKEN_PURPOSE = "event-reminder-unsubscribe:";

    /** Longest customer key or token that is checked at all (keys are UUIDs, tokens 43 characters). */
    private static final int MAX_INPUT_LENGTH = 128;

    /** Length in bytes of the fallback secret. */
    private static final int FALLBACK_SECRET_BYTES = 32;

    /** EventRepository. */
    private final EventRepository eventRepository;

    /** TicketRepository. */
    private final TicketRepository ticketRepository;

    /** CustomerRepository. */
    private final CustomerRepository customerRepository;

    /** MailService. */
    private final MailService mailService;

    /** Key of the unsubscribe token HMAC. */
    private final byte[] secret;

    /**
     * EventReminderServiceImpl constructor.
     *
     * @param eventRepository    of type EventRepository
     * @param ticketRepository   of type TicketRepository
     * @param customerRepository of type CustomerRepository
     * @param mailService        of type MailService
     * @param secret             server secret of the unsubscribe links ({@code events.reminders.secret})
     */
    public EventReminderServiceImpl(
            EventRepository eventRepository,
            TicketRepository ticketRepository,
            CustomerRepository customerRepository,
            MailService mailService,
            @Value("${events.reminders.secret:}") String secret
    ) {
        this.eventRepository = eventRepository;
        this.ticketRepository = ticketRepository;
        this.customerRepository = customerRepository;
        this.mailService = mailService;

        if (secret == null || secret.isBlank()) {
            log.warn("events.reminders.secret is not set: using a random secret, so unsubscribe links in reminder "
                    + "mails stop working when the application restarts");
            byte[] random = new byte[FALLBACK_SECRET_BYTES];
            new SecureRandom().nextBytes(random);
            this.secret = random;
        } else {
            this.secret = secret.getBytes(StandardCharsets.UTF_8);
        }
    }

    @Override
    public int sendDueReminders(LocalDateTime now) {
        int sent = 0;
        for (Event event : eventRepository.findAllDueForReminder(now)) {
            // Claim first: only the caller whose conditional update succeeds sends this event's reminder.
            if (eventRepository.claimReminder(event.getId(), now) == 0) {
                continue;
            }
            event.setReminderSentAt(now);

            try {
                sent += this.sendReminder(event);
            } catch (RuntimeException e) {
                log.error("Event " + event.getKey() + ": sending reminders failed", e);
            }
        }

        return sent;
    }

    /**
     * Send every ticket holder of the event one mail with their tickets.
     *
     * @param event the event, already claimed
     *
     * @return number of mails sent
     */
    private int sendReminder(Event event) {
        Map<Integer, List<ReminderTicket>> ticketsPerCustomer = new LinkedHashMap<>();
        for (ReminderTicket ticket : ticketRepository.findReminderTicketsByEvent(event)) {
            ticketsPerCustomer.computeIfAbsent(ticket.customerId(), id -> new ArrayList<>()).add(ticket);
        }

        int sent = 0;
        for (List<ReminderTicket> tickets : ticketsPerCustomer.values()) {
            ReminderTicket first = tickets.get(0);
            try {
                mailService.sendEventReminder(event, tickets, this.createUnsubscribeToken(first.customerKey()));
                sent++;
            } catch (RuntimeException e) {
                log.error("Event " + event.getKey() + ": reminder to customer " + first.customerId() + " failed", e);
            }
        }
        log.info("Event " + event.getKey() + ": sent " + sent + " of " + ticketsPerCustomer.size() + " reminders");

        return sent;
    }

    @Override
    public String createUnsubscribeToken(String customerKey) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(this.hmac(customerKey));
    }

    @Override
    public boolean isValidUnsubscribeToken(String customerKey, String token) {
        if (customerKey == null || token == null || customerKey.isEmpty()
                || customerKey.length() > MAX_INPUT_LENGTH || token.length() > MAX_INPUT_LENGTH) {
            return false;
        }

        byte[] expected = this.createUnsubscribeToken(customerKey).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(expected, token.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void setReminderOptOut(String customerKey, boolean optOut) {
        customerRepository.findByKey(customerKey).ifPresent(customer -> {
            customer.setReminderOptOut(optOut);
            customerRepository.save(customer);
        });
    }

    /**
     * HMAC-SHA256 of the customer key with the server secret.
     *
     * @param customerKey key of the customer
     *
     * @return MAC bytes
     */
    private byte[] hmac(String customerKey) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret, HMAC_ALGORITHM));
            return mac.doFinal((TOKEN_PURPOSE + customerKey).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is not available", e);
        }
    }
}
