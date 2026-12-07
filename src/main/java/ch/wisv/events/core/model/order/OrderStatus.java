package ch.wisv.events.core.model.order;

/**
 * OrderStatus class.
 */
public enum OrderStatus {
    ANONYMOUS("Not finished"),
    ASSIGNED("Not finished"),
    CANCELLED("Cancelled"),
    PENDING("Awaiting payment"),
    RESERVATION("Reserved"),
    /* FINAL STATUSES. */
    PAID("Paid"),
    ERROR("Payment failed"),
    REJECTED("Rejected"),
    EXPIRED("Expired");

    /** Name shown to people, e.g. "Awaiting payment". */
    private final String displayName;

    OrderStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
