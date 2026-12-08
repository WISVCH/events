package ch.wisv.events.webshop.controller;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.event.EventStatus;
import ch.wisv.events.core.model.product.Product;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class WebshopIndexControllerTest extends ControllerTest {

    private static final String NOINDEX = "name=\"robots\" content=\"noindex\"";

    @Test
    public void testIndex() throws Exception {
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
        Product product = new Product();
        product.setSellStart(LocalDateTime.now().minusDays(2));
        product.setSellEnd(LocalDateTime.now().plusHours(1));
        productRepository.saveAndFlush(product);

        event.setProducts(Collections.singletonList(product));
        event.setPublished(EventStatus.PUBLISHED);
        eventRepository.saveAndFlush(event);

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("webshop/index"))
                .andExpect(model().attribute("orderProduct", hasProperty("products", is(new HashMap<String, Long>()))))
                .andExpect(model().attribute("events", hasSize(1)))
                .andExpect(model().attribute("events", hasItem(hasProperty("key", is(event.getKey())))))
                .andExpect(content().string(containsString("action=\"/checkout\"")));
    }

    @Test
    public void testIndexNoEvents() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("webshop/index"))
                .andExpect(model().attribute("orderProduct", hasProperty("products", is(new HashMap<String, Long>()))))
                .andExpect(model().attribute("events", hasSize(0)))
                .andExpect(content().string(containsString("action=\"/checkout\"")));
    }

    @Test
    public void testIndexSoldOutProduct() throws Exception {
        Event event = new Event(
                "Event",
                "With sold out products",
                "location",
                10,
                100,
                "",
                LocalDateTime.now().plusDays(1),
                LocalDateTime.now().plusDays(2),
                "Event Description"
        );
        Product product = new Product();
        product.setSellStart(LocalDateTime.now().minusDays(2));
        product.setSellEnd(LocalDateTime.now().plusHours(1));
        product.setSold(10);
        product.setMaxSold(10);
        productRepository.saveAndFlush(product);

        event.setProducts(Collections.singletonList(product));
        event.setPublished(EventStatus.PUBLISHED);
        eventRepository.saveAndFlush(event);

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("webshop/index"))
                .andExpect(model().attribute("orderProduct", hasProperty("products", is(new HashMap<String, Long>()))))
                .andExpect(model().attribute("events", hasSize(1)))
                .andExpect(model().attribute("events", hasItem(hasProperty("key", is(event.getKey())))))
                .andExpect(content().string(containsString("Sold out")));
    }

    @Test
    public void testIndexSoldOutEvent() throws Exception {
        Event event = new Event(
                "Sold Out Event",
                "Sold out..",
                "location",
                13,
                13,
                "",
                LocalDateTime.now().plusDays(1),
                LocalDateTime.now().plusDays(2),
                "Sold Out Event Description"
        );
        Product product = new Product();
        product.setSellStart(LocalDateTime.now().minusDays(2));
        product.setSellEnd(LocalDateTime.now().plusHours(1));
        product.setSold(10);
        product.setMaxSold(100);
        productRepository.saveAndFlush(product);

        Product product2 = new Product();
        product2.setSellStart(LocalDateTime.now().minusDays(2));
        product2.setSellEnd(LocalDateTime.now().plusHours(1));
        product2.setSold(3);
        product2.setMaxSold(30);
        productRepository.saveAndFlush(product2);

        event.setProducts(Arrays.asList(product, product2));
        event.setPublished(EventStatus.PUBLISHED);
        eventRepository.saveAndFlush(event);

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("webshop/index"))
                .andExpect(model().attribute("orderProduct", hasProperty("products", is(new HashMap<String, Long>()))))
                .andExpect(model().attribute("events", hasSize(1)))
                .andExpect(model().attribute("events", hasItem(hasProperty("key", is(event.getKey())))))
                .andExpect(content().string(containsString("Sold out")));
    }

    @Test
    public void testEventPageShowsSafeDescription() throws Exception {
        Event event = new Event(
                "Golf",
                "<p><strong>Ready to golf?</strong></p><script>alert('x')</script><p onclick=\"alert('y')\">Bring a coat</p>",
                "location",
                10,
                10,
                "",
                LocalDateTime.now().plusDays(1),
                LocalDateTime.now().plusDays(2),
                "short description"
        );
        event.setPublished(EventStatus.PUBLISHED);
        eventRepository.saveAndFlush(event);

        mockMvc.perform(get("/" + event.getKey()))
                .andExpect(status().isOk())
                .andExpect(view().name("webshop/event"))
                .andExpect(content().string(containsString("<strong>Ready to golf?</strong>")))
                .andExpect(content().string(containsString("Bring a coat")))
                .andExpect(content().string(not(containsString("alert("))));
    }

    @Test
    public void testIndexHidesLinkOnlyEvent() throws Exception {
        createEventOnSale(EventStatus.UNLISTED);

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("events", hasSize(0)));
    }

    @Test
    public void testEventPageLinkOnly() throws Exception {
        Event event = createEventOnSale(EventStatus.UNLISTED);

        mockMvc.perform(get("/" + event.getKey()))
                .andExpect(status().isOk())
                .andExpect(view().name("webshop/event"))
                .andExpect(model().attribute("event", hasProperty("products", hasSize(1))));
    }

    @Test
    public void testEventPageNotPublished() throws Exception {
        assertEventPageNotAvailable(createEventOnSale(EventStatus.NOT_PUBLISHED).getKey());
    }

    @Test
    public void testEventPageConcept() throws Exception {
        assertEventPageNotAvailable(createEventOnSale(EventStatus.CONCEPT).getKey());
    }

    @Test
    public void testEventPageNotFound() throws Exception {
        assertEventPageNotAvailable("does-not-exist");
    }

    @Test
    public void testEventPagePublishedIsIndexable() throws Exception {
        Event event = createEventOnSale(EventStatus.PUBLISHED);

        mockMvc.perform(get("/" + event.getKey()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("preview", false))
                .andExpect(content().string(not(containsString(NOINDEX))));
    }

    @Test
    public void testEventPageLinkOnlyIsNotIndexed() throws Exception {
        Event event = createEventOnSale(EventStatus.UNLISTED);

        mockMvc.perform(get("/" + event.getKey()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("preview", false))
                .andExpect(content().string(containsString(NOINDEX)))
                .andExpect(content().string(containsString("btn-shopping-basket")));
    }

    @Test
    public void testEventPageNotPublishedPreviewForAdmin() throws Exception {
        Event event = createEventOnSale(EventStatus.NOT_PUBLISHED);

        asUserWithRole("ROLE_ADMIN", () -> mockMvc.perform(get("/" + event.getKey()))
                .andExpect(status().isOk())
                .andExpect(view().name("webshop/event"))
                .andExpect(model().attribute("preview", true))
                .andExpect(content().string(containsString("Preview for admins.")))
                .andExpect(content().string(containsString(NOINDEX)))
                .andExpect(content().string(not(containsString("btn-shopping-basket")))));
    }

    @Test
    public void testEventPageConceptPreviewForAdmin() throws Exception {
        Event event = createEventOnSale(EventStatus.CONCEPT);

        asUserWithRole("ROLE_ADMIN", () -> mockMvc.perform(get("/" + event.getKey()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("preview", true)));
    }

    @Test
    public void testEventPageNotPublishedNoPreviewForOtherUsers() throws Exception {
        Event event = createEventOnSale(EventStatus.NOT_PUBLISHED);

        asUserWithRole("ROLE_COMMITTEE", () -> assertEventPageNotAvailable(event.getKey()));
    }

    /** Runs a request as a logged-in user with the given role. Tests run without the security filter chain. */
    private void asUserWithRole(String role, ThrowingRunnable request) throws Exception {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "user", "n/a", List.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority(role))));
        try {
            request.run();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    private void assertEventPageNotAvailable(String key) throws Exception {
        mockMvc.perform(get("/" + key))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("error", "This event does not exist or is not available."));
    }

    private Event createEventOnSale(EventStatus eventStatus) {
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
        Product product = new Product();
        product.setSellStart(LocalDateTime.now().minusDays(2));
        product.setSellEnd(LocalDateTime.now().plusHours(1));
        productRepository.saveAndFlush(product);

        event.setProducts(Collections.singletonList(product));
        event.setPublished(eventStatus);
        eventRepository.saveAndFlush(event);

        return event;
    }
}
