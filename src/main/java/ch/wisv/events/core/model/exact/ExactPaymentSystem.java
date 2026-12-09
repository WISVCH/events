package ch.wisv.events.core.model.exact;

import ch.wisv.events.core.model.order.PaymentMethod;
import lombok.Getter;

/**
 * Payment system a monthly Exact booking is made for. Each system is booked separately, with its own relatiecode.
 */
@Getter
public enum ExactPaymentSystem {

    /** Mollie pays out the month minus its costs, so the booking gets a top up and a transaction costs line. */
    MOLLIE("Mollie", PaymentMethod.MOLLIE, true),

    /** CH Pay settles exactly, so there is no top up or transaction costs line. */
    CHPAY("CHpay", PaymentMethod.CHPAY, false);

    /** Name used in the kopregel and the file name. */
    private final String label;

    /** Orders paid with this payment method are booked. */
    private final PaymentMethod paymentMethod;

    /** Whether the booking gets a top up line and a transaction costs line that closes it to the received amount. */
    private final boolean settledWithCosts;

    ExactPaymentSystem(String label, PaymentMethod paymentMethod, boolean settledWithCosts) {
        this.label = label;
        this.paymentMethod = paymentMethod;
        this.settledWithCosts = settledWithCosts;
    }
}
