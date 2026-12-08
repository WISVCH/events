package ch.wisv.events.utils;

import static ch.wisv.events.utils.Formats.FMT;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.product.Product;
import static org.junit.Assert.assertEquals;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.Test;

public class FormatsTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 7, 17, 0);

    @Test
    public void testDates() {
        assertEquals("7 Dec 2026", FMT.date(START));
        assertEquals("7 Dec 2026", FMT.date(LocalDate.of(2026, 12, 7)));
        assertEquals("Mon 7 Dec 2026, 17:00", FMT.dateTime(START));
        assertEquals("30 Nov 2026, 12:59:22", FMT.timestamp(LocalDateTime.of(2026, 11, 30, 12, 59, 22, 76462000)));
        assertEquals("", FMT.dateTime(null));
    }

    @Test
    public void testDateTimeRange() {
        assertEquals("Mon 7 Dec 2026, 17:00–22:00", FMT.dateTimeRange(START, START.withHour(22)));
        assertEquals("Mon 7 Dec 2026, 17:00 – Tue 8 Dec 2026, 02:00", FMT.dateTimeRange(START, START.plusHours(9)));
        assertEquals("Mon 7 Dec 2026, 17:00", FMT.dateTimeRange(START, null));
        assertEquals("Mon 7 Dec 2026, 17:00", FMT.dateTimeRange(START, START));
    }

    @Test
    public void testMoney() {
        assertEquals("€ 29.020,00", FMT.money(29020.0));
        assertEquals("€ 3,70", FMT.money(3.7));
        assertEquals("", FMT.money(null));
    }

    @Test
    public void testPercent() {
        assertEquals("71.8%", FMT.percent(71.8475073313783));
        assertEquals("10%", FMT.percent(10));
        assertEquals("-0.1%", FMT.percent(-0.06));
        assertEquals("0%", FMT.percent(-0.01));
        assertEquals("", FMT.percent(null));
        assertEquals("0.5%", FMT.percentAbs(-0.5));
    }

    @Test
    public void testProductTitle() {
        Event event = new Event();
        event.setTitle("Alumni BBQ");
        Product product = new Product();
        product.setTitle("Alumnus Registration");

        assertEquals("Alumnus Registration", FMT.productTitle(product));

        product.setEvent(event);
        assertEquals("Alumni BBQ - Alumnus Registration", FMT.productTitle(product));

        product.setTitle("Alumni BBQ ticket");
        assertEquals("Alumni BBQ ticket", FMT.productTitle(product));

        Product child = new Product();
        child.setTitle("Wait list");
        child.setParentProduct(product);
        assertEquals("Alumni BBQ - Wait list", FMT.productTitle(child));

        assertEquals("", FMT.productTitle(null));
    }
}
