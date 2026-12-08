package ch.wisv.events.webshop.controller;

import ch.wisv.events.core.exception.normal.EventNotFoundException;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.order.OrderProductDto;
import ch.wisv.events.core.service.auth.AuthenticationService;
import ch.wisv.events.core.service.event.EventService;
import ch.wisv.events.core.service.order.OrderService;
import ch.wisv.events.utils.HtmlSanitizer;
import ch.wisv.events.webshop.service.WebshopService;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.validation.constraints.NotNull;

/**
 * WebshopIndexController class.
 */
@Controller
public class WebshopIndexController extends WebshopController {

    /** Model attr events. */
    private static final String MODEL_ATTR_EVENTS = "events";

    /** Error message when an event does not exist or is not open to buyers. */
    static final String ERROR_MESSAGE_EVENT_NOT_AVAILABLE = "This event does not exist or is not available.";

    /** Model attr preview: true when an admin views an event that buyers cannot open. */
    static final String MODEL_ATTR_PREVIEW = "preview";

    /** Model attr event. */
    private static final String MODEL_ATTR_EVENT = "event";

    /** Model attr of the OrderProductDTO. */
    private static final String MODEL_ATTR_ORDER_PRODUCT = "orderProduct";

    /** Model attr administrationCosts.  */
    private static final String MODEL_ATTR_ADMINISTRATION_COSTS = "administrationCosts";

    /** EventService. */
    private final EventService eventService;

    /** WebshopService. */
    private final WebshopService webshopService;

    /** Cleans the event description HTML for display. */
    private final HtmlSanitizer htmlSanitizer;

    /**
     * Link to General Terms and Conditions
     */
    @Value("${links.gtc}")
    @NotNull
    private String linkGTC;

    /**
     * Possible administration costs value
     */
    @Value("${administrationCosts}")
    @NotNull
    private double administrationCosts;

    /**
     * WebshopController constructor.
     *
     * @param eventService          of type EventService
     * @param webshopService        of type WebshopService
     * @param orderService          of type OrderService
     * @param authenticationService of type AuthenticationService.
     */
    protected WebshopIndexController(
            EventService eventService,
            WebshopService webshopService,
            OrderService orderService,
            AuthenticationService authenticationService,
            HtmlSanitizer htmlSanitizer
    ) {
        super(orderService, authenticationService);
        this.eventService = eventService;
        this.webshopService = webshopService;
        this.htmlSanitizer = htmlSanitizer;
    }

    /**
     * Front page of the webshop.
     *
     * @param model of type Model
     *
     * @return String
     */
    @GetMapping("/")
    public String index(Model model) {
        List<Event> upcoming = eventService.getUpcoming();
        model.addAttribute(MODEL_ATTR_CUSTOMER, authenticationService.getCurrentCustomer());
        model.addAttribute(MODEL_ATTR_EVENTS, webshopService.filterEventProductNotSalable(upcoming));
        model.addAttribute(MODEL_ATTR_ORDER_PRODUCT, new OrderProductDto());
        model.addAttribute(MODEL_ATTR_ADMINISTRATION_COSTS, administrationCosts);
        model.addAttribute("linkGTC", linkGTC);

        return "webshop/index";
    }

    /**
     * Front page of the webshop.
     *
     * @param model of type Model
     * @param key   of type String
     *
     * @return String
     */
    @GetMapping("/{key}")
    public String index(Model model, RedirectAttributes redirect, @PathVariable String key) {
        try {
            Event event = eventService.getByKey(key);
            boolean preview = !event.getPublished().isOpenToBuyers();
            if (preview && !currentUserIsAdmin()) {
                return redirectEventNotAvailable(redirect);
            }
            model.addAttribute(MODEL_ATTR_PREVIEW, preview);
            model.addAttribute(MODEL_ATTR_CUSTOMER, authenticationService.getCurrentCustomer());
            webshopService.filterEventProductNotSalable(event);
            model.addAttribute(MODEL_ATTR_EVENT, event);
            model.addAttribute("eventDescription", htmlSanitizer.safe(event.getDescription()));
            model.addAttribute(MODEL_ATTR_ORDER_PRODUCT, new OrderProductDto());
            model.addAttribute(MODEL_ATTR_ADMINISTRATION_COSTS, administrationCosts);

            return "webshop/event";
        } catch (EventNotFoundException e) {
            return redirectEventNotAvailable(redirect);
        }
    }

    /**
     * Whether the current user is an admin. Admins may preview events that buyers cannot open.
     *
     * @return true if the current user has ROLE_ADMIN
     */
    private boolean currentUserIsAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }

    /**
     * Send the buyer to the front page with a message. Concept and unpublished events get the same answer as events
     * that do not exist, so the page does not reveal which events are being prepared.
     *
     * @param redirect of type RedirectAttributes
     *
     * @return String
     */
    private String redirectEventNotAvailable(RedirectAttributes redirect) {
        redirect.addFlashAttribute(MODEL_ATTR_ERROR, ERROR_MESSAGE_EVENT_NOT_AVAILABLE);

        return REDIRECT_EVENTS_HOME;
    }
}
