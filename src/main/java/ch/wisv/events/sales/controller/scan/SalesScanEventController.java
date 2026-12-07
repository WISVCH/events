package ch.wisv.events.sales.controller.scan;

import ch.wisv.events.core.exception.normal.EventNotFoundException;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.service.auth.AuthenticationService;
import ch.wisv.events.core.service.event.EventService;
import ch.wisv.events.core.service.ticket.TicketService;
import ch.wisv.events.sales.service.SalesService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import java.util.Set;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * SalesScanEventController.
 */
@Controller
@RequestMapping(value = "/sales/scan/event/{key}")
@PreAuthorize("hasRole('USER')")
public class SalesScanEventController {

    /** The scan pages that exist; the view name is built from the URL, so only these are allowed. */
    private static final Set<String> SCAN_METHODS = Set.of("qrcode", "barcode", "code");


    /** Attribute event. */
    private static final String ATTR_EVENT = "event";

    /** Attribute error. */
    private static final String ATTR_ERROR = "error";

    /** Default return redirect on error. */
    private static final String ERROR_REDIRECT = "redirect:/sales/scan";

    /** EventService. */
    private final EventService eventService;
    /** AuthenticationService. */
    private final AuthenticationService authenticationService;
    /** SalesService. */
    private final SalesService salesService;

    /** TicketService. */
    private final TicketService ticketService;

    /**
     * SalesScanEventController.
     *
     * @param eventService          of type EventService
     * @param authenticationService of type AuthenticationService
     * @param salesService          of type SalesService
     * @param ticketService         of type TicketService
     */
    public SalesScanEventController(
            EventService eventService,
            AuthenticationService authenticationService,
            SalesService salesService,
            TicketService ticketService
    ) {
        this.eventService = eventService;
        this.authenticationService = authenticationService;
        this.salesService = salesService;
        this.ticketService = ticketService;
    }

    /**
     * View to scan a ticket/code for an event.
     *
     * @param model    of type Model
     * @param redirect of type RedirectAttributes
     * @param key      of type String
     * @param method   of type String
     *
     * @return String
     */
    @GetMapping("/{method}")
    public String scanner(Model model, RedirectAttributes redirect, @PathVariable String key, @PathVariable String method) {
        try {
            Event event = eventService.getByKey(key);
            Customer currentUser = authenticationService.getCurrentCustomer();
            if (!salesService.hasAccessToEvent(currentUser, event)) {
                redirect.addFlashAttribute(ATTR_ERROR, "You do not have access to this event.");

                return ERROR_REDIRECT;
            }
            if (!SCAN_METHODS.contains(method)) {
                redirect.addFlashAttribute(ATTR_ERROR, "Unknown scan method.");

                return ERROR_REDIRECT;
            }
            model.addAttribute(ATTR_EVENT, event);
            model.addAttribute("checkInCount", ticketService.getCheckInCount(event));

            return "sales/scan/event/" + method;
        } catch (EventNotFoundException e) {
            redirect.addFlashAttribute(ATTR_ERROR, e.getMessage());

            return ERROR_REDIRECT;
        }
    }

}
