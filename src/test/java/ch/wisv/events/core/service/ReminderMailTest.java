package ch.wisv.events.core.service;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.ticket.ReminderTicket;
import ch.wisv.events.core.service.auth.AuthenticationService;
import ch.wisv.events.core.service.mail.MailService;
import ch.wisv.events.core.service.mail.MailServiceImpl;
import com.google.common.collect.ImmutableList;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.time.LocalDateTime;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.util.ReflectionTestUtils;
import org.thymeleaf.spring6.SpringTemplateEngine;

/**
 * Renders the reminder mail with the real template engine and checks what is in it.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class ReminderMailTest extends ControllerTest {

    /** Mocked so this class shares its context with the other reminder tests. */
    @MockitoBean
    private MailService mailService;

    /** Mocked so this class shares its context with the other reminder tests. */
    @MockitoBean
    private AuthenticationService authenticationService;

    @Autowired
    private SpringTemplateEngine templateEngine;

    @Test
    public void testReminderMailContent() throws Exception {
        JavaMailSender mailSender = Mockito.mock(JavaMailSender.class);
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((Session) null));
        MailServiceImpl mail = new MailServiceImpl(mailSender, templateEngine, null);
        ReflectionTestUtils.setField(mail, "origin", "https://ch.tudelft.nl/events");

        Event event = new Event();
        event.setTitle("Symposium <script>alert(1)</script>");
        event.setLocation("Aula & Hall");
        event.setStart(LocalDateTime.of(2027, 3, 4, 19, 30));
        event.setEnding(LocalDateTime.of(2027, 3, 4, 23, 0));

        ReminderTicket entrance = new ReminderTicket(1, "customer-key", "Ada <b>", "ada@example.com", "Entrance", "t1");
        ReminderTicket dinner = new ReminderTicket(1, "customer-key", "Ada <b>", "ada@example.com", "Dinner", "t2");

        mail.sendEventReminder(event, ImmutableList.of(entrance, dinner), "to+k/en");

        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(sent.capture());
        MimeMessage message = sent.getValue();
        // Fills in the Content-Type headers of the parts.
        message.saveChanges();
        assertEquals("[CH Events] Reminder: Symposium <script>alert(1)</script>", message.getSubject());
        assertEquals("ada@example.com", ((InternetAddress) message.getAllRecipients()[0]).getAddress());

        String html = findHtml(message);
        assertThat(html, containsString("Symposium &lt;script&gt;alert(1)&lt;/script&gt;"));
        assertThat(html, not(containsString("<script>")));
        assertThat(html, containsString("Aula &amp; Hall"));
        assertThat(html, containsString("Ada &lt;b&gt;"));
        assertThat(html, containsString("Entrance"));
        assertThat(html, containsString("Dinner"));
        assertThat(html, containsString(ch.wisv.events.utils.Formats.FMT.dateTimeRange(event.getStart(), event.getEnding())));
        assertThat(html, containsString("href=\"https://ch.tudelft.nl/events/overview\""));
        assertThat(html, containsString(
                "href=\"https://ch.tudelft.nl/events/reminders/unsubscribe?c=customer-key&amp;t=to%2Bk%2Fen\""));
    }

    private static String findHtml(Part part) throws Exception {
        if (part.isMimeType("text/html")) {
            return (String) part.getContent();
        }
        if (part.getContent() instanceof Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                String html = findHtml(multipart.getBodyPart(i));
                if (html != null) {
                    return html;
                }
            }
        }
        return null;
    }
}
