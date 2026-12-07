package ch.wisv.events.sales.controller.stats;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderProduct;
import ch.wisv.events.core.model.order.OrderStatus;
import ch.wisv.events.core.model.product.Product;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


/**
 * SalesScanMainControllerTest.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class SalesStatsControllersTest extends ControllerTest {

    /**
     * Event used during testing
     */
    private Event event;

    /**
     * Order used during testing
     */
    private Order order;

    /**
     * Sets up the items
     */
    @Before
    public void localSetUp() {
        Customer customer = createCustomer();
        event = createEvent();
        Product product = createProduct();
        event.addProduct(product);
        List<Product> productList = new ArrayList<>();
        productList.add(product);
        order = createOrder(customer, productList, OrderStatus.PAID, "");
        OrderProduct orderProduct = createOrderProduct(product);
        order.addOrderProduct(orderProduct);
    }

    /**
     * teardown of testing setup
     */
    @After
    public void localTearDown() {
        event = null;
        order = null;
    }

    /**
     * Test stats event controller
     *
     * @throws Exception when exception
     */
    @Test
    public void eventsControllerTest() throws Exception {
        Event event = createEvent();
        mockMvc.perform(get("/sales/stats/event/" + event.getKey()))
            .andExpect(status().isOk())
            .andExpect(view().name("sales/stats/event/index"))
            .andExpect(model().attributeExists("event", "moneyEarned", "ticketsSold", "orders"));
    }

    @Test
    public void eventsControllerListsNewestOrdersFirst() throws Exception {
        Event event = createEvent();
        Product product = createProduct();
        event.addProduct(product);
        productRepository.saveAndFlush(product);
        Customer customer = this.order.getOwner();
        Order older = createOrder(customer, List.of(product), OrderStatus.PAID, "");
        older.setCreatedAt(LocalDateTime.now().minusDays(2));
        orderRepository.saveAndFlush(older);
        Order newer = createOrder(customer, List.of(product), OrderStatus.PAID, "");
        newer.setCreatedAt(LocalDateTime.now().minusDays(1));
        orderRepository.saveAndFlush(newer);

        MvcResult result = mockMvc.perform(get("/sales/stats/event/" + event.getKey()))
            .andExpect(status().isOk())
            .andReturn();

        @SuppressWarnings("unchecked")
        List<Order> orders = (List<Order>) result.getModelAndView().getModel().get("orders");
        assertEquals(List.of(newer.getId(), older.getId()), orders.stream().map(Order::getId).toList());
    }

    /**
     * The orders on the stats page are the orders containing a product of the event, listed once per order line
     * with such a product.
     *
     * @throws Exception when exception
     */
    @Test
    public void eventsControllerListsOrdersPerEventProduct() throws Exception {
        Event event = createEvent();
        Product first = createProduct();
        Product second = createProduct();
        event.addProduct(first);
        event.addProduct(second);
        productRepository.saveAndFlush(first);
        productRepository.saveAndFlush(second);

        Customer customer = this.order.getOwner();
        Order both = createOrder(customer, List.of(first, second), OrderStatus.PAID, "");
        Order onlyFirst = createOrder(customer, List.of(first), OrderStatus.PAID, "");
        Order otherEvent = createOrder(customer, List.of(createProduct()), OrderStatus.PAID, "");

        MvcResult result = mockMvc.perform(get("/sales/stats/event/" + event.getKey()))
            .andExpect(status().isOk())
            .andReturn();

        @SuppressWarnings("unchecked")
        List<Order> orders = (List<Order>) result.getModelAndView().getModel().get("orders");
        List<Integer> ids = orders.stream().map(Order::getId).sorted().toList();
        assertEquals(List.of(both.getId(), both.getId(), onlyFirst.getId()).stream().sorted().toList(), ids);
        assertFalse(ids.contains(otherEvent.getId()));
    }

    /**
     * Test stats event listings page
     *
     * @throws Exception when exception
     */
    @Test
    public void mainControllerTest() throws Exception {
        mockMvc.perform(get("/sales/stats/"))
            .andExpect(status().isOk())
            .andExpect(view().name("sales/stats/index"))
            .andExpect(model().attributeExists("events"));
    }

    /**
     * Test stats product controller
     *
     * @throws Exception when exception
     */
    @Test
    public void productControllerTest() throws Exception {
        Event event = createEvent();

        mockMvc.perform(get("/sales/stats/products/" + event.getKey()))
            .andExpect(status().isOk())
            .andExpect(view().name("sales/stats/products/index"))
            .andExpect(model().attributeExists("products"))
            .andExpect(model().attribute("products", is(event.getProducts())));
    }

    /**
     * Tests the event not found redirect
     *
     * @throws Exception when exception
     */
    @Test
    public void eventNotFoundRedirectTest() throws Exception {
        mockMvc.perform(get("/sales/stats/event/____"))
            .andExpect(status().isFound())
            .andExpect(view().name("redirect:/sales/stats"));
    }
}
