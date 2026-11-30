package ch.wisv.events.webshop.controller;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderStatus;
import ch.wisv.events.core.model.product.Product;
import java.util.ArrayList;
import java.util.List;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class WebshopCustomerControllerTest extends ControllerTest {

    /**
     * Customer options tests
     */
    @Test
    public void testCustomerOptions() throws Exception {
        Order order = this.createOrder(null, new ArrayList<>(), OrderStatus.ANONYMOUS, "events-webshop");

        mockMvc.perform(get("/checkout/" + order.getPublicReference() + "/customer"))
                .andExpect(status().isOk())
                .andExpect(view().name("webshop/checkout/customer"))
                .andExpect(model().attribute("order", order))
                .andExpect(content().string(containsString("href=\"/checkout/" + order.getPublicReference() + "/customer/chconnect\"")))
                .andExpect(content().string(containsString("href=\"/checkout/" + order.getPublicReference() + "/customer/guest\"")));
    }

    @Test
    public void testCustomerOptionsNotAnonymous() throws Exception {
        Order order = this.createOrder(null, new ArrayList<>(), OrderStatus.ASSIGNED, "events-webshop");

        mockMvc.perform(get("/checkout/" + order.getPublicReference() + "/customer"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/checkout/" + order.getPublicReference() + "/payment"));
    }

    @Test
    public void testCustomerOptionsNotSuitable() throws Exception {
        Order order = this.createOrder(null, new ArrayList<>(), OrderStatus.PAID, "events-webshop");

        mockMvc.perform(get("/checkout/" + order.getPublicReference() + "/customer"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("error", "Order with status PAID is not suitable for checkout"));
    }

    @Test
    public void testCustomerGuestOptionsAssigned() throws Exception {
        Order order = this.createOrder(null, new ArrayList<>(), OrderStatus.ASSIGNED, "events-webshop");

        mockMvc.perform(get("/checkout/" + order.getPublicReference() + "/customer"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/checkout/" + order.getPublicReference() + "/payment"));
    }

    /**
     * GET Customer guest tests
     */
    @Test
    public void testCustomerGuest() throws Exception {
        Order order = this.createOrder(null, new ArrayList<>(), OrderStatus.ANONYMOUS, "events-webshop");

        mockMvc.perform(get("/checkout/" + order.getPublicReference() + "/customer/guest"))
                .andExpect(status().isOk())
                .andExpect(view().name("webshop/checkout/create"))
                .andExpect(model().attribute("order", order))
                .andExpect(model().attribute("customer", instanceOf(Customer.class)))
                .andExpect(content().string(containsString("action=\"/checkout/" + order.getPublicReference() + "/customer/guest\"")));
    }

    @Test
    public void testCustomerGuestOrderAssigned() throws Exception {
        Order order = this.createOrder(null, new ArrayList<>(), OrderStatus.ASSIGNED, "events-webshop");

        mockMvc.perform(get("/checkout/" + order.getPublicReference() + "/customer/guest"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/checkout/" + order.getPublicReference() + "/payment"));
    }

    @Test
    public void testCustomerGuestOrderNotFound() throws Exception {
        mockMvc.perform(get("/checkout/12345-3456-5678/customer/guest"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("error", "Order with reference 12345-3456-5678 not found!"));
    }

    /**
     * POST Customer guest tests
     */
    @Test
    public void testPostCustomerGuest() throws Exception {
        Order order = this.createOrder(null, new ArrayList<>(), OrderStatus.ANONYMOUS, "events-webshop");

        mockMvc.perform(post("/checkout/" + order.getPublicReference() + "/customer/guest")
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("name", "Test Username")
                                .param("email", "email@ch.tudelft.nl")
                                .sessionAttr("customer", new Customer()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/checkout/" + order.getPublicReference() + "/payment"));
    }

    @Test
    public void testPostCustomerGuestMissingName() throws Exception {
        Order order = this.createOrder(null, new ArrayList<>(), OrderStatus.ANONYMOUS, "events-webshop");

        mockMvc.perform(post("/checkout/" + order.getPublicReference() + "/customer/guest")
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("email", "email@ch.tudelft.nl")
                                .sessionAttr("customer", new Customer()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/checkout/" + order.getPublicReference() + "/customer/guest"));
    }

    @Test
    public void testPostCustomerGuestMissingEmail() throws Exception {
        Order order = this.createOrder(null, new ArrayList<>(), OrderStatus.PAID, "events-webshop");

        mockMvc.perform(post("/checkout/" + order.getPublicReference() + "/customer/guest")
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("name", "Test Username")
                                .param("email", "email@ch.tudelft.nl")
                                .sessionAttr("customer", new Customer()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));
    }

    @Test
    public void testPostCustomerGuestOnlyBindsNameAndEmail() throws Exception {
        Order order = this.createOrder(null, new ArrayList<>(), OrderStatus.ANONYMOUS, "events-webshop");

        mockMvc.perform(post("/checkout/" + order.getPublicReference() + "/customer/guest")
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("name", "Guest")
                                .param("email", "guest@example.com")
                                .param("verifiedChMember", "true")
                                .param("ldapGroups", "BEHEER")
                                .param("sub", "WISVCH.9999")
                                .param("rfidToken", "RF999"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/checkout/" + order.getPublicReference() + "/payment"));

        Customer guest = customerRepository.findByEmailIgnoreCase("guest@example.com").orElseThrow();
        assertEquals("Guest", guest.getName());
        assertFalse(guest.isVerifiedChMember());
        assertTrue(guest.getLdapGroups().isEmpty());
        assertNull(guest.getSub());
        assertNull(guest.getRfidToken());
    }

    @Test
    public void testPostCustomerGuestChOnlyRequiresLogin() throws Exception {
        // A verified member exists; typing their e-mail address as a guest must not be enough to buy CH only products.
        Customer member = this.createCustomer();
        member.setVerifiedChMember(true);
        customerRepository.saveAndFlush(member);
        Order order = this.createChOnlyOrder();

        mockMvc.perform(post("/checkout/" + order.getPublicReference() + "/customer/guest")
                                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                                .param("name", "Somebody")
                                .param("email", member.getEmail()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/checkout/" + order.getPublicReference() + "/customer"))
                .andExpect(flash().attribute("error", WebshopCustomerController.ERROR_CH_ONLY_REQUIRES_LOGIN));

        Order after = orderRepository.findById(order.getId()).orElseThrow();
        assertNull(after.getOwner());
        assertEquals(OrderStatus.ANONYMOUS, after.getStatus());
    }

    @Test
    public void testCustomerGuestChOnlyRedirectsToLogin() throws Exception {
        Order order = this.createChOnlyOrder();

        mockMvc.perform(get("/checkout/" + order.getPublicReference() + "/customer/guest"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/checkout/" + order.getPublicReference() + "/customer"))
                .andExpect(flash().attribute("error", WebshopCustomerController.ERROR_CH_ONLY_REQUIRES_LOGIN));
    }

    @Test
    public void testCustomerOptionsChOnlyHidesGuestCheckout() throws Exception {
        Order order = this.createChOnlyOrder();

        mockMvc.perform(get("/checkout/" + order.getPublicReference() + "/customer"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(
                        "href=\"/checkout/" + order.getPublicReference() + "/customer/guest\""))));
    }

    private Order createChOnlyOrder() {
        Product product = this.createProduct();
        product.setChOnly(true);
        productRepository.saveAndFlush(product);
        List<Product> products = new ArrayList<>();
        products.add(product);

        return this.createOrder(null, products, OrderStatus.ANONYMOUS, "events-webshop");
    }
}
