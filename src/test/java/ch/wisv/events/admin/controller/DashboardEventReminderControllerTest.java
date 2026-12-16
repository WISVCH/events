package ch.wisv.events.admin.controller;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.event.Event;
import java.time.LocalDateTime;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The reminder setting on the admin event form.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class)
@ActiveProfiles("test")
public class DashboardEventReminderControllerTest extends ControllerTest {

    @Test
    public void testCreateGetDefaultsToNoReminder() throws Exception {
        mockMvc.perform(get("/administrator/events/create"))
                .andExpect(status().is2xxSuccessful())
                // No hours option is selected, so the browser shows the first option: No reminder.
                .andExpect(content().string(containsString("<option value=\"\">No reminder</option>")))
                .andExpect(content().string(containsString("<option value=\"2\">2 hours before</option>")))
                .andExpect(content().string(containsString("<option value=\"6\">6 hours before</option>")))
                .andExpect(content().string(containsString("<option value=\"24\">24 hours before</option>")))
                .andExpect(content().string(containsString("<option value=\"48\">48 hours before</option>")));
    }

    @Test
    public void testCreatePostSavesReminderHoursBefore() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/create/")
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Reminder event")
                                .param("shortDescription", "Short description")
                                .param("description", "Description")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("reminderHoursBefore", "6")
                                // Never taken from the form.
                                .param("reminderSentAt", "2018-01-01T09:00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events"));

        Event created = eventRepository.findAll().stream()
                .filter(event -> event.getTitle().equals("Reminder event"))
                .findFirst().orElseThrow();
        assertEquals(Integer.valueOf(6), created.getReminderHoursBefore());
        assertNull(created.getReminderSentAt());
    }

    @Test
    public void testEditPostSavesReminderHoursBefore() throws Exception {
        Event event = this.createEvent();
        LocalDateTime sentAt = LocalDateTime.of(2017, 12, 31, 10, 0);
        event.setReminderSentAt(sentAt);
        eventRepository.saveAndFlush(event);

        this.postEditFormWithReminder(event, "48");
        assertEquals(Integer.valueOf(48), eventService.getByKey(event.getKey()).getReminderHoursBefore());

        mockMvc.perform(get("/administrator/events/edit/" + event.getKey()))
                .andExpect(status().is2xxSuccessful())
                .andExpect(content().string(containsString("<option value=\"48\" selected=\"selected\">48 hours before</option>")));

        // "No reminder" posts an empty value.
        this.postEditFormWithReminder(event, "");
        Event updated = eventService.getByKey(event.getKey());
        assertNull(updated.getReminderHoursBefore());
        // The moment the reminder was sent is kept: the form does not manage it.
        assertEquals(sentAt, updated.getReminderSentAt());
    }

    @Test
    public void testEditPostRejectsUnofferedReminder() throws Exception {
        Event event = this.createEvent();

        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/edit/" + event.getKey())
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Symposium")
                                .param("shortDescription", "Short description of Symposium")
                                .param("description", "Description of Symposium")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("reminderHoursBefore", "-5"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/edit/" + event.getKey()))
                .andExpect(flash().attribute("error", "Reminder should be one of the offered options."));
    }

    private void postEditFormWithReminder(Event event, String reminderHoursBefore) throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.multipart("/administrator/events/edit/" + event.getKey())
                                .file(new MockMultipartFile("file", "orig", null, new byte[0]))
                                .param("title", "Symposium")
                                .param("shortDescription", "Short description of Symposium")
                                .param("description", "Description of Symposium")
                                .param("start", "2018-01-01T10:00")
                                .param("ending", "2018-01-01T11:00")
                                .param("target", "100")
                                .param("reminderHoursBefore", reminderHoursBefore)
                                .param("reminderSentAt", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/events/view/" + event.getKey()))
                .andExpect(flash().attribute("success", "Event changes saved!"));
    }
}
