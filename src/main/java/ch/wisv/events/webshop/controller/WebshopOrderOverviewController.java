package ch.wisv.events.webshop.controller;

import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.service.auth.AuthenticationService;
import ch.wisv.events.core.service.order.OrderService;
import ch.wisv.events.core.service.reminder.EventReminderService;
import ch.wisv.events.core.service.ticket.TicketService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * WebshopOrderOverviewController class.
 */
@Controller
@RequestMapping("/overview")
@PreAuthorize("hasAuthority('ROLE_USER')")
public class WebshopOrderOverviewController extends WebshopController {

    /** Model attribute orders. */
    private static final String MODEL_ATTR_RESERVATIONS = "reservations";

    /** Model attribute tickets. */
    private static final String MODEL_ATTR_TICKETS = "tickets";

    /** Model attribute orders. */
    private static final String MODEL_ATTR_ORDERS = "orders";

    /** TicketService. */
    private final TicketService ticketService;

    /** EventReminderService. */
    private final EventReminderService eventReminderService;

    /**
     * @param authenticationService of type AuthenticationService
     * @param orderService          of type OrderService
     * @param ticketService         of type TicketService
     * @param eventReminderService  of type EventReminderService
     */
    public WebshopOrderOverviewController(
            AuthenticationService authenticationService,
            OrderService orderService,
            TicketService ticketService,
            EventReminderService eventReminderService
    ) {
        super(orderService, authenticationService);
        this.ticketService = ticketService;
        this.eventReminderService = eventReminderService;
    }

    /**
     * Get list of all the tickets of a user.
     *
     * @param model of type Model.
     *
     * @return String
     */
    @GetMapping
    public String ticketOverview(Model model) {
        Customer customer = authenticationService.getCurrentCustomer();

        model.addAttribute(MODEL_ATTR_CUSTOMER, customer);
        model.addAttribute(MODEL_ATTR_ORDERS, orderService.getAllByOwner(customer));
        model.addAttribute(MODEL_ATTR_RESERVATIONS, orderService.getReservationByOwner(customer));
        model.addAttribute(MODEL_ATTR_TICKETS, ticketService.getAllByCustomer(customer));

        return "webshop/overview/index";
    }

    /**
     * Turn reminder mails before events off or on for the current user.
     *
     * @param redirect of type RedirectAttributes
     * @param optOut   true to stop reminder mails
     *
     * @return String
     */
    @PostMapping("/reminders")
    public String updateReminders(RedirectAttributes redirect, @RequestParam("optOut") boolean optOut) {
        Customer customer = authenticationService.getCurrentCustomer();
        eventReminderService.setReminderOptOut(customer.getKey(), optOut);
        redirect.addFlashAttribute(MODEL_ATTR_SUCCESS, optOut
                ? "You will no longer get reminder mails before events."
                : "You will get a reminder mail before events you have tickets for.");

        return "redirect:/overview";
    }
}
