package ch.wisv.events.core.tasks;

import ch.wisv.events.core.exception.normal.EventsException;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderStatus;
import ch.wisv.events.core.model.order.PaymentMethod;
import ch.wisv.events.core.service.order.OrderService;
import ch.wisv.events.webshop.service.PaymentsService;
import java.time.LocalDateTime;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Settles orders that stay PENDING because the buyer never finished paying.
 *
 * <p>An order becomes PENDING when the buyer is sent to Mollie or CH Pay. If the provider never reports back (the buyer
 * closed the tab, or the payment failed in a way we did not handle), the order stays PENDING forever. This task asks
 * the provider again for orders older than a day and applies its answer. An order is expired directly only when no
 * provider can tell us anything: it has no payment reference, or it used a payment method that no longer exists. An
 * order the provider still reports as open is left alone, so a late bank transfer still turns it into PAID.
 */
@Component
@Slf4j
public class PendingOrderTaskScheduler {

    /** Run every hour. */
    private static final long INTERVAL_MILLIS = 60 * 60 * 1000L;

    /** Start ten minutes after startup, so a deploy does not immediately call the providers. */
    private static final long INITIAL_DELAY_MILLIS = 10 * 60 * 1000L;

    /** Orders younger than this are still being paid. */
    private static final int PENDING_HOURS = 24;

    /** At most this many provider lookups per run, so the backlog is worked off gradually. */
    static final int MAX_PROVIDER_LOOKUPS_PER_RUN = 100;

    private final OrderService orderService;

    private final PaymentsService paymentsService;

    public PendingOrderTaskScheduler(OrderService orderService, PaymentsService paymentsService) {
        this.orderService = orderService;
        this.paymentsService = paymentsService;
    }

    /**
     * Ask the provider about, or expire, orders that have been PENDING for more than a day.
     */
    @Scheduled(fixedRate = INTERVAL_MILLIS, initialDelay = INITIAL_DELAY_MILLIS)
    public void settlePendingOrders() {
        List<Order> orders = orderService.getAllPendingCreatedBefore(LocalDateTime.now().minusHours(PENDING_HOURS));
        int lookups = 0;

        for (Order order : orders) {
            try {
                if (this.canAskProvider(order)) {
                    if (lookups >= MAX_PROVIDER_LOOKUPS_PER_RUN) {
                        continue;
                    }
                    lookups++;
                    this.askProvider(order);
                } else {
                    orderService.updateOrderStatus(order, OrderStatus.EXPIRED);
                    log.info("Order " + order.getPublicReference() + ": pending without a payment to check, EXPIRED");
                }
            } catch (EventsException | RuntimeException e) {
                log.warn("Order " + order.getPublicReference() + ": could not settle pending order", e);
            }
        }
    }

    private boolean canAskProvider(Order order) {
        String reference = order.getChPaymentsReference();
        boolean hasReference = reference != null && !reference.isBlank();
        PaymentMethod method = order.getPaymentMethod();

        return hasReference && (method == PaymentMethod.MOLLIE || method == PaymentMethod.CHPAY);
    }

    private void askProvider(Order order) {
        if (order.getPaymentMethod() == PaymentMethod.MOLLIE) {
            paymentsService.updateStatusByProviderReference(order.getChPaymentsReference());
        } else {
            paymentsService.updateCHOrderByProviderReference(order.getChPaymentsReference());
        }
    }
}
