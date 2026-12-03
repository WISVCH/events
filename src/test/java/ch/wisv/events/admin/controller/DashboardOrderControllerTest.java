package ch.wisv.events.admin.controller;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderStatus;
import ch.wisv.events.core.model.product.Product;
import ch.wisv.events.core.model.ticket.Ticket;
import ch.wisv.events.core.repository.TicketRepository;
import com.google.common.collect.ImmutableList;
import java.time.LocalDateTime;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import static org.junit.Assert.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class DashboardOrderControllerTest extends ControllerTest {

    @Autowired
    private TicketRepository ticketRepository;

    @Test
    public void testIndex() throws Exception {
        // Rows are no longer rendered server-side; the page loads them from /administrator/orders/data.
        mockMvc.perform(get("/administrator/orders"))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/orders/index"))
                .andExpect(model().attributeExists("statusFilters"))
                .andExpect(model().attributeDoesNotExist("orders", "filterEvent"));
    }

    @Test
    public void testIndexFilteredByEvent() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(get("/administrator/orders").param("event", event.getKey()))
                .andExpect(status().is2xxSuccessful())
                .andExpect(model().attribute("filterEvent", event))
                // The event's tabs, with Orders active, lead back to the event.
                .andExpect(content().string(containsString("/administrator/events/view/" + event.getKey())))
                .andExpect(content().string(containsString("Tickets &amp; check-in")));
    }

    @Test
    public void testDataNewestFirstWithProductsAndStatus() throws Exception {
        Customer customer = this.createCustomer();
        Order older = this.createOrderAt(customer, "Lunch ticket", OrderStatus.PAID, LocalDateTime.now().minusDays(2));
        Order newer = this.createOrderAt(customer, "Gala ticket", OrderStatus.RESERVATION, LocalDateTime.now().minusDays(1));

        mockMvc.perform(get("/administrator/orders/data").param("draw", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.draw").value(3))
                .andExpect(jsonPath("$.recordsTotal").value(2))
                .andExpect(jsonPath("$.data[0].key").value(newer.getPublicReference()))
                .andExpect(jsonPath("$.data[0].products").value("Gala ticket (1x)"))
                .andExpect(jsonPath("$.data[0].status").value("RESERVATION"))
                .andExpect(jsonPath("$.data[0].statusLabel").value("Reserved"))
                .andExpect(jsonPath("$.data[0].customerName").value(customer.getName()))
                .andExpect(jsonPath("$.data[1].key").value(older.getPublicReference()))
                .andExpect(jsonPath("$.data[1].statusLabel").value("Paid"));
    }

    @Test
    public void testDataFiltersByStatusEventAndSearch() throws Exception {
        Customer customer = this.createCustomer();
        Order paid = this.createOrderAt(customer, "Gala ticket", OrderStatus.PAID, LocalDateTime.now().minusDays(1));
        Order expired = this.createOrderAt(customer, "Lunch ticket", OrderStatus.EXPIRED, LocalDateTime.now().minusDays(1));
        Event gala = this.createEvent();
        Product galaTicket = paid.getOrderProducts().get(0).getProduct();
        gala.addProduct(galaTicket);
        productRepository.saveAndFlush(galaTicket);

        mockMvc.perform(get("/administrator/orders/data").param("status", "EXPIRED"))
                .andExpect(jsonPath("$.recordsTotal").value(2))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].key").value(expired.getPublicReference()));
        mockMvc.perform(get("/administrator/orders/data").param("status", "ANONYMOUS,ASSIGNED"))
                .andExpect(jsonPath("$.recordsFiltered").value(0));
        mockMvc.perform(get("/administrator/orders/data").param("event", gala.getKey()))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].key").value(paid.getPublicReference()));
        mockMvc.perform(get("/administrator/orders/data").param("search[value]", "LUNCH"))
                .andExpect(jsonPath("$.recordsFiltered").value(1))
                .andExpect(jsonPath("$.data[0].key").value(expired.getPublicReference()));
        mockMvc.perform(get("/administrator/orders/data").param("search[value]", paid.getPublicReference().substring(0, 8)))
                .andExpect(jsonPath("$.recordsFiltered").value(1));
        mockMvc.perform(get("/administrator/orders/data").param("search[value]", customer.getEmail()))
                .andExpect(jsonPath("$.recordsFiltered").value(2));
    }

    @Test
    public void testDataRejectsUnknownStatus() throws Exception {
        mockMvc.perform(get("/administrator/orders/data").param("status", "NOPE"))
                .andExpect(status().isBadRequest());
    }

    private Order createOrderAt(Customer customer, String productTitle, OrderStatus status, LocalDateTime createdAt) {
        Product product = this.createProduct();
        product.setTitle(productTitle);
        productRepository.saveAndFlush(product);
        Order order = this.createOrder(customer, ImmutableList.of(product), status, "tests");
        order.setCreatedAt(createdAt);
        return orderRepository.saveAndFlush(order);
    }


    @Test
    public void testView() throws Exception {
        Order order = this.createOrder(this.createCustomer(), ImmutableList.of(this.createProduct()), OrderStatus.PAID, "tests");

        mockMvc.perform(get("/administrator/orders/view/" + order.getPublicReference()))
                .andExpect(status().is2xxSuccessful())
                .andExpect(view().name("admin/orders/view"))
                .andExpect(model().attribute("order", order));
    }

    @Test
    public void testViewNotFound() throws Exception {
        mockMvc.perform(get("/administrator/orders/view/not-found"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/orders"))
                .andExpect(flash().attribute("error", "Order with reference not-found not found!"));
    }

    @Test
    public void testReject() throws Exception {
        Order order = this.createOrder(this.createCustomer(), ImmutableList.of(this.createProduct()), OrderStatus.PAID, "tests");

        mockMvc.perform(post("/administrator/orders/reject/" + order.getPublicReference()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/orders/view/" + order.getPublicReference()))
                .andExpect(flash().attributeExists("success"));
        assertEquals(OrderStatus.REJECTED, orderRepository.findById(order.getId()).orElseThrow().getStatus());
    }

    @Test
    public void testRejectPaidOrderWithTicketsKeepsTheOrder() throws Exception {
        Customer customer = this.createCustomer();
        Order order = this.createOrder(customer, ImmutableList.of(this.createProduct()), OrderStatus.PAID, "tests");
        Product product = order.getOrderProducts().get(0).getProduct();
        product.setSold(1);
        productRepository.saveAndFlush(product);
        ticketRepository.saveAndFlush(new Ticket(order, customer, product, "123456"));

        mockMvc.perform(post("/administrator/orders/reject/" + order.getPublicReference()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("success"));

        // The tickets go, the order stays (rejected) and the stock is released.
        assertEquals(OrderStatus.REJECTED, orderRepository.findById(order.getId()).orElseThrow().getStatus());
        assertEquals(0, ticketRepository.findAllByOrder(order).size());
        assertEquals(0, productRepository.findById(product.getId()).orElseThrow().getSold());
    }

    @Test
    public void testRejectIsNotAvailableAsLink() throws Exception {
        Order order = this.createOrder(this.createCustomer(), ImmutableList.of(this.createProduct()), OrderStatus.PAID, "tests");

        // State changes are POST only, so a link (or an image on another site) cannot trigger them.
        mockMvc.perform(get("/administrator/orders/reject/" + order.getPublicReference()))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/administrator/orders/delete/" + order.getPublicReference()))
                .andExpect(status().isNotFound());
        assertEquals(OrderStatus.PAID, orderRepository.findById(order.getId()).orElseThrow().getStatus());
    }

    @Test
    public void testRejectNotFound() throws Exception {
        mockMvc.perform(post("/administrator/orders/reject/not-found"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("error", "Order with reference not-found not found!"));
    }

    @Test
    public void testRejectAlreadyRejected() throws Exception {
        Order order = this.createOrder(this.createCustomer(), ImmutableList.of(this.createProduct()), OrderStatus.REJECTED, "tests");

        mockMvc.perform(post("/administrator/orders/reject/" + order.getPublicReference()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/orders/view/" + order.getPublicReference()))
                .andExpect(flash().attribute("error", "Not allowed to update status from REJECTED to REJECTED"));
    }

    @Test
    public void testApprove() throws Exception {
        Order order = this.createOrder(this.createCustomer(), ImmutableList.of(this.createProduct()), OrderStatus.RESERVATION, "tests");

        mockMvc.perform(post("/administrator/orders/approve/" + order.getPublicReference() + "/CASH"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/orders/view/" + order.getPublicReference()))
                .andExpect(flash().attributeExists("success"));
        assertEquals(OrderStatus.PAID, orderRepository.findById(order.getId()).orElseThrow().getStatus());
    }

    @Test
    public void testApproveNotFound() throws Exception {
        mockMvc.perform(post("/administrator/orders/approve/not-found/IDEAL"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("error", "Order with reference not-found not found!"));
    }

    @Test
    public void testApproveInvalidPaymentMethod() throws Exception {
        Order order = this.createOrder(this.createCustomer(), ImmutableList.of(this.createProduct()), OrderStatus.RESERVATION, "tests");

        mockMvc.perform(post("/administrator/orders/approve/" + order.getPublicReference() + "/INVALID"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    public void testResendConfirmationMail() throws Exception {
        Order order = this.createOrder(this.createCustomer(), ImmutableList.of(this.createProduct()), OrderStatus.RESERVATION, "tests");

        mockMvc.perform(post("/administrator/orders/resend-confirmation-mail/" + order.getPublicReference()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/orders/view/" + order.getPublicReference()))
                .andExpect(flash().attributeExists("success"))
                .andExpect(flash().attribute("success", "Order confirmation mail send!"));
    }

    @Test
    public void testResendConfirmationMailNotFound() throws Exception {
        this.createOrder(this.createCustomer(), ImmutableList.of(this.createProduct()), OrderStatus.RESERVATION, "tests");

        mockMvc.perform(post("/administrator/orders/resend-confirmation-mail/not-found"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/orders/view/not-found"))
                .andExpect(flash().attributeExists("error"))
                .andExpect(flash().attribute("error", "Order with reference not-found not found!"));
    }

}