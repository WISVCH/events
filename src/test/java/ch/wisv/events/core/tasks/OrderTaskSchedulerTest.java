package ch.wisv.events.core.tasks;

import ch.wisv.events.MockitoTest;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderStatus;
import ch.wisv.events.core.service.order.OrderService;
import com.google.common.collect.ImmutableList;
import java.time.LocalDateTime;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import static org.junit.Assert.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * OrderTaskScheduler test.
 */
public class OrderTaskSchedulerTest extends MockitoTest {

    @Mock
    private OrderService orderService;

    private OrderTaskScheduler orderTaskScheduler;

    /**
     * Set up.
     */
    @Before
    public void setUp() {
        this.orderTaskScheduler = new OrderTaskScheduler(orderService);
    }

    /**
     * Tear down.
     */
    @After
    public void tearDown() {
        this.orderTaskScheduler = null;
    }

    /**
     * Test cancelReservationTask
     *
     * @throws Exception when something is wrong
     */
    @Test
    public void testCancelReservationTask() throws Exception {
        Order order1 = new Order();
        order1.setCreatedAt(LocalDateTime.now().minusDays(4));

        Order order2 = new Order();
        order2.setCreatedAt(LocalDateTime.now().minusDays(3).plusHours(1));

        when(orderService.getAllReservations()).thenReturn(ImmutableList.of(order1, order2));
        doNothing().when(orderService).updateOrderStatus(order1, OrderStatus.EXPIRED);
        doNothing().when(orderService).updateOrderStatus(order2, OrderStatus.EXPIRED);

        orderTaskScheduler.cancelReservationTask();

        verify(orderService, times(1)).updateOrderStatus(order1, OrderStatus.EXPIRED);
        verify(orderService, times(0)).updateOrderStatus(order2, OrderStatus.EXPIRED);
    }

    /**
     * Test cleanUpTask.
     */
    @Test
    public void testCleanUpTask() {
        Order order1 = new Order();
        Order order2 = new Order();

        when(orderService.getAllUnfinishedCreatedBefore(any(LocalDateTime.class))).thenReturn(ImmutableList.of(order1, order2));
        doNothing().when(orderService).delete(order1);
        doNothing().when(orderService).delete(order2);

        LocalDateTime earliest = LocalDateTime.now().minusMinutes(60);
        orderTaskScheduler.cleanUpTask();
        LocalDateTime latest = LocalDateTime.now().minusMinutes(60);

        // Only orders created more than an hour ago are cleaned up.
        ArgumentCaptor<LocalDateTime> createdBefore = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(orderService).getAllUnfinishedCreatedBefore(createdBefore.capture());
        assertFalse(createdBefore.getValue().isBefore(earliest));
        assertFalse(createdBefore.getValue().isAfter(latest));

        verify(orderService, times(1)).delete(order1);
        verify(orderService, times(1)).delete(order2);
    }
}
