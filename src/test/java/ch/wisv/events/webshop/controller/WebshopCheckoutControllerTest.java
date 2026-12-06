package ch.wisv.events.webshop.controller;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.event.EventStatus;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderProductDto;
import ch.wisv.events.core.model.order.OrderStatus;
import ch.wisv.events.core.model.product.Product;
import java.time.LocalDateTime;
import static org.junit.Assert.assertEquals;

import ch.wisv.events.core.util.VatRate;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class WebshopCheckoutControllerTest extends ControllerTest {
    @Test
    public void testCheckoutShoppingBasket() throws Exception {
        Product product = new Product("test", "test ticket", 1.33d, VatRate.VAT_HIGH, 100, LocalDateTime.now().minusHours(1), LocalDateTime.now().plusHours(1));
        productRepository.saveAndFlush(product);
        createEventSelling(EventStatus.PUBLISHED, product);

        mockMvc.perform(
                post("/checkout")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("products['" + product.getKey() + "']", "2")
                        .param("agreedGTC", "True")
                        .sessionAttr("orderProduct", new OrderProductDto()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/checkout/*"));

        Order order = orderRepository.findAll().get(0);

        assertEquals("events-webshop", order.getCreatedBy());
        assertEquals(OrderStatus.ANONYMOUS, order.getStatus());
    }

    @Test
    public void testCheckOutShoppingBasketNotAgreed() throws Exception {
        Product product = new Product("test", "test ticket", 1.33d, VatRate.VAT_HIGH, 100, LocalDateTime.now().minusHours(1), LocalDateTime.now().plusHours(1));
        productRepository.saveAndFlush(product);

        mockMvc.perform(
                        post("/checkout")
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("products['" + product.getKey() + "']", "2")
                                .sessionAttr("orderProduct", new OrderProductDto()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("error", "You have to agree with the General Terms and Conditions to proceed to checkout."));
    }
    @Test
    public void testCheckoutShoppingBasketEmptyBasket() throws Exception {
        mockMvc.perform(
                post("/checkout")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .sessionAttr("orderProduct", new OrderProductDto()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("error", "Shopping basket can not be empty!"));
    }

    @Test
    public void testCheckoutShoppingBasketExceedProductLimit() throws Exception {
        Product product = new Product("test", "test ticket", 1.33d, VatRate.VAT_HIGH, 2, LocalDateTime.now(), LocalDateTime.now());
        productRepository.saveAndFlush(product);

        Product product2 = new Product("test", "test ticket", 1.33d, VatRate.VAT_HIGH, null, LocalDateTime.now(), LocalDateTime.now());
        productRepository.saveAndFlush(product2);
        createEventSelling(EventStatus.PUBLISHED, product, product2);

        mockMvc.perform(
                post("/checkout")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("products['" + product2.getKey() + "']", "2")
                        .param("products['" + product.getKey() + "']", "3")
                        .param("agreedGTC", "True")
                        .sessionAttr("orderProduct", new OrderProductDto()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("error", "Product limit exceeded (max 2 tickets allowed)."));
    }

    @Test
    public void testCheckoutShoppingBasketExceedProductLimitEnforcingRightLimit() throws Exception {
        Product product = new Product("test", "test ticket", 1.33d, VatRate.VAT_HIGH, 2, LocalDateTime.now().minusHours(1), LocalDateTime.now().plusHours(1));
        productRepository.saveAndFlush(product);

        Product product2 = new Product("test", "test ticket", 1.33d, VatRate.VAT_HIGH, 10, LocalDateTime.now().minusHours(1), LocalDateTime.now().plusHours(1));
        productRepository.saveAndFlush(product2);
        createEventSelling(EventStatus.PUBLISHED, product, product2);

        mockMvc.perform(
                post("/checkout")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("products['" + product.getKey() + "']", "1")
                        .param("products['" + product2.getKey() + "']", "3")
                        .param("agreedGTC", "True")
                        .sessionAttr("orderProduct", new OrderProductDto()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/checkout/*"));
    }

    @Test
    public void testCheckoutShoppingBasketExceedEventLimit() throws Exception {
        Product product = new Product("test", "test ticket", 1.33d, VatRate.VAT_HIGH, 20, LocalDateTime.now(), LocalDateTime.now());
        productRepository.saveAndFlush(product);

        Event event = new Event(
                "title event",
                "description",
                "location",
                10,
                10,
                "",
                LocalDateTime.now().plusDays(1),
                LocalDateTime.now().plusDays(2),
                "short description"
        );
        event.setPublished(EventStatus.PUBLISHED);
        event.addProduct(product);
        eventService.create(event);

        mockMvc.perform(
                post("/checkout")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("products['" + product.getKey() + "']", "11")
                        .param("agreedGTC", "True")
                        .sessionAttr("orderProduct", new OrderProductDto()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("error", "Event limit exceeded (max 10 tickets allowed)."));
    }

    @Test
    public void testCheckoutShoppingBasketProductNotExists() throws Exception {
        mockMvc.perform(
                post("/checkout")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("products['123-345-567']", "2")
                        .param("agreedGTC", "True")
                        .sessionAttr("orderProduct", new OrderProductDto()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("error", "Product with key 123-345-567 not found!"));
    }

    @Test
    public void testCheckoutShoppingBasketLinkOnlyEvent() throws Exception {
        Product product = new Product("test", "test ticket", 1.33d, VatRate.VAT_HIGH, 100, LocalDateTime.now().minusHours(1), LocalDateTime.now().plusHours(1));
        productRepository.saveAndFlush(product);
        createEventSelling(EventStatus.UNLISTED, product);

        mockMvc.perform(
                post("/checkout")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("products['" + product.getKey() + "']", "1")
                        .param("agreedGTC", "True")
                        .sessionAttr("orderProduct", new OrderProductDto()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/checkout/*"));

        assertEquals(1, orderRepository.findAll().size());
    }

    @Test
    public void testCheckoutShoppingBasketNotPublishedEvent() throws Exception {
        assertCheckoutRefusedForEventStatus(EventStatus.NOT_PUBLISHED);
    }

    @Test
    public void testCheckoutShoppingBasketConceptEvent() throws Exception {
        assertCheckoutRefusedForEventStatus(EventStatus.CONCEPT);
    }

    @Test
    public void testCheckoutShoppingBasketProductWithoutEvent() throws Exception {
        Product product = new Product("Loose ticket", "test ticket", 1.33d, VatRate.VAT_HIGH, 100, LocalDateTime.now().minusHours(1), LocalDateTime.now().plusHours(1));
        productRepository.saveAndFlush(product);

        mockMvc.perform(
                post("/checkout")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("products['" + product.getKey() + "']", "1")
                        .param("agreedGTC", "True")
                        .sessionAttr("orderProduct", new OrderProductDto()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("error", "Loose ticket is not available"));

        assertEquals(0, orderRepository.findAll().size());
    }

    private void assertCheckoutRefusedForEventStatus(EventStatus eventStatus) throws Exception {
        Product product = new Product("Hidden ticket", "test ticket", 1.33d, VatRate.VAT_HIGH, 100, LocalDateTime.now().minusHours(1), LocalDateTime.now().plusHours(1));
        productRepository.saveAndFlush(product);
        createEventSelling(eventStatus, product);

        mockMvc.perform(
                post("/checkout")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("products['" + product.getKey() + "']", "1")
                        .param("agreedGTC", "True")
                        .sessionAttr("orderProduct", new OrderProductDto()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("error", "Hidden ticket is not available"));

        assertEquals(0, orderRepository.findAll().size());
    }

    private Event createEventSelling(EventStatus eventStatus, Product... products) throws Exception {
        Event event = new Event(
                "title event",
                "description",
                "location",
                10,
                null,
                "",
                LocalDateTime.now().plusDays(1),
                LocalDateTime.now().plusDays(2),
                "short description"
        );
        event.setPublished(eventStatus);
        for (Product product : products) {
            event.addProduct(product);
        }
        eventService.create(event);

        return event;
    }

    @Test
    public void testCheckoutOverview() throws Exception {
        Order order = new Order();
        orderRepository.saveAndFlush(order);

        mockMvc.perform(get("/checkout/" + order.getPublicReference()))
                .andExpect(status().isOk())
                .andExpect(view().name("webshop/checkout/index"))
                .andExpect(model().attribute("order", order));
    }

    @Test
    public void testCheckoutOverviewOrderNotSuitableForCheckout() throws Exception {
        Order order = new Order();
        order.setStatus(OrderStatus.PAID);
        orderRepository.saveAndFlush(order);

        mockMvc.perform(get("/checkout/" + order.getPublicReference()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("error", "Order with status PAID is not suitable for checkout"));
    }

    @Test
    public void testCheckoutOverviewOrderNotFound() throws Exception {
        Order order = new Order();

        mockMvc.perform(get("/checkout/" + order.getPublicReference()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("error", "Order with reference " + order.getPublicReference() + " not found!"));
    }

    @Test
    public void testCheckoutCancel() throws Exception {
        Order order = new Order();
        orderRepository.saveAndFlush(order);

        mockMvc.perform(get("/checkout/" + order.getPublicReference() + "/cancel"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("success", "Order has successfully been cancelled."));

        Order order1 = orderService.getByReference(order.getPublicReference());
        assertEquals(OrderStatus.CANCELLED, order1.getStatus());
    }

    @Test
    public void testCheckoutCancelOrderNotSuitableForCheckout() throws Exception {
        Order order = new Order();
        order.setStatus(OrderStatus.PAID);
        orderRepository.saveAndFlush(order);

        mockMvc.perform(get("/checkout/" + order.getPublicReference() + "/cancel"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("error", "Order with status PAID is not suitable for checkout"));
    }

    @Test
    public void testCheckoutCancelOrderNotFound() throws Exception {
        Order order = new Order();

        mockMvc.perform(get("/checkout/" + order.getPublicReference() + "/cancel"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("error", "Order with reference " + order.getPublicReference() + " not found!"));
    }
}