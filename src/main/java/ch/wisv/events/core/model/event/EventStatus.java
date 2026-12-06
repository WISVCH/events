package ch.wisv.events.core.model.event;

import java.util.List;

import static java.util.Arrays.stream;

/**
 * Enum EventStatus.
 *
 * <p>The database stores the position of the constant (0, 1, 2, ...), so never reorder or remove constants: only add
 * new ones at the end. Use {@link #inDisplayOrder()} for the order shown to admins.
 */
public enum EventStatus {

    /** Listed on the webshop front page and the CH website, and buyable. */
    PUBLISHED(1, "Published"),

    /** Not reachable by buyers. */
    CONCEPT(2, "Concept"),

    /** Not reachable by buyers. */
    NOT_PUBLISHED(3, "Not published"),

    /** Not listed anywhere, but anyone with the direct link can open the event page and buy tickets. */
    UNLISTED(4, "Link only");

    /** Order in which admins choose a status. */
    private static final List<EventStatus> DISPLAY_ORDER = List.of(PUBLISHED, UNLISTED, NOT_PUBLISHED, CONCEPT);

    /**
     * ID of the status.
     */
    private final int id;

    /**
     * Display name of the status (for view purpose).
     */
    private final String displayName;

    /**
     * EventStatus constructor.
     *
     * @param id          ID of the status
     * @param displayName Display name of the status
     */
    EventStatus(int id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    /**
     * Get status by status ID.
     *
     * @param index Status ID
     *
     * @return EventStatus corresponding to the ID
     */
    public static EventStatus getStatus(int index) {
        return stream(EventStatus.values()).filter(status -> status.getId() == index).findFirst().orElse(null);
    }

    /**
     * Get all statuses in the order admins choose from.
     *
     * @return statuses
     */
    public static List<EventStatus> inDisplayOrder() {
        return DISPLAY_ORDER;
    }

    /**
     * Whether buyers can open the event page and buy its products in the webshop.
     *
     * @return true for published and link-only events
     */
    public boolean isOpenToBuyers() {
        return this == PUBLISHED || this == UNLISTED;
    }

    /**
     * Get display name of the EventStatus.
     *
     * @return display name
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * Get id of the EventStatus.
     *
     * @return id
     */
    public int getId() {
        return id;
    }
}
