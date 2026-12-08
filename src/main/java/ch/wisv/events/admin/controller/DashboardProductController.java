package ch.wisv.events.admin.controller;

import ch.wisv.events.admin.utils.DataTablesPaging;
import ch.wisv.events.admin.utils.DataTablesResponse;
import ch.wisv.events.admin.utils.ProductTableRow;
import ch.wisv.events.core.exception.normal.EventNotFoundException;
import ch.wisv.events.core.exception.normal.ProductInvalidException;
import ch.wisv.events.core.exception.normal.ProductNotFoundException;
import ch.wisv.events.core.exception.runtime.ProductAlreadyLinkedException;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.product.Product;
import ch.wisv.events.core.model.product.ProductOverviewRow;
import ch.wisv.events.core.model.webhook.WebhookTrigger;
import ch.wisv.events.core.repository.EventOverviewPeriod;
import ch.wisv.events.core.service.event.EventService;
import ch.wisv.events.core.service.product.ProductService;
import ch.wisv.events.core.service.ticket.TicketService;
import ch.wisv.events.core.webhook.WebhookPublisher;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * DashboardProductController.
 */
@Controller
@RequestMapping("/administrator/products")
@PreAuthorize("hasRole('ADMIN')")
public class DashboardProductController extends DashboardController {

    /** ProductService. */
    private final ProductService productService;

    /** TicketService. */
    private final TicketService ticketService;

    /** WebhookPublisher. */
    private final WebhookPublisher webhookPublisher;

    /** EventService. */
    private final EventService eventService;

    /**
     * DashboardProductController constructor.
     *
     * @param productService   of type ProductService.
     * @param ticketService    of type TicketService.
     * @param webhookPublisher of type WebhookPublisher.
     * @param eventService     of type EventService.
     */
    @Autowired
    public DashboardProductController(
            ProductService productService, TicketService ticketService, WebhookPublisher webhookPublisher,
            EventService eventService
    ) {
        this.productService = productService;
        this.ticketService = ticketService;
        this.webhookPublisher = webhookPublisher;
        this.eventService = eventService;
    }

    /**
     * The event to go back to after editing a ticket from the event editor, or null. Only an existing event's key is
     * accepted, so the redirect can never point anywhere else.
     */
    private Event returnToEvent(String returnTo) {
        if (returnTo == null || returnTo.isBlank()) {
            return null;
        }
        try {
            return eventService.getByKey(returnTo);
        } catch (EventNotFoundException e) {
            return null;
        }
    }

    /**
     * Get request for ProductOverview. The table rows are loaded separately from {@link #data}.
     *
     * @return thymeleaf template path
     */
    @GetMapping
    public String index() {
        return "admin/products/index";
    }

    /**
     * Rows of the product overview table, one page at a time (DataTables server-side processing protocol).
     *
     * @param draw        DataTables draw counter, echoed back
     * @param start       offset of the first row
     * @param length      page size, 1..DataTablesPaging.MAX_PAGE_SIZE (anything else is rejected with 400)
     * @param search      search box value, words that must all occur in the title
     * @param orderColumn index of the column to sort on: 1 = event start, 2 = cost, anything else = title
     * @param orderDir    "asc" or "desc"
     * @param period      "upcoming" or "past" (by the end of the product's event), or "all" (the default; also for
     *                    unknown values)
     *
     * @return DataTables response with the requested page
     */
    @GetMapping("/data")
    @ResponseBody
    public DataTablesResponse<ProductTableRow> data(
            @RequestParam(defaultValue = "0") int draw,
            @RequestParam(defaultValue = "0") int start,
            @RequestParam(defaultValue = "50") int length,
            @RequestParam(name = "search[value]", required = false) String search,
            @RequestParam(name = "order[0][column]", defaultValue = "0") int orderColumn,
            @RequestParam(name = "order[0][dir]", defaultValue = "asc") String orderDir,
            @RequestParam(required = false) String period
    ) {
        String sortProperty = switch (orderColumn) {
            case 1 -> "eventStart";
            case 2 -> "cost";
            default -> "title";
        };
        Sort sort = Sort.by(DataTablesPaging.direction(orderDir), sortProperty).and(Sort.by(Sort.Direction.ASC, "id"));
        Pageable pageable = DataTablesPaging.pageable(start, length, sort);

        LocalDateTime now = LocalDateTime.now();
        Page<ProductOverviewRow> page = productService.getOverview(
                search, EventOverviewPeriod.fromParameter(period), now, pageable
        );
        long total = DataTablesPaging.isSearch(search) ? productService.count() : page.getTotalElements();

        return new DataTablesResponse<>(
                draw, total, page.getTotalElements(),
                page.getContent().stream().map(row -> ProductTableRow.of(row, now)).toList()
        );
    }

    /**
     * Get request for showing Product overview.
     *
     * @param model    of type Model
     * @param redirect of type RedirectAttributes
     * @param key      of type String
     *
     * @return String
     */
    @GetMapping("/view/{key}")
    public String view(Model model, RedirectAttributes redirect, @PathVariable String key) {
        try {
            model.addAttribute(OBJ_PRODUCT, productService.getByKey(key));

            return "admin/products/view";
        } catch (ProductNotFoundException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());

            return "redirect:/administrator/products";
        }
    }

    /**
     * Get request to create a Product.
     *
     * @param model SpringUI model
     *
     * @return thymeleaf template path
     */
    @GetMapping("/create")
    public String create(Model model) {
        if (!model.containsAttribute(OBJ_PRODUCT)) {
            model.addAttribute(OBJ_PRODUCT, new Product());
        }

        return "admin/products/product";
    }

    /**
     * Post request to create a Product.
     *
     * @param product  Product product attr.
     * @param redirect Spring RedirectAttributes
     *
     * @return redirect
     */
    @PostMapping("/create")
    public String create(RedirectAttributes redirect, @ModelAttribute Product product) {
        try {
            if (product.getRedirectUrl() != null && product.getRedirectUrl().length() == 0){
               product.setRedirectUrl(null);
            }
            productService.create(product);
            webhookPublisher.createWebhookTask(WebhookTrigger.PRODUCT_CREATE_UPDATE, product);
            redirect.addFlashAttribute(FLASH_SUCCESS, "Product with title " + product.getTitle() + " has been created!");

            return "redirect:/administrator/products/view/" + product.getKey();
        } catch (ProductInvalidException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());
            redirect.addFlashAttribute(OBJ_PRODUCT, product);

            return "redirect:/administrator/products/create";
        }
    }

    /**
     * Get request to edit a Product or if the key does not exists it will redirect to the
     * Product Overview page.
     *
     * @param model    of type Model
     * @param redirect of type RedirectAttributes
     * @param key      of type String
     * @param returnTo optional key of the event whose editor this ticket was opened from
     *
     * @return thymeleaf template path
     */
    @GetMapping({"/edit/{key}","/edit/{key}/"})
    public String edit(Model model, RedirectAttributes redirect, @PathVariable String key,
                       @RequestParam(name = "returnTo", required = false) String returnTo) {
        try {
            model.addAttribute("returnToEvent", returnToEvent(returnTo));
            if (!model.containsAttribute(OBJ_PRODUCT)) {
                model.addAttribute(OBJ_PRODUCT, productService.getByKey(key));
            }
            if (!model.containsAttribute(OBJ_PARENT_PRODUCTS)) {
                model.addAttribute(OBJ_PARENT_PRODUCTS,
                        productService.getPossibleParentProductsByProduct(
                                (Product) model.getAttribute(OBJ_PRODUCT)
                        )
                );
            }

            return "admin/products/product";
        } catch (ProductNotFoundException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());

            return "redirect:/administrator/products";
        }
    }

    /**
     * Method edit post request to update an existing Product.
     *
     * @param redirect of type RedirectAttributes
     * @param product  of type Product
     * @param key      of type String
     * @param returnTo optional key of the event whose editor this ticket was opened from
     *
     * @return String
     */
    @PostMapping({"/edit/{key}","/edit/{key}/"})
    public String update(RedirectAttributes redirect, @ModelAttribute Product product, @PathVariable String key,
                         @RequestParam(name = "returnTo", required = false) String returnTo) {
        Event returnToEvent = returnToEvent(returnTo);
        try {
            product.setKey(key);
            if (product.getRedirectUrl() != null && product.getRedirectUrl().length() == 0){
                product.setRedirectUrl(null);
            }
            Product updatedProduct = productService.update(product);
            webhookPublisher.createWebhookTask(WebhookTrigger.PRODUCT_CREATE_UPDATE, updatedProduct);
            if (returnToEvent != null) {
                redirect.addFlashAttribute(FLASH_SUCCESS, "Ticket \"" + updatedProduct.getTitle() + "\" has been saved.");

                return "redirect:/administrator/events/edit/" + returnToEvent.getKey();
            }
            redirect.addFlashAttribute(FLASH_SUCCESS, "Product changes have been saved!");

            return "redirect:/administrator/products/view/" + product.getKey();
        } catch (ProductNotFoundException | ProductInvalidException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());
            redirect.addFlashAttribute(OBJ_PRODUCT, product);

            return "redirect:/administrator/products/edit/" + product.getKey()
                    + (returnToEvent == null ? "" : "?returnTo=" + returnToEvent.getKey());
        }
    }

    /**
     * Method overview will show a list of the users with this product.
     *
     * @param model    of type Model
     * @param redirect of type RedirectAttributes
     * @param key      of type String
     *
     * @return String
     */
    @GetMapping("/overview/{key}")
    public String overview(Model model, RedirectAttributes redirect, @PathVariable String key) {
        try {
            Product product = productService.getByKey(key);

            model.addAttribute(OBJ_TICKETS, ticketService.getAllByProduct(product));
            model.addAttribute(OBJ_PRODUCT, product);

            return "admin/products/overview";
        } catch (ProductNotFoundException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());

            return "redirect:/administrator/products";
        }
    }

    /**
     * Post request to delete a Product.
     *
     * @param redirectAttributes Spring RedirectAttributes
     * @param key                key of a Product
     *
     * @return redirect
     */
    @PostMapping("/delete/{key}")
    public String delete(RedirectAttributes redirectAttributes, @PathVariable String key) {
        Product product;
        try {
            product = productService.getByKey(key);
        } catch (ProductNotFoundException e) {
            redirectAttributes.addFlashAttribute(FLASH_ERROR, e.getMessage());

            return "redirect:/administrator/products";
        }

        try {
            productService.delete(product);
        } catch (ProductAlreadyLinkedException e) {
            redirectAttributes.addFlashAttribute(FLASH_ERROR, "Product " + product.getTitle()
                    + " is still part of an event or another product. Remove it there first, then delete it.");

            return "redirect:/administrator/products/view/" + product.getKey();
        } catch (DataIntegrityViolationException e) {
            redirectAttributes.addFlashAttribute(FLASH_ERROR, "Product " + product.getTitle()
                    + " can't be deleted, because orders, tickets or other products still refer to it.");

            return "redirect:/administrator/products/view/" + product.getKey();
        }

        webhookPublisher.createWebhookTask(WebhookTrigger.PRODUCT_DELETE, product);
        redirectAttributes.addFlashAttribute(FLASH_SUCCESS, "Product " + product.getTitle() + " has been deleted!");

        return "redirect:/administrator/products";
    }
}
