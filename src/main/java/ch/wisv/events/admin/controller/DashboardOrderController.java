package ch.wisv.events.admin.controller;

import ch.wisv.events.admin.utils.DataTablesPaging;
import ch.wisv.events.admin.utils.DataTablesResponse;
import ch.wisv.events.admin.utils.OrderTableRow;
import ch.wisv.events.core.exception.normal.EventNotFoundException;
import ch.wisv.events.core.exception.normal.EventsException;
import ch.wisv.events.core.exception.normal.OrderNotFoundException;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderOverviewRow;
import ch.wisv.events.core.model.order.OrderStatus;
import ch.wisv.events.core.model.order.PaymentMethod;
import ch.wisv.events.core.service.event.EventService;
import ch.wisv.events.core.service.mail.MailService;
import ch.wisv.events.core.service.order.OrderService;
import ch.wisv.events.core.service.ticket.TicketService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * DashboardOrderController class.
 */
@Controller
@RequestMapping(value = "/administrator/orders")
@PreAuthorize("hasRole('ADMIN')")
public class DashboardOrderController extends DashboardController {

    /** Status filter options of the overview: label → comma-separated statuses. */
    static final Map<String, String> STATUS_FILTERS = statusFilters();

    /** OrderService. */
    private final OrderService orderService;

    /** MailService. */
    private final MailService mailService;

    /** TicketService. */
    private final TicketService ticketService;

    private final EventService eventService;

    /**
     * DashboardOrderController constructor.
     *
     * @param orderService  of type OrderService
     * @param mailService   of type MailService
     * @param ticketService of type TicketService
     * @param eventService  of type EventService
     */
    public DashboardOrderController(
            OrderService orderService,
            MailService mailService,
            TicketService ticketService,
            EventService eventService
    ) {
        this.orderService = orderService;
        this.mailService = mailService;
        this.ticketService = ticketService;
        this.eventService = eventService;
    }

    /** One option per display name; ANONYMOUS and ASSIGNED share "Not finished". */
    private static Map<String, String> statusFilters() {
        Map<String, List<String>> byLabel = new LinkedHashMap<>();
        for (OrderStatus status : OrderStatus.values()) {
            byLabel.computeIfAbsent(status.getDisplayName(), label -> new ArrayList<>()).add(status.name());
        }
        Map<String, String> filters = new LinkedHashMap<>();
        byLabel.forEach((label, names) -> filters.put(label, String.join(",", names)));
        return filters;
    }

    /**
     * Show list of all orders.
     *
     * The table rows are loaded separately from {@link #data}.
     *
     * @param model    of type Model
     * @param eventKey optional event to show only its orders, e.g. from the event's page
     *
     * @return String
     */
    @GetMapping()
    public String index(Model model, @RequestParam(name = "event", required = false) String eventKey) {
        model.addAttribute("statusFilters", STATUS_FILTERS);
        if (eventKey != null) {
            try {
                model.addAttribute("filterEvent", eventService.getByKey(eventKey));
            } catch (EventNotFoundException ignored) {
                // Unknown event: show all orders.
            }
        }

        return "admin/orders/index";
    }

    /**
     * Rows of the orders overview table, one page at a time (DataTables server-side processing protocol).
     *
     * @param draw        DataTables draw counter, echoed back
     * @param start       offset of the first row
     * @param length      page size, 1..DataTablesPaging.MAX_PAGE_SIZE (anything else is rejected with 400)
     * @param search      search box value: words that must all occur in the reference, customer or products
     * @param orderColumn index of the column to sort on: 4 = amount, anything else = date
     * @param orderDir    "asc" or "desc"
     * @param status      comma-separated statuses to show, e.g. "ANONYMOUS,ASSIGNED"; empty for all
     * @param eventKey    only orders with a product of this event
     *
     * @return DataTables response with the requested page
     */
    @GetMapping("/data")
    @ResponseBody
    public DataTablesResponse<OrderTableRow> data(
            @RequestParam(defaultValue = "0") int draw,
            @RequestParam(defaultValue = "0") int start,
            @RequestParam(defaultValue = "50") int length,
            @RequestParam(name = "search[value]", required = false) String search,
            @RequestParam(name = "order[0][column]", defaultValue = "0") int orderColumn,
            @RequestParam(name = "order[0][dir]", defaultValue = "desc") String orderDir,
            @RequestParam(required = false) String status,
            @RequestParam(name = "event", required = false) String eventKey
    ) {
        String sortProperty = orderColumn == 4 ? "amount" : "createdAt";
        Sort sort = Sort.by(DataTablesPaging.direction(orderDir), sortProperty).and(Sort.by(Sort.Direction.DESC, "id"));
        Pageable pageable = DataTablesPaging.pageable(start, length, sort);
        List<OrderStatus> statuses = parseStatuses(status);
        String event = eventKey == null || eventKey.isBlank() ? null : eventKey;

        Page<OrderOverviewRow> page = orderService.getOverview(search, statuses, event, pageable);
        boolean filtered = DataTablesPaging.isSearch(search) || !statuses.isEmpty() || event != null;
        long total = filtered ? orderService.count() : page.getTotalElements();

        return new DataTablesResponse<>(draw, total, page.getTotalElements(),
                page.getContent().stream().map(OrderTableRow::of).toList());
    }

    /** "PAID,REJECTED" → [PAID, REJECTED]; an unknown status is a bad request. */
    private static List<OrderStatus> parseStatuses(String status) {
        if (status == null || status.isBlank()) {
            return List.of();
        }
        try {
            return Arrays.stream(status.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                    .map(OrderStatus::valueOf).toList();
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown order status: " + status);
        }
    }

    /**
     * Get a view of an order.
     *
     * @param model    of type Model
     * @param redirect of type RedirectAttributes
     * @param key      of type String
     *
     * @return String
     */
    @GetMapping("/view/{key}")
    public String edit(Model model, RedirectAttributes redirect, @PathVariable String key) {
        try {
            Order order = orderService.getByReference(key);
            model.addAttribute(OBJ_ORDER, order);

            return "admin/orders/view";
        } catch (OrderNotFoundException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());

            return "redirect:/administrator/orders";
        }
    }

    /**
     * Reject a paid or reserved order: its tickets are deleted and the stock is released. A payment is not refunded
     * automatically.
     *
     * @param redirect of type RedirectAttributes
     * @param key      of type String
     *
     * @return String
     */
    @PostMapping("/reject/{key}")
    public String reject(RedirectAttributes redirect, @PathVariable String key) {
        try {
            Order order = orderService.getByReference(key);
            orderService.updateOrderStatus(order, OrderStatus.REJECTED);

            redirect.addFlashAttribute(FLASH_SUCCESS, "Order #" + order.getId() + " has been rejected: its tickets are "
                    + "removed and the stock is released. If it was paid, refund it yourself in Mollie or CH Pay.");
        } catch (EventsException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());
        }

        return "redirect:/administrator/orders/view/" + key;
    }

    /**
     * Resend confirmation mail.
     *
     * @param redirect of type RedirectAttributes
     * @param key      of type String
     *
     * @return String
     */
    @PostMapping("/resend-confirmation-mail/{key}")
    public String resendConfirmationMail(RedirectAttributes redirect, @PathVariable String key) {
        try {
            Order order = orderService.getByReference(key);
            mailService.sendOrderConfirmation(order, ticketService.getAllByOrder(order));

            redirect.addFlashAttribute(FLASH_SUCCESS, "Order confirmation mail send!");
        } catch (EventsException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());
        }

        return "redirect:/administrator/orders/view/" + key;
    }

    /**
     * Approve a reservation.
     *
     * @param redirect of type RedirectAttributes
     * @param key      of type String
     * @param payment  of type PaymentMethod
     *
     * @return String
     */
    @PostMapping("/approve/{key}/{payment}")
    public String approve(RedirectAttributes redirect, @PathVariable String key, @PathVariable PaymentMethod payment) {
        try {
            Order order = orderService.getByReference(key);
            order.setPaymentMethod(payment);
            orderService.updateOrderStatus(order, OrderStatus.PAID);

            redirect.addFlashAttribute(FLASH_SUCCESS, "Order #" + order.getId() + " has been approved!");
        } catch (EventsException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());
        }

        return "redirect:/administrator/orders/view/" + key;
    }
}
