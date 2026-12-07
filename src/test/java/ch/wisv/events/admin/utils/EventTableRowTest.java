package ch.wisv.events.admin.utils;

import java.time.LocalDateTime;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class EventTableRowTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 14, 0);

    @Test
    public void runningEventIsNow() {
        assertEquals("Now", EventTableRow.timing(NOW.minusHours(1), NOW.plusHours(1), NOW));
        assertEquals("Now", EventTableRow.timing(NOW, NOW.plusHours(1), NOW));
    }

    @Test
    public void eventLaterTodayIsToday() {
        assertEquals("Today", EventTableRow.timing(NOW.plusHours(5), NOW.plusHours(7), NOW));
    }

    @Test
    public void eventInTheNextSevenDaysIsWithinAWeek() {
        assertEquals("Within a week", EventTableRow.timing(NOW.plusDays(1), NOW.plusDays(1).plusHours(2), NOW));
        assertEquals("Within a week", EventTableRow.timing(NOW.plusDays(7).minusMinutes(1), NOW.plusDays(8), NOW));
    }

    @Test
    public void laterAndEndedEventsHaveNoLabel() {
        assertEquals("", EventTableRow.timing(NOW.plusDays(7), NOW.plusDays(8), NOW));
        assertEquals("", EventTableRow.timing(NOW.minusDays(1), NOW.minusDays(1).plusHours(2), NOW));
        assertEquals("", EventTableRow.timing(null, null, NOW));
    }
}
