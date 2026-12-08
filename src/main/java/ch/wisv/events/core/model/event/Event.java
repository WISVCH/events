package ch.wisv.events.core.model.event;

import ch.wisv.events.core.model.product.Product;
import ch.wisv.events.core.model.committee.Committee;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;

import lombok.AccessLevel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Setter;
import jakarta.validation.constraints.NotEmpty;
import org.hibernate.annotations.BatchSize;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;

/**
 * Event entity.
 */
@Entity
@Data
@EqualsAndHashCode(exclude = {"products"})
public class Event {

    /**
     * Reminder options shown on the admin event form, in hours before the start of the Event.
     */
    public static final List<Integer> REMINDER_HOURS_OPTIONS = List.of(2, 6, 24, 48);

    /**
     * Reminder setting of newly created events, in hours before the start of the Event.
     */
    public static final int DEFAULT_REMINDER_HOURS_BEFORE = 24;

    /**
     * ID of the event, getter only so it can not be changed.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "event_seq")
    @Setter(AccessLevel.NONE)
    private Integer id;

    /**
     * Key of the event, getter only so it can not be changed.
     */
    @NotEmpty
    @Column(unique = true)
    private String key;

    /**
     * Field title title of the Event.
     */
    @NotEmpty
    private String title;

    /**
     * Short description of the Event.
     */
    @NotEmpty
    private String shortDescription;

    /**
     * Field description description of the Event.
     */
    @Column(columnDefinition = "TEXT")
    @NotEmpty
    private String description;

    /**
     * Field location location of the Event.
     */
    private String location;

    /**
     * Field imageURL imageUrl to an image of the Event.
     */
    private String imageUrl;

    /**
     * Field externalProductUrl link to external url for registering for the Event.
     */
    private String externalProductUrl;

    /**
     * Product that are related to this event and can be sold. OneToMany so one Product can be used by one Event, but
     * an Event can contain multiple Products.
     */
    @OneToMany(mappedBy = "event", cascade = CascadeType.MERGE, targetEntity = Product.class, fetch = FetchType.EAGER)
    @BatchSize(size = 50)
    @OrderBy(value = "cost ASC")
    private List<Product> products;

    /**
     * Field start starting time of the Event.
     */
    @DateTimeFormat(iso = ISO.DATE_TIME)
    @NotNull
    private LocalDateTime start;

    /**
     * Field ending ending time of the Event.
     */
    @DateTimeFormat(iso = ISO.DATE_TIME)
    @NotNull
    private LocalDateTime ending;

    /**
     * Field target target of the amount of webshop sold by this Event.
     */
    @NotNull
    private Integer target;

    /**
     * Maximum number of products sold for the event. Its an Integer instead of an int, so the value can be null.
     */
    private Integer maxSold;

    /**
     * Publish status of the event.
     */
    private EventStatus published;

    /**
     * Commission/board which organizes the Event.
     */
    private String organizedBy;

    /**
     * List of all the possible catergories.
     */
    @NotNull
    @ElementCollection
    private List<EventCategory> categories;

    /**
     * How many hours before the start ticket holders get a reminder mail. Null or 0 means no reminder.
     */
    private Integer reminderHoursBefore;

    /**
     * When the reminder mail for this Event was sent (or claimed for sending), so it is sent only once.
     */
    private LocalDateTime reminderSentAt;

    /**
     * Default constructor.
     */
    public Event() {
        this.key = UUID.randomUUID().toString();
        this.products = new ArrayList<>();
        this.published = EventStatus.NOT_PUBLISHED;
        this.organizedBy = Committee.DEFAULT_ORGANIZER;
        this.categories = new ArrayList<>();
        this.reminderHoursBefore = DEFAULT_REMINDER_HOURS_BEFORE;
    }

    /**
     * Constructor.
     *
     * @param title            Title of the Event
     * @param description      Description of the Event
     * @param location         Location of the Event
     * @param target           Target of the Event
     * @param maxSold          Limit of the Event
     * @param imageUrl         Path to the Image of the Event
     * @param start            Starting DateTime of the Event
     * @param ending           Ending DateTime of the Event
     * @param shortDescription of type String
     */
    public Event(
            String title,
            String description,
            String location,
            int target,
            Integer maxSold,
            String imageUrl,
            LocalDateTime start,
            LocalDateTime ending,
            String shortDescription
    ) {
        this();
        this.title = title;
        this.description = description;
        this.location = location;
        this.target = target;
        this.maxSold = maxSold;
        this.start = start;
        this.ending = ending;
        this.imageUrl = imageUrl;
        this.shortDescription = shortDescription;
    }

    /**
     * Add product to the event.
     *
     * @param product product to be added to the event
     */
    public void addProduct(Product product) {
        this.products.add(product);
        product.event = this;
    }

    /**
     * Replace the products that belong to this event.
     *
     * @param products the products to associate with this event
     */
    public void replaceProducts(List<Product> products) {
        this.products.forEach(product -> product.event = null);
        this.products = new ArrayList<>(products);
        this.products.forEach(product -> product.event = this);
    }

    /**
     * Calculate the progress of the products sold and the target of the event and round number to
     * two decimals.
     *
     * @return double
     */
    public double calcSoldProgress() {
        return this.calcProgress(this.getSold());
    }

    /**
     * Calculate the progress of the products reserved and the target of the event and round number to
     * two decimals.
     *
     * @return double
     */
    public double calcReservedProcess() {
        return this.calcProgress(this.getReserved());
    }

    /**
     * Get amount of tickets sold for this event.
     *
     * @return int
     */
    public int getSold() {
        return products.stream().mapToInt(Product::getSold).sum();
    }

    /**
     * Get amount of tickets reserved for this event.
     *
     * @return int
     */
    public int getReserved() {
        return products.stream().mapToInt(Product::getReserved).sum();
    }

    /**
     * Calculate the progress of target.
     *
     * @param reserved of type double
     *
     * @return double
     */
    private double calcProgress(double reserved) {
        return Math.min(Math.round(((reserved / (double) this.target) * 100.d) * 100.d) / 100.d, 100.d);
    }

    /**
     * Check if the event is sold out.
     *
     * @return boolean
     */
    public boolean isSoldOut() {
        return this.maxSold != null && this.getSold() >= this.maxSold;
    }

    /**
     * Check if the event has an external ticker URL configured
     *
     * @return boolean
     */

    public boolean hasExternalProductUrl() {
        return this.externalProductUrl != null && this.externalProductUrl.length() > 0;
    }

    public String toString() {
        return this.title;
    }
}
