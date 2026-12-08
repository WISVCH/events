package ch.wisv.events.webshop.controller;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.service.auth.AuthenticationService;
import ch.wisv.events.core.service.mail.MailService;
import ch.wisv.events.core.service.reminder.EventReminderService;
import java.util.UUID;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.mockito.Mockito.when;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Tests of the reminder opt-out: the unsubscribe link of the mail and the toggle on the overview page.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class WebshopReminderControllerTest extends ControllerTest {

    /** MailService, mocked here too so this class shares its context with the reminder service test. */
    @MockitoBean
    private MailService mailService;

    @MockitoBean
    private AuthenticationService authenticationService;

    @Autowired
    private EventReminderService eventReminderService;

    private Customer customer;

    @Before
    public void createReminderCustomer() {
        String id = UUID.randomUUID().toString();
        this.customer = customerRepository.saveAndFlush(new Customer("sub-" + id, "Reminder user", id + "@example.com", null));
    }

    @Test
    public void testUnsubscribeLinkShowsConfirmation() throws Exception {
        String token = eventReminderService.createUnsubscribeToken(customer.getKey());

        mockMvc.perform(get("/reminders/unsubscribe").param("c", customer.getKey()).param("t", token))
                .andExpect(status().isOk())
                .andExpect(view().name("webshop/reminders/unsubscribe"))
                .andExpect(model().attribute("state", "confirm"))
                .andExpect(content().string(containsString("action=\"/reminders/unsubscribe\" method=\"POST\"")))
                .andExpect(content().string(containsString("value=\"" + token + "\"")))
                .andExpect(content().string(not(containsString(customer.getEmail()))))
                .andExpect(content().string(not(containsString(customer.getName()))));

        // Opening the link does not unsubscribe: only the POST does.
        assertFalse(this.reloadCustomer().isReminderOptOut());
    }

    @Test
    public void testUnsubscribePostSetsOptOut() throws Exception {
        String token = eventReminderService.createUnsubscribeToken(customer.getKey());

        mockMvc.perform(post("/reminders/unsubscribe").param("c", customer.getKey()).param("t", token))
                .andExpect(status().isOk())
                .andExpect(view().name("webshop/reminders/unsubscribe"))
                .andExpect(model().attribute("state", "done"));

        assertTrue(this.reloadCustomer().isReminderOptOut());
    }

    @Test
    public void testUnsubscribeBadTokenIsRejected() throws Exception {
        String otherToken = eventReminderService.createUnsubscribeToken(UUID.randomUUID().toString());

        mockMvc.perform(get("/reminders/unsubscribe").param("c", customer.getKey()).param("t", otherToken))
                .andExpect(status().isBadRequest())
                .andExpect(model().attribute("state", "invalid"))
                .andExpect(content().string(not(containsString("method=\"POST\""))));

        mockMvc.perform(post("/reminders/unsubscribe").param("c", customer.getKey()).param("t", otherToken))
                .andExpect(status().isBadRequest())
                .andExpect(model().attribute("state", "invalid"));

        mockMvc.perform(post("/reminders/unsubscribe").param("c", customer.getKey()))
                .andExpect(status().isBadRequest())
                .andExpect(model().attribute("state", "invalid"));

        assertFalse(this.reloadCustomer().isReminderOptOut());
    }

    @Test
    public void testUnsubscribeUnknownCustomerLooksTheSame() throws Exception {
        String key = UUID.randomUUID().toString();
        String token = eventReminderService.createUnsubscribeToken(key);

        mockMvc.perform(post("/reminders/unsubscribe").param("c", key).param("t", token))
                .andExpect(status().isOk())
                .andExpect(model().attribute("state", "done"));
    }

    @Test
    public void testOverviewShowsReminderToggle() throws Exception {
        when(authenticationService.getCurrentCustomer()).thenReturn(customer);

        mockMvc.perform(get("/overview"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("action=\"/overview/reminders\" method=\"POST\"")))
                .andExpect(content().string(containsString("name=\"optOut\" value=\"true\"")))
                .andExpect(content().string(containsString("Turn reminders off")));
    }

    @Test
    public void testOverviewToggleOptsOutAndBackIn() throws Exception {
        when(authenticationService.getCurrentCustomer()).thenReturn(customer);

        mockMvc.perform(post("/overview/reminders").param("optOut", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/overview"))
                .andExpect(flash().attribute("success", "You will no longer get reminder mails before events."));
        assertTrue(this.reloadCustomer().isReminderOptOut());

        mockMvc.perform(get("/overview"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"optOut\" value=\"false\"")))
                .andExpect(content().string(containsString("Turn reminders on")));

        mockMvc.perform(post("/overview/reminders").param("optOut", "false"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/overview"));
        assertFalse(this.reloadCustomer().isReminderOptOut());
    }

    @Test
    public void testOverviewToggleIsPostOnly() throws Exception {
        when(authenticationService.getCurrentCustomer()).thenReturn(customer);

        mockMvc.perform(get("/overview/reminders").param("optOut", "true"))
                .andExpect(status().isMethodNotAllowed());
        assertFalse(this.reloadCustomer().isReminderOptOut());
    }

    private Customer reloadCustomer() {
        return customerRepository.findByKey(customer.getKey()).orElseThrow();
    }
}
