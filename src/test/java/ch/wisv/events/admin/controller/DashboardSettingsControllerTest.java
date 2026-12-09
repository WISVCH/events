package ch.wisv.events.admin.controller;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class,
        properties = {"mollie.apikey=test_SECRETMOLLIEKEY", "events.reminders.secret=SECRETREMINDERVALUE"})
@ActiveProfiles("test")
public class DashboardSettingsControllerTest extends ControllerTest {

    @Test
    public void testIndexLinksSettingsPagesAndShowsConfiguration() throws Exception {
        mockMvc.perform(get("/administrator/settings"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/administrator/committees")))
                .andExpect(content().string(containsString("/administrator/webhooks/")))
                .andExpect(content().string(containsString("/administrator/tasks/")))
                .andExpect(content().string(containsString("Administration costs")))
                .andExpect(content().string(containsString("Database version")));
    }

    @Test
    public void testIndexNeverShowsSecretValues() throws Exception {
        mockMvc.perform(get("/administrator/settings"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Test mode")))
                .andExpect(content().string(containsString("Unsubscribe secret set")))
                .andExpect(content().string(not(containsString("SECRETMOLLIEKEY"))))
                .andExpect(content().string(not(containsString("SECRETREMINDERVALUE"))));
    }
}
