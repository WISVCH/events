package ch.wisv.events.core.tasks;

import ch.wisv.events.MockitoTest;
import ch.wisv.events.core.service.reminder.EventReminderService;
import java.time.LocalDateTime;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import static org.junit.Assert.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * EventReminderTaskScheduler test.
 */
public class EventReminderTaskSchedulerTest extends MockitoTest {

    @Mock
    private EventReminderService eventReminderService;

    private EventReminderTaskScheduler scheduler;

    @Before
    public void setUp() {
        this.scheduler = new EventReminderTaskScheduler(eventReminderService);
    }

    @Test
    public void testSendRemindersTaskUsesCurrentTime() {
        LocalDateTime earliest = LocalDateTime.now();
        scheduler.sendRemindersTask();
        LocalDateTime latest = LocalDateTime.now();

        ArgumentCaptor<LocalDateTime> now = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(eventReminderService).sendDueReminders(now.capture());
        assertFalse(now.getValue().isBefore(earliest));
        assertFalse(now.getValue().isAfter(latest));
    }

    @Test
    public void testSendRemindersTaskSurvivesFailure() {
        when(eventReminderService.sendDueReminders(any(LocalDateTime.class))).thenThrow(new IllegalStateException("db down"));

        scheduler.sendRemindersTask();
        scheduler.sendRemindersTask();

        verify(eventReminderService, times(2)).sendDueReminders(any(LocalDateTime.class));
    }
}
