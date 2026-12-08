package ch.wisv.events.core.service;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderStatus;
import ch.wisv.events.core.model.product.Product;
import ch.wisv.events.core.model.ticket.ReminderTicket;
import ch.wisv.events.core.model.ticket.Ticket;
import ch.wisv.events.core.repository.TicketRepository;
import ch.wisv.events.core.service.auth.AuthenticationService;
import ch.wisv.events.core.service.mail.MailService;
import ch.wisv.events.core.service.reminder.EventReminderService;
import com.google.common.collect.ImmutableList;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.MailSendException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

/**
 * Tests of the reminder mails before events: which events are due, who gets a mail, and the unsubscribe token.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class EventReminderServiceTest extends ControllerTest {

    /** MailService. */
    @MockitoBean
    private MailService mailService;

    /** AuthenticationService, mocked here too so this class shares its context with the reminder controller test. */
    @MockitoBean
    private AuthenticationService authenticationService;

    @Autowired
    private EventReminderService eventReminderService;

    @Autowired
    private TicketRepository ticketRepository;

    /** Fixed "now", truncated because Postgres keeps microseconds. */
    private LocalDateTime now;

    @Before
    public void setUpNow() {
        this.now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
    }

    @Test
    public void testNewEventDefaultsToReminder24HoursBefore() {
        assertEquals(Integer.valueOf(24), new Event().getReminderHoursBefore());
    }

    @Test
    public void testDueQueryInsideWindow() {
        Event event = this.createReminderEvent(now.plusHours(23), 24);
        Event justStarting = this.createReminderEvent(now.plusSeconds(1), 2);
        Event windowStart = this.createReminderEvent(now.plusHours(6), 6);

        List<Event> due = eventRepository.findAllDueForReminder(now);

        assertTrue(due.contains(event));
        assertTrue(due.contains(justStarting));
        assertTrue(due.contains(windowStart));
    }

    @Test
    public void testDueQueryOutsideWindow() {
        Event tooEarly = this.createReminderEvent(now.plusHours(25), 24);
        Event tooEarlyShortReminder = this.createReminderEvent(now.plusHours(3), 2);
        Event started = this.createReminderEvent(now, 24);
        Event past = this.createReminderEvent(now.minusHours(1), 24);

        List<Event> due = eventRepository.findAllDueForReminder(now);

        assertFalse(due.contains(tooEarly));
        assertFalse(due.contains(tooEarlyShortReminder));
        assertFalse(due.contains(started));
        assertFalse(due.contains(past));
    }

    @Test
    public void testDueQueryAlreadySent() {
        Event event = this.createReminderEvent(now.plusHours(1), 24);
        event.setReminderSentAt(now.minusHours(2));
        eventRepository.saveAndFlush(event);

        assertFalse(eventRepository.findAllDueForReminder(now).contains(event));
    }

    @Test
    public void testDueQueryReminderOff() {
        Event off = this.createReminderEvent(now.plusHours(1), null);
        Event zero = this.createReminderEvent(now.plusHours(1), 0);

        List<Event> due = eventRepository.findAllDueForReminder(now);

        assertFalse(due.contains(off));
        assertFalse(due.contains(zero));
    }

    @Test
    public void testClaimReminderOnlyOnce() {
        Event event = this.createReminderEvent(now.plusHours(1), 24);

        assertEquals(1, eventRepository.claimReminder(event.getId(), now));
        assertEquals(0, eventRepository.claimReminder(event.getId(), now.plusMinutes(1)));
    }

    @Test
    public void testSendDueRemindersOneMailPerCustomer() {
        Event event = this.createReminderEvent(now.plusHours(2), 24);
        Product entrance = this.createEventProduct(event, "Entrance");
        Product dinner = this.createEventProduct(event, "Dinner");

        Customer alice = this.createUniqueCustomer("Alice");
        Customer bob = this.createUniqueCustomer("Bob");
        Customer optedOut = this.createUniqueCustomer("Opted out");
        optedOut.setReminderOptOut(true);
        customerRepository.saveAndFlush(optedOut);
        Customer pending = this.createUniqueCustomer("Pending");

        // Alice: two orders with three tickets in total; one of her tickets is invalid.
        this.createTicket(alice, entrance, OrderStatus.PAID, true);
        this.createTicket(alice, dinner, OrderStatus.PAID, true);
        this.createTicket(alice, dinner, OrderStatus.PAID, false);
        this.createTicket(bob, entrance, OrderStatus.PAID, true);
        this.createTicket(optedOut, entrance, OrderStatus.PAID, true);
        // Tickets of an order that is not PAID never count.
        this.createTicket(pending, entrance, OrderStatus.RESERVATION, true);

        // A ticket of another event, whose reminder is not due.
        Event other = this.createReminderEvent(now.plusDays(10), 24);
        this.createTicket(alice, this.createEventProduct(other, "Other"), OrderStatus.PAID, true);

        int sent = eventReminderService.sendDueReminders(now);

        assertEquals(2, sent);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ReminderTicket>> tickets = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<String> tokens = ArgumentCaptor.forClass(String.class);
        verify(mailService, times(2)).sendEventReminder(eq(event), tickets.capture(), tokens.capture());

        Map<String, List<String>> titlesPerEmail = tickets.getAllValues().stream().collect(Collectors.toMap(
                list -> list.get(0).customerEmail(),
                list -> list.stream().map(ReminderTicket::productTitle).sorted().collect(Collectors.toList())));
        assertEquals(ImmutableList.of("Dinner", "Entrance"), titlesPerEmail.get(alice.getEmail()));
        assertEquals(ImmutableList.of("Entrance"), titlesPerEmail.get(bob.getEmail()));
        assertEquals(2, titlesPerEmail.size());

        // Every mail goes to one customer, with that customer's unsubscribe token.
        for (int i = 0; i < 2; i++) {
            List<ReminderTicket> mailTickets = tickets.getAllValues().get(i);
            assertEquals(1, mailTickets.stream().map(ReminderTicket::customerId).distinct().count());
            assertTrue(eventReminderService.isValidUnsubscribeToken(mailTickets.get(0).customerKey(),
                    tokens.getAllValues().get(i)));
        }

        assertEquals(now, eventRepository.findById(event.getId()).orElseThrow().getReminderSentAt());
        assertNull(eventRepository.findById(other.getId()).orElseThrow().getReminderSentAt());
    }

    @Test
    public void testSendDueRemindersSendsOnlyOnce() {
        Event event = this.createReminderEvent(now.plusHours(2), 24);
        this.createTicket(this.createUniqueCustomer("Alice"), this.createEventProduct(event, "Entrance"),
                OrderStatus.PAID, true);

        assertEquals(1, eventReminderService.sendDueReminders(now));
        assertEquals(0, eventReminderService.sendDueReminders(now.plusMinutes(15)));

        verify(mailService, times(1)).sendEventReminder(eq(event), anyList(), anyString());
    }

    @Test
    public void testSendDueRemindersSetsSentAtWithoutTickets() {
        Event event = this.createReminderEvent(now.plusHours(2), 24);

        assertEquals(0, eventReminderService.sendDueReminders(now));

        assertEquals(now, eventRepository.findById(event.getId()).orElseThrow().getReminderSentAt());
        verify(mailService, never()).sendEventReminder(any(), anyList(), anyString());
    }

    @Test
    public void testSendDueRemindersMailFailureDoesNotStopOthers() {
        Event event = this.createReminderEvent(now.plusHours(2), 24);
        Product entrance = this.createEventProduct(event, "Entrance");
        Customer failing = this.createUniqueCustomer("Failing");
        Customer working = this.createUniqueCustomer("Working");
        this.createTicket(failing, entrance, OrderStatus.PAID, true);
        this.createTicket(working, entrance, OrderStatus.PAID, true);

        doThrow(new MailSendException("Unable to send email")).when(mailService).sendEventReminder(eq(event),
                argThat(tickets -> tickets.get(0).customerId().equals(failing.getId())), anyString());

        assertEquals(1, eventReminderService.sendDueReminders(now));

        verify(mailService, times(2)).sendEventReminder(eq(event), anyList(), anyString());
        assertEquals(now, eventRepository.findById(event.getId()).orElseThrow().getReminderSentAt());
    }

    @Test
    public void testUnsubscribeToken() {
        String key = UUID.randomUUID().toString();
        String token = eventReminderService.createUnsubscribeToken(key);

        assertTrue(eventReminderService.isValidUnsubscribeToken(key, token));
        assertNotEquals(token, eventReminderService.createUnsubscribeToken(UUID.randomUUID().toString()));
        assertFalse(eventReminderService.isValidUnsubscribeToken(UUID.randomUUID().toString(), token));
        assertFalse(eventReminderService.isValidUnsubscribeToken(key, token.substring(1)));
        assertFalse(eventReminderService.isValidUnsubscribeToken(key, ""));
        assertFalse(eventReminderService.isValidUnsubscribeToken(key, null));
        assertFalse(eventReminderService.isValidUnsubscribeToken(null, token));
    }

    private Event createReminderEvent(LocalDateTime start, Integer reminderHoursBefore) {
        Event event = this.createEvent();
        event.setStart(start);
        event.setEnding(start.plusHours(3));
        event.setReminderHoursBefore(reminderHoursBefore);
        return eventRepository.saveAndFlush(event);
    }

    private Product createEventProduct(Event event, String title) {
        Product product = this.createProduct();
        product.setTitle(title);
        event.addProduct(product);
        productRepository.saveAndFlush(product);
        eventRepository.saveAndFlush(event);
        return product;
    }

    private Customer createUniqueCustomer(String name) {
        String id = UUID.randomUUID().toString();
        Customer customer = new Customer("sub-" + id, name, id + "@example.com", null);
        return customerRepository.saveAndFlush(customer);
    }

    private Ticket createTicket(Customer owner, Product product, OrderStatus status, boolean valid) {
        Order order = this.createOrder(owner, ImmutableList.of(product), status, "events-webshop");
        Ticket ticket = new Ticket(order, owner, product, UUID.randomUUID().toString());
        ticket.setValid(valid);
        return ticketRepository.saveAndFlush(ticket);
    }
}
