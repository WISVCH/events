package ch.wisv.events.core.tasks;

import ch.wisv.events.MockitoTest;
import ch.wisv.events.core.exception.normal.OrderInvalidException;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderStatus;
import ch.wisv.events.core.model.order.PaymentMethod;
import ch.wisv.events.core.service.order.OrderService;
import ch.wisv.events.webshop.service.PaymentsService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class PendingOrderTaskSchedulerTest extends MockitoTest {

    @Mock
    private OrderService orderService;

    @Mock
    private PaymentsService paymentsService;

    private PendingOrderTaskScheduler scheduler;

    @Before
    public void setUp() {
        this.scheduler = new PendingOrderTaskScheduler(orderService, paymentsService);
    }

    private static Order order(PaymentMethod method, String reference) {
        Order order = new Order();
        order.setPaymentMethod(method);
        order.setChPaymentsReference(reference);
        return order;
    }

    @Test
    public void testAsksMollieAndChPay() throws Exception {
        Order mollie = order(PaymentMethod.MOLLIE, "tr_123");
        Order chPay = order(PaymentMethod.CHPAY, "0f8fad5b-d9cb-469f-a165-70867728950e");
        when(orderService.getAllPendingCreatedBefore(any(LocalDateTime.class))).thenReturn(List.of(mollie, chPay));

        scheduler.settlePendingOrders();

        verify(paymentsService).updateStatusByProviderReference("tr_123");
        verify(paymentsService).updateCHOrderByProviderReference("0f8fad5b-d9cb-469f-a165-70867728950e");
        verify(orderService, never()).updateOrderStatus(any(), any());
    }

    @Test
    public void testExpiresOrdersNoProviderCanCheck() throws Exception {
        Order noReference = order(PaymentMethod.MOLLIE, null);
        Order legacy = order(PaymentMethod.IDEAL, "old-ch-payments-reference");
        when(orderService.getAllPendingCreatedBefore(any(LocalDateTime.class))).thenReturn(List.of(noReference, legacy));

        scheduler.settlePendingOrders();

        verify(orderService).updateOrderStatus(noReference, OrderStatus.EXPIRED);
        verify(orderService).updateOrderStatus(legacy, OrderStatus.EXPIRED);
        verify(paymentsService, never()).updateStatusByProviderReference(anyString());
    }

    @Test
    public void testOneFailureDoesNotStopTheRest() throws Exception {
        Order broken = order(PaymentMethod.MOLLIE, "tr_broken");
        Order expired = order(PaymentMethod.OTHER, null);
        when(orderService.getAllPendingCreatedBefore(any(LocalDateTime.class))).thenReturn(List.of(broken, expired));
        doThrow(new RuntimeException("Mollie is down")).when(paymentsService).updateStatusByProviderReference("tr_broken");

        scheduler.settlePendingOrders();

        verify(orderService).updateOrderStatus(expired, OrderStatus.EXPIRED);
    }

    @Test
    public void testInvalidStatusChangeIsSkipped() throws Exception {
        Order order = order(PaymentMethod.OTHER, null);
        when(orderService.getAllPendingCreatedBefore(any(LocalDateTime.class))).thenReturn(List.of(order));
        doThrow(new OrderInvalidException("nope")).when(orderService).updateOrderStatus(order, OrderStatus.EXPIRED);

        scheduler.settlePendingOrders();
    }

    @Test
    public void testLimitsProviderLookupsPerRun() {
        List<Order> orders = new ArrayList<>();
        for (int i = 0; i < PendingOrderTaskScheduler.MAX_PROVIDER_LOOKUPS_PER_RUN + 20; i++) {
            orders.add(order(PaymentMethod.MOLLIE, "tr_" + i));
        }
        when(orderService.getAllPendingCreatedBefore(any(LocalDateTime.class))).thenReturn(orders);

        scheduler.settlePendingOrders();

        verify(paymentsService, times(PendingOrderTaskScheduler.MAX_PROVIDER_LOOKUPS_PER_RUN))
                .updateStatusByProviderReference(anyString());
    }
}
