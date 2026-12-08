package ch.wisv.events.admin.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import org.junit.Test;

public class DashboardIndexChangeTest {

    @Test
    public void testChangeIsInPercent() {
        assertEquals(69.2, DashboardIndexController.calculateChangePercentage(13, 22), 0.0001);
        assertEquals(-50.0, DashboardIndexController.calculateChangePercentage(10, 5), 0.0001);
        assertEquals(0.0, DashboardIndexController.calculateChangePercentage(4, 4), 0.0001);
    }

    @Test
    public void testNoChangeWithoutPreviousValue() {
        // Dividing by zero used to show 9223372036854775807% on the dashboard.
        assertNull(DashboardIndexController.calculateChangePercentage(0, 5));
    }
}
