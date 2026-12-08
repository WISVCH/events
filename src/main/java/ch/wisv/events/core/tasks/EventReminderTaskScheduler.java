package ch.wisv.events.core.tasks;

import ch.wisv.events.core.service.reminder.EventReminderService;
import java.time.LocalDateTime;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * EventReminderTaskScheduler class: sends the reminder mails of events whose reminder is due.
 */
@Component
@Slf4j
public class EventReminderTaskScheduler {

    /** Reminder task interval in milliseconds (15 minutes). */
    private static final long REMINDER_TASK_INTERVAL_MS = 15 * 60 * 1000L;

    /** Delay after startup before the first run in milliseconds (1 minute). */
    private static final long REMINDER_TASK_INITIAL_DELAY_MS = 60 * 1000L;

    /** EventReminderService. */
    private final EventReminderService eventReminderService;

    /**
     * EventReminderTaskScheduler constructor.
     *
     * @param eventReminderService of type EventReminderService
     */
    public EventReminderTaskScheduler(EventReminderService eventReminderService) {
        this.eventReminderService = eventReminderService;
    }

    /**
     * Send the reminders that are due.
     */
    @Scheduled(fixedRate = REMINDER_TASK_INTERVAL_MS, initialDelay = REMINDER_TASK_INITIAL_DELAY_MS)
    public void sendRemindersTask() {
        try {
            eventReminderService.sendDueReminders(LocalDateTime.now());
        } catch (RuntimeException e) {
            log.error("Sending event reminders failed", e);
        }
    }
}
