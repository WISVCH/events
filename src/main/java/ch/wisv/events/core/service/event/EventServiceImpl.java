package ch.wisv.events.core.service.event;

import ch.wisv.events.core.admin.Attendance;
import ch.wisv.events.core.exception.normal.EventInvalidException;
import ch.wisv.events.core.exception.normal.EventNotFoundException;
import ch.wisv.events.core.exception.normal.ProductInvalidException;
import ch.wisv.events.core.exception.normal.ProductNotFoundException;
import ch.wisv.events.core.model.document.Document;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.event.EventOverviewRow;
import ch.wisv.events.core.model.event.EventStatus;
import ch.wisv.events.core.model.product.Product;
import ch.wisv.events.core.repository.EventOverviewSearchTerm;
import ch.wisv.events.core.repository.EventRepository;
import ch.wisv.events.core.service.product.ProductService;
import ch.wisv.events.utils.LdapGroup;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/**
 * EventService implementation.
 */
@Service
public class EventServiceImpl implements EventService {

    /** A search word: either a "quoted phrase" (group 1) or a run of non-whitespace (group 2). */
    private static final Pattern SEARCH_WORD = Pattern.compile("\"([^\"]*)\"|(\\S+)");

    /** Upper bound on search words, to keep the generated query small. */
    private static final int MAX_SEARCH_TERMS = 8;

    /** EventRepository. */
    private final EventRepository eventRepository;

    /** ProductRepository. */
    private final ProductService productService;

    /** Image location. */
    @Value("${wisvch.events.image.path}")
    private String imageLocation;

    /**
     * Constructor EventServiceImpl creates a new EventServiceImpl instance.
     *
     * @param eventRepository of type EventRepository
     * @param productService  of type ProductService
     */
    @Autowired
    public EventServiceImpl(EventRepository eventRepository, ProductService productService) {
        this.eventRepository = eventRepository;
        this.productService = productService;
    }

    /**
     * One page of event summaries for the admin overview. The search behaves like the DataTables client-side search
     * it replaces: the text is split into words ("double quotes" keep a phrase together), and every word must match
     * the title, the start date-time (e.g. "2024-03" or "2024-03-01T19:00"), the organizer or the status.
     *
     * @param search   free text, null/blank for all events
     * @param pageable page and sort
     * @return page of EventOverviewRow
     */
    @Override
    public Page<EventOverviewRow> getOverview(String search, Pageable pageable) {
        List<EventOverviewSearchTerm> terms = new ArrayList<>();
        Matcher words = SEARCH_WORD.matcher(search == null ? "" : search.toLowerCase(Locale.ROOT));
        while (words.find() && terms.size() < MAX_SEARCH_TERMS) {
            String word = words.group(1) != null ? words.group(1).trim() : words.group(2);
            if (!word.isEmpty()) {
                terms.add(toSearchTerm(word));
            }
        }

        return eventRepository.findOverview(terms, pageable);
    }

    private static EventOverviewSearchTerm toSearchTerm(String word) {
        // The overview prints dates as LocalDateTime#toString ("2024-03-01T19:00"); the database text uses a space.
        String dateNormalized = word.replaceAll("(\\d{4}-\\d{2}-\\d{2})t", "$1 ");
        String escaped = dateNormalized.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        List<LdapGroup> groups = Arrays.stream(LdapGroup.values())
                .filter(group -> group.getName().toLowerCase(Locale.ROOT).contains(word))
                .toList();
        List<EventStatus> statuses = Arrays.stream(EventStatus.values())
                .filter(status -> status.name().toLowerCase(Locale.ROOT).contains(word)
                        || status.getDisplayName().toLowerCase(Locale.ROOT).contains(word))
                .toList();

        return new EventOverviewSearchTerm("%" + escaped + "%", groups, statuses);
    }

    /**
     * Get the count of all events.
     *
     * @return the eventcount
     */
    @Override
    public long count() {
        return eventRepository.count();
    }

    /**
     * Get all event between an lower and upper bound.
     *
     * @param lowerBound of type LocalDateTime
     * @param upperBound of type LocalDateTime
     *
     * @return count
     */
    @Override
    public long getCountOfAllBetween(LocalDateTime lowerBound, LocalDateTime upperBound) {
        return this.eventRepository.countAllByStartIsAfterAndStartIsBefore(lowerBound, upperBound);
    }

    /**
     * Get all event between an lower and upper bound.
     *
     * @param lowerBound of type LocalDateTime
     * @param upperBound of type LocalDateTime
     *
     * @return List of Events
     */
    @Override
    public List<Event> getAllBetween(LocalDateTime lowerBound, LocalDateTime upperBound) {
        return this.eventRepository.findAllByStartIsAfterAndStartIsBefore(lowerBound, upperBound);
    }

    /**
     * Get all upcoming Events.
     *
     * @return List
     */
    @Override
    public List<Event> getUpcoming() {
        return eventRepository.findByEndingAfterOrderByStartAsc(LocalDateTime.now()).stream()
                .filter(x -> x.getPublished() == EventStatus.PUBLISHED)
                .collect(Collectors.toList());
    }

    /**
     * Get Event by key.
     *
     * @param key key of an Event
     *
     * @return Event
     */
    @Override
    public Event getByKey(String key) throws EventNotFoundException {
        Optional<Event> event = eventRepository.findByKey(key);

        return event.orElseThrow(() -> new EventNotFoundException("key " + key));
    }

    /**
     * Get all Events that are connected to the same Product.
     *
     * @param product of type Product
     *
     * @return List of Events
     */
    @Override
    public Event getByProduct(Product product) throws EventNotFoundException {
        Optional<Event> event = eventRepository.findByProductsContaining(product);

        return event.orElseThrow(() -> new EventNotFoundException("containing product #" + product.getId()));
    }

    /**
     * Method getPreviousEventsLastTwoWeeks returns the previousEventsLastTwoWeeks of this EventService object.
     *
     * @return List of Events
     */
    @Override
    public List<Event> getPreviousEventsLastTwoWeeks() {
        return this.eventRepository.findAllByEndingBetween(LocalDateTime.now().minusWeeks(2), LocalDateTime.now());
    }

    /**
     * Add a new Event by a EventRequest.
     *
     * @param event Event
     */
    @Override
    public void create(Event event) throws EventInvalidException {
        this.assertIsValidEvent(event);
        // Never trust a key supplied by the client: the create form posts back the key that was generated when the
        // form was rendered, so submitting the same form twice would otherwise create two events with the same key.
        event.setKey(UUID.randomUUID().toString());
        eventRepository.saveAndFlush(event);
        this.updateLinkedProducts(event, event.getProducts(), true);
    }

    /**
     * Update event by Event.
     *
     * @param event Event
     */
    @Override
    public Event update(Event event) throws EventNotFoundException, EventInvalidException {
        this.assertIsValidEvent(event);
        
        Event update = this.getByKey(event.getKey());
        this.updateLinkedProducts(update, update.getProducts(), false);

        update.setTitle(event.getTitle());
        update.setShortDescription(event.getShortDescription());
        update.setDescription(event.getDescription());
        update.setLocation(event.getLocation());
        update.setStart(event.getStart());
        update.setEnding(event.getEnding());
        update.setTarget(event.getTarget());
        update.setMaxSold(event.getMaxSold());
        update.replaceProducts(event.getProducts());
        update.setPublished(event.getPublished());
        update.setOrganizedBy(event.getOrganizedBy());
        update.setCategories(event.getCategories());
        update.setExternalProductUrl(event.getExternalProductUrl());

        if (event.getImageUrl() != null) {
            update.setImageUrl(event.getImageUrl());
        }

        this.updateLinkedProducts(update, update.getProducts(), true);
        return eventRepository.save(update);
    }

    /**
     * Delete an Event.
     *
     * @param event Event
     */
    @Override
    public void delete(Event event) {
        this.updateLinkedProducts(event, event.getProducts(), false);
        eventRepository.flush();
        eventRepository.delete(event);
    }

    /**
     * Add document image to Event.
     *
     * @param event    of type Event
     * @param document of type Document
     */
    @Override
    public void addDocumentImage(Event event, Document document) {
        event.setImageUrl(this.imageLocation + document.getFileName() + ".png");
    }

    /**
     * Get attendance by Event
     *
     * @param event Event
     * @return Attendance of event
     */
    @Override
    public Attendance getAttendance(Event event) {
        return eventRepository.getAttendanceFromEvent(event.getId());
    }

    /**
     * Method assertIsValidEvent ...
     *
     * @param event of type Event
     *
     * @throws EventInvalidException when there is something missing in the event.
     */
    private void assertIsValidEvent(Event event) throws EventInvalidException {
        if (event.getTitle() == null || event.getTitle().equals("")) {
            throw new EventInvalidException("Title is required, and therefore should be filled in!");
        }

        if (event.getShortDescription() == null || event.getShortDescription().equals("")) {
            throw new EventInvalidException("Short description is required, and therefore should be filled in!");
        }

        if (event.getDescription() == null || event.getDescription().equals("")) {
            throw new EventInvalidException("Description is required, and therefore should be filled in!");
        }

        if (event.getStart() == null) {
            throw new EventInvalidException("Starting time is required, and therefore should be filled in!");
        }

        if (event.getEnding() == null) {
            throw new EventInvalidException("Ending time is required, and therefore should be filled in!");
        }

        if (event.getStart().isAfter(event.getEnding())) {
            throw new EventInvalidException("Starting time should be before the ending time");
        }

        if (event.getTarget() == null || event.getTarget().equals(0)) {
            throw new EventInvalidException("Target is required, and therefore should be filled in!");
        }

        if (event.getMaxSold() != null && event.getTarget() > event.getMaxSold()) {
            throw new EventInvalidException("Limit should be greater or equal to the target!");
        }

        if (event.getProducts().stream().distinct().count() != event.getProducts().size()) {
            throw new EventInvalidException("It is not possible to add the same product twice or more!");
        }

        if (event.getProducts().size() > 0 && event.hasExternalProductUrl()) {
            throw new EventInvalidException("It is not possible to use products when using an external product URL.");
        }
    }

    /**
     * Update the linked status of Products.
     *
     * @param event    of type Event
     * @param products of type List
     * @param linked   of type boolean
     */
    private void updateLinkedProducts(Event event, List<Product> products, boolean linked) {
        products.forEach(p -> {
            try {
                p.setLinked(linked);
                p.setSellEnd((linked) ? event.getStart() : null);
                productService.update(p);
            } catch (ProductNotFoundException | ProductInvalidException ignored) {
            }

            try {
                productService.setEvent(p, linked ? event : null);
            } catch (ProductNotFoundException ignored) {
            }
        });
    }
}
