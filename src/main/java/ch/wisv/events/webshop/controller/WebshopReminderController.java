package ch.wisv.events.webshop.controller;

import ch.wisv.events.core.service.reminder.EventReminderService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * WebshopReminderController class: the unsubscribe link of reminder mails, which works without logging in.
 *
 * <p>The link is authorized by an HMAC of the customer key instead of a login. Opening it (GET) only shows a
 * confirmation page; unsubscribing takes a POST, so mail scanners that prefetch links do not unsubscribe anyone. The
 * pages show nothing about the customer, so a link does not reveal who it belongs to or whether that customer exists.
 */
@Controller
@RequestMapping("/reminders")
public class WebshopReminderController {

    /** View of all unsubscribe pages. */
    private static final String VIEW_UNSUBSCRIBE = "webshop/reminders/unsubscribe";

    /** Model attribute with the page state: confirm, done or invalid. */
    private static final String MODEL_ATTR_STATE = "state";

    /** EventReminderService. */
    private final EventReminderService eventReminderService;

    /**
     * WebshopReminderController constructor.
     *
     * @param eventReminderService of type EventReminderService
     */
    public WebshopReminderController(EventReminderService eventReminderService) {
        this.eventReminderService = eventReminderService;
    }

    /**
     * Show the confirmation page of the unsubscribe link.
     *
     * @param model       of type Model
     * @param response    of type HttpServletResponse
     * @param customerKey key of the customer
     * @param token       token of the link
     *
     * @return String
     */
    @GetMapping("/unsubscribe")
    public String confirmUnsubscribe(
            Model model,
            HttpServletResponse response,
            @RequestParam(name = "c", required = false) String customerKey,
            @RequestParam(name = "t", required = false) String token
    ) {
        if (!eventReminderService.isValidUnsubscribeToken(customerKey, token)) {
            return this.invalid(model, response);
        }

        model.addAttribute(MODEL_ATTR_STATE, "confirm");
        model.addAttribute("c", customerKey);
        model.addAttribute("t", token);

        return VIEW_UNSUBSCRIBE;
    }

    /**
     * Unsubscribe the customer of the link from reminder mails.
     *
     * @param model       of type Model
     * @param response    of type HttpServletResponse
     * @param customerKey key of the customer
     * @param token       token of the link
     *
     * @return String
     */
    @PostMapping("/unsubscribe")
    public String unsubscribe(
            Model model,
            HttpServletResponse response,
            @RequestParam(name = "c", required = false) String customerKey,
            @RequestParam(name = "t", required = false) String token
    ) {
        if (!eventReminderService.isValidUnsubscribeToken(customerKey, token)) {
            return this.invalid(model, response);
        }

        eventReminderService.setReminderOptOut(customerKey, true);
        model.addAttribute(MODEL_ATTR_STATE, "done");

        return VIEW_UNSUBSCRIBE;
    }

    /**
     * Show that the link is invalid.
     *
     * @param model    of type Model
     * @param response of type HttpServletResponse
     *
     * @return String
     */
    private String invalid(Model model, HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        model.addAttribute(MODEL_ATTR_STATE, "invalid");

        return VIEW_UNSUBSCRIBE;
    }
}
