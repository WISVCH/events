package ch.wisv.events.admin.controller;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.committee.Committee;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.repository.CommitteeRepository;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class)
@ActiveProfiles("test")
public class DashboardCommitteeControllerTest extends ControllerTest {

    @Autowired
    private CommitteeRepository committeeRepository;

    @Test
    public void testIndexListsDefaultCommittees() throws Exception {
        mockMvc.perform(get("/administrator/committees"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("PuzzlePieCie")))
                .andExpect(content().string(containsString("Symposiumcommissie")));
    }

    @Test
    public void testCreateStoresGroupNameInUpperCase() throws Exception {
        mockMvc.perform(post("/administrator/committees/create")
                        .param("name", " sportcie-test ")
                        .param("displayName", " SportCie "))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/committees"))
                .andExpect(flash().attributeExists("success"));

        Committee committee = committeeRepository.findById("SPORTCIE-TEST").orElseThrow();
        assertEquals("SportCie", committee.getDisplayName());
        assertTrue(committee.isActive());
    }

    @Test
    public void testCreateRejectsInvalidGroupName() throws Exception {
        mockMvc.perform(post("/administrator/committees/create")
                        .param("name", "<script>")
                        .param("displayName", "Bad"))
                .andExpect(redirectedUrl("/administrator/committees/create"))
                .andExpect(flash().attributeExists("error"));

        assertFalse(committeeRepository.existsById("<SCRIPT>"));
    }

    @Test
    public void testCreateRejectsExistingCommittee() throws Exception {
        mockMvc.perform(post("/administrator/committees/create")
                        .param("name", "beheer")
                        .param("displayName", "Another Beheer"))
                .andExpect(redirectedUrl("/administrator/committees/create"))
                .andExpect(flash().attributeExists("error"));

        assertEquals("Beheer", committeeRepository.findById("BEHEER").orElseThrow().getDisplayName());
    }

    @Test
    public void testCreateRequiresDisplayName() throws Exception {
        mockMvc.perform(post("/administrator/committees/create")
                        .param("name", "nonamecie")
                        .param("displayName", "  "))
                .andExpect(flash().attributeExists("error"));

        assertFalse(committeeRepository.existsById("NONAMECIE"));
    }

    @Test
    public void testEditRenamesAndDeactivates() throws Exception {
        mockMvc.perform(post("/administrator/committees/edit/DIENST2")
                        .param("displayName", "Dienst2 (old)"))
                .andExpect(redirectedUrl("/administrator/committees"));

        Committee committee = committeeRepository.findById("DIENST2").orElseThrow();
        assertEquals("Dienst2 (old)", committee.getDisplayName());
        assertFalse(committee.isActive());

        // An inactive committee is no longer offered for a new event.
        mockMvc.perform(get("/administrator/events/create"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("value=\"DIENST2\""))))
                .andExpect(content().string(containsString("value=\"BESTUUR\"")));
    }

    @Test
    public void testEditUnknownCommitteeRedirects() throws Exception {
        mockMvc.perform(get("/administrator/committees/edit/NOPE"))
                .andExpect(redirectedUrl("/administrator/committees"))
                .andExpect(flash().attributeExists("error"));
    }

    @Test
    public void testDeleteUnusedCommitteeRemovesMemberships() throws Exception {
        Customer customer = this.createCustomer();
        customer.setLdapGroups(new ArrayList<>(List.of("EIWEIW", "BEHEER")));
        customerRepository.saveAndFlush(customer);

        mockMvc.perform(post("/administrator/committees/delete/EIWEIW"))
                .andExpect(redirectedUrl("/administrator/committees"))
                .andExpect(flash().attributeExists("success"));

        assertFalse(committeeRepository.existsById("EIWEIW"));
        assertEquals(List.of("BEHEER"), customerRepository.findByKey(customer.getKey()).orElseThrow().getLdapGroups());
    }

    @Test
    public void testDeleteCommitteeWithEventsIsRefused() throws Exception {
        Event event = this.createEvent();
        assertEquals("BEHEER", event.getOrganizedBy());

        mockMvc.perform(post("/administrator/committees/delete/BEHEER"))
                .andExpect(redirectedUrl("/administrator/committees"))
                .andExpect(flash().attributeExists("error"));

        assertTrue(committeeRepository.existsById("BEHEER"));
    }

    @Test
    public void testDeleteIsPostOnly() throws Exception {
        mockMvc.perform(get("/administrator/committees/delete/EIWEIW"))
                .andExpect(status().isMethodNotAllowed());

        assertTrue(committeeRepository.existsById("EIWEIW"));
    }

    @Test
    public void testEventWithUnknownOrganizerIsRejected() throws Exception {
        Event event = this.createEvent();
        event.setOrganizedBy("NOPE");

        try {
            eventService.update(event);
            org.junit.Assert.fail("An unknown committee must be rejected");
        } catch (ch.wisv.events.core.exception.normal.EventInvalidException expected) {
            assertTrue(expected.getMessage().contains("committee"));
        }
    }
}
