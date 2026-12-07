package ch.wisv.events.admin.controller;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderStatus;
import ch.wisv.events.core.model.product.Product;
import ch.wisv.events.core.model.ticket.Ticket;
import ch.wisv.events.core.model.ticket.TicketStatus;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class)
@ActiveProfiles("test")
public class DashboardNoShowControllerTest extends ControllerTest {

    private final LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);

    @Test
    public void testIndexUsesDefaultsForInvalidFilters() throws Exception {
        mockMvc.perform(get("/administrator/no-shows").param("months", "7").param("min", "500"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/noshows/index"))
                .andExpect(model().attribute("months", 12))
                .andExpect(model().attribute("min", 50))
                .andExpect(model().attribute("free", false));
    }

    @Test
    public void testDataCountsEventsOncePerCustomerAndSkipsEventsWithoutScanning() throws Exception {
        Customer often = this.customer("often", "Often Absent");
        Customer reliable = this.customer("reliable", "Always There");
        Customer scanner = this.customer("scanner", "Door Person");

        Event lecture1 = this.pastEvent("Lecture 1", 10);
        Event lecture2 = this.pastEvent("Lecture 2", 20);
        Event party = this.pastEvent("Party", 30);
        Event noScanning = this.pastEvent("Event without scanning", 40);

        Product lecture1Ticket = this.product(lecture1, 0d);
        Product lecture2Ticket = this.product(lecture2, 0d);
        Product partyTicket = this.product(party, 10d);
        Product noScanningTicket = this.product(noScanning, 0d);

        // "often": two tickets for lecture 1 (none scanned: one no-show), not at lecture 2, at the party.
        this.ticket(often, lecture1Ticket, TicketStatus.OPEN);
        this.ticket(often, lecture1Ticket, TicketStatus.OPEN);
        this.ticket(often, lecture2Ticket, TicketStatus.OPEN);
        this.ticket(often, partyTicket, TicketStatus.SCANNED);
        this.ticket(often, noScanningTicket, TicketStatus.OPEN);
        // "reliable": at everything.
        this.ticket(reliable, lecture1Ticket, TicketStatus.SCANNED);
        this.ticket(reliable, lecture2Ticket, TicketStatus.SCANNED);
        this.ticket(reliable, partyTicket, TicketStatus.SCANNED);
        // Makes lecture 2 an event with scanning even if "reliable" were absent.
        this.ticket(scanner, lecture2Ticket, TicketStatus.SCANNED);

        // The event without any scanned ticket doesn't count, and each event counts once per customer.
        mockMvc.perform(get("/administrator/no-shows/data").param("min", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].name").value("Often Absent"))
                .andExpect(jsonPath("$.data[0].customerKey").value(often.getKey()))
                .andExpect(jsonPath("$.data[0].events").value(3))
                .andExpect(jsonPath("$.data[0].showedUp").value(1))
                .andExpect(jsonPath("$.data[0].noShows").value(2))
                .andExpect(jsonPath("$.data[0].showUpPercentage").value(33))
                .andExpect(jsonPath("$.data[0].lastNoShow").value(containsString("Lecture 1")));

        // Free tickets only: the paid party drops out, so "often" has 2 events and 0 shows.
        mockMvc.perform(get("/administrator/no-shows/data").param("min", "2").param("free", "true"))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].events").value(2))
                .andExpect(jsonPath("$.data[0].showedUp").value(0))
                .andExpect(jsonPath("$.data[0].showUpPercentage").value(0));

        // A minimum above what anyone has: nobody.
        mockMvc.perform(get("/administrator/no-shows/data").param("min", "4"))
                .andExpect(jsonPath("$.data.length()").value(0));

        // A period of 3 months skips nothing here (all events were in the last 40 days).
        mockMvc.perform(get("/administrator/no-shows/data").param("min", "3").param("months", "3"))
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    public void testNotCheckedInCsvListsOnlyPeopleWithoutAScannedTicket() throws Exception {
        Event event = this.pastEvent("LunCH lecture: Bit", 1);
        Product ticket = this.product(event, 0d);
        Customer present = this.customer("present", "Present Person");
        Customer absent = this.customer("absent", "=Absent Person");
        Customer halfway = this.customer("halfway", "Two Tickets");
        this.ticket(present, ticket, TicketStatus.SCANNED);
        this.ticket(absent, ticket, TicketStatus.OPEN);
        this.ticket(halfway, ticket, TicketStatus.OPEN);
        this.ticket(halfway, ticket, TicketStatus.SCANNED);

        mockMvc.perform(get("/administrator/events/overview/csv/" + event.getKey() + "/not-checked-in"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"LunCH_lecture_Bit_not_checked_in.csv\""))
                .andExpect(content().string(containsString("\"Name\";\"Email\";\"Tickets\";\"Products\"")))
                // The name starting with "=" is written as text, not as a formula.
                .andExpect(content().string(containsString("\"'=Absent Person\";\"absent@example.com\";\"1\"")))
                .andExpect(content().string(not(containsString("Present Person"))))
                .andExpect(content().string(not(containsString("Two Tickets"))));
    }

    @Test
    public void testNotCheckedInCsvForUnknownEventRedirects() throws Exception {
        mockMvc.perform(get("/administrator/events/overview/csv/not-found/not-checked-in"))
                .andExpect(status().isFound());
    }

    private Customer customer(String id, String name) {
        Customer customer = new Customer("WISVCH." + id, name, id + "@example.com", "RF-" + id);
        return customerRepository.saveAndFlush(customer);
    }

    private Event pastEvent(String title, int daysAgo) {
        Event event = this.createEvent();
        event.setTitle(title);
        event.setStart(now.minusDays(daysAgo));
        event.setEnding(now.minusDays(daysAgo).plusHours(2));
        return eventRepository.saveAndFlush(event);
    }

    private Product product(Event event, double cost) {
        Product product = this.createProduct();
        product.setCost(cost);
        product.setEvent(event);
        return productRepository.saveAndFlush(product);
    }

    private void ticket(Customer owner, Product product, TicketStatus status) {
        Order order = this.createOrderSingleProduct(owner, product, 1L, OrderStatus.PAID, "test");
        List<Ticket> tickets = ticketService.createByOrder(order);
        ticketService.updateStatus(tickets.get(0), status);
    }
}
