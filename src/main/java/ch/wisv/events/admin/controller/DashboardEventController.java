package ch.wisv.events.admin.controller;

import ch.wisv.events.core.service.committee.CommitteeService;
import ch.wisv.events.core.exception.normal.EventInvalidException;
import ch.wisv.events.core.exception.normal.EventNotFoundException;
import ch.wisv.events.admin.utils.DataTablesPaging;
import ch.wisv.events.admin.utils.DataTablesResponse;
import ch.wisv.events.admin.utils.Csv;
import ch.wisv.events.admin.utils.EventTableRow;
import ch.wisv.events.utils.HtmlSanitizer;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.event.EventOverviewRow;
import ch.wisv.events.core.model.event.EventStatus;
import ch.wisv.events.core.model.ticket.Ticket;
import ch.wisv.events.core.model.ticket.TicketStatus;
import ch.wisv.events.core.model.webhook.WebhookTrigger;
import ch.wisv.events.core.repository.EventOverviewPeriod;
import ch.wisv.events.core.service.attendance.AttendanceService;
import ch.wisv.events.core.service.attendance.NotCheckedIn;
import ch.wisv.events.core.service.document.DocumentService;
import ch.wisv.events.core.service.event.EventService;
import ch.wisv.events.core.service.ticket.TicketService;
import ch.wisv.events.core.webhook.WebhookPublisher;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * DashboardEventController class.
 */
@Controller
@RequestMapping(value = "/administrator/events")
@PreAuthorize("hasRole('ADMIN')")
public class DashboardEventController extends DashboardController {

    /** EventService. */
    private final EventService eventService;

    /** Cleans the event description HTML for display. */
    private final HtmlSanitizer htmlSanitizer;

    /** TicketService. */
    private final TicketService ticketService;

    /** WebhookPublisher. */
    private final WebhookPublisher webhookPublisher;

    /** DocumentService. */
    private final DocumentService documentService;

    /** Who showed up, for the export of ticket holders who haven't been checked in. */
    private final AttendanceService attendanceService;

    /** CommitteeService. */
    private final CommitteeService committeeService;

    /**
     * DashboardEventController constructor.
     *
     * @param eventService     of type EventService
     * @param ticketService    of type TicketService
     * @param webhookPublisher of type WebhookPublisher
     * @param documentService  of type DocumentService
     * @param htmlSanitizer    of type HtmlSanitizer
     * @param attendanceService of type AttendanceService
     */
    public DashboardEventController(
            EventService eventService,
            TicketService ticketService,
            WebhookPublisher webhookPublisher,
            DocumentService documentService,
            HtmlSanitizer htmlSanitizer,
            AttendanceService attendanceService,
            CommitteeService committeeService
    ) {
        this.committeeService = committeeService;
        this.eventService = eventService;
        this.ticketService = ticketService;
        this.webhookPublisher = webhookPublisher;
        this.documentService = documentService;
        this.htmlSanitizer = htmlSanitizer;
        this.attendanceService = attendanceService;
    }

    /**
     * Get request on "/administrator/events/" will show overview of all Events.
     *
     * @param model of type Model
     *
     * @return path to Thymeleaf template
     */
    @GetMapping()
    public String index() {
        // Rows are loaded page by page from /administrator/events/data by DataTables.
        return "admin/events/index";
    }

    /**
     * DataTables server-side endpoint for the events overview: one page of events, searched and sorted in the
     * database. Only the title (column 0) and start (column 1) columns are sortable; the default is start descending.
     * The page asks for upcoming events by default (sorted start ascending, so the next event comes first).
     *
     * @param draw        DataTables draw counter, echoed back
     * @param start       offset of the first row
     * @param length      page size, 1..DataTablesPaging.MAX_PAGE_SIZE (anything else is rejected with 400, so offsets stay aligned)
     * @param search      free-text search
     * @param orderColumn index of the column to sort on
     * @param orderDir    "asc" or "desc"
     * @param period      "upcoming", "past" or "all" (the default; unknown values also mean all)
     *
     * @return DataTablesResponse with EventTableRow rows
     */
    @GetMapping("/data")
    @ResponseBody
    public DataTablesResponse<EventTableRow> data(
            @RequestParam(defaultValue = "0") int draw,
            @RequestParam(defaultValue = "0") int start,
            @RequestParam(defaultValue = "50") int length,
            @RequestParam(name = "search[value]", required = false) String search,
            @RequestParam(name = "order[0][column]", defaultValue = "1") int orderColumn,
            @RequestParam(name = "order[0][dir]", defaultValue = "desc") String orderDir,
            @RequestParam(required = false) String period
    ) {
        String sortProperty = orderColumn == 0 ? "title" : "start";
        Sort sort = Sort.by(DataTablesPaging.direction(orderDir), sortProperty).and(Sort.by(Sort.Direction.DESC, "id"));
        Pageable pageable = DataTablesPaging.pageable(start, length, sort);

        LocalDateTime now = LocalDateTime.now();
        Page<EventOverviewRow> page = eventService.getOverview(
                search, EventOverviewPeriod.fromParameter(period), now, pageable
        );
        long total = DataTablesPaging.isSearch(search) ? eventService.count() : page.getTotalElements();

        return new DataTablesResponse<>(
                draw, total, page.getTotalElements(), page.getContent().stream().map(row -> EventTableRow.of(row, now, committeeService::displayName)).toList()
        );
    }

    /**
     * Get request on "/administrator/events/view/{key}" will show page to view an Event.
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
            Event event = eventService.getByKey(key);
            model.addAttribute(OBJ_EVENT, event);
            model.addAttribute("eventDescription", htmlSanitizer.safe(event.getDescription()));
            model.addAttribute("attendance", eventService.getAttendance(event));
            model.addAttribute("revenue", event.getProducts().stream()
                    .mapToDouble(product -> product.getCost() * product.getSold()).sum());

            return "admin/events/view";
        } catch (EventNotFoundException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());

            return "redirect:/administrator/events";
        }
    }

    /**
     * Get request on "/administrator/events/create/" will show page to create Event.
     *
     * @param model of type Model
     *
     * @return path to Thymeleaf template
     */
    @GetMapping("/create")
    public String create(Model model) {
        if (!model.containsAttribute(OBJ_EVENT)) {
            model.addAttribute(OBJ_EVENT, new Event());
        }

        return "admin/events/event";
    }

    /**
     * Post request to create a new Event.
     *
     * @param redirect of type RedirectAttributes
     * @param event    of type Event
     * @param file     of type MultipartFile
     *
     * @return redirect
     */
    @PostMapping("/create")
    public String create(RedirectAttributes redirect, @ModelAttribute Event event, @RequestParam("file") MultipartFile file) {
        try {
            this.storeImage(event, file);
            if (event.getExternalProductUrl() != null && event.getExternalProductUrl().length() == 0){
               event.setExternalProductUrl(null);
            }
            eventService.create(event);
            redirect.addFlashAttribute(FLASH_SUCCESS, "Event " + event.getTitle() + " has been created!");

            if (event.getPublished() == EventStatus.PUBLISHED) {
                this.webhookPublisher.createWebhookTask(WebhookTrigger.EVENT_CREATE_UPDATE, event);
            }

            return "redirect:/administrator/events";
        } catch (EventInvalidException | IOException e) {
            redirect.addFlashAttribute(OBJ_EVENT, event);
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());

            return "redirect:/administrator/events/create";
        }
    }

    /**
     * Get request on "/administrator/events/edit/{key}" will show the edit page to edit Event with requested key.
     *
     * @param model of type Model
     * @param redirect of type RedirectAttributes
     * @param key   of type String
     *
     * @return path to Thymeleaf template
     */
    @GetMapping("/edit/{key}")
    public String edit(Model model, RedirectAttributes redirect, @PathVariable String key) {
        try {
            if (!model.containsAttribute(OBJ_EVENT)) {
                model.addAttribute(OBJ_EVENT, eventService.getByKey(key));
            }

            return "admin/events/event";
        } catch (EventNotFoundException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());

            return "redirect:/administrator/events";
        }
    }

    /**
     * Post request to update an Event.
     *
     * @param redirect of type RedirectAttributes
     * @param event    of type Event
     * @param key      of type String
     * @param file     of type MultipartFile
     *
     * @return redirect
     */
    @PostMapping("/edit/{key}")
    public String update(
            RedirectAttributes redirect,
            @ModelAttribute Event event,
            @PathVariable String key,
            @RequestParam("file") MultipartFile file
    ) {
        try {
            this.storeImage(event, file);
            event.setKey(key);
            if (event.getExternalProductUrl() != null && event.getExternalProductUrl().length() == 0){
               event.setExternalProductUrl(null);
            }
            Event updatedEvent = eventService.update(event);
            redirect.addFlashAttribute(FLASH_SUCCESS, "Event changes saved!");

            if (updatedEvent.getPublished() == EventStatus.PUBLISHED) {
                this.webhookPublisher.createWebhookTask(WebhookTrigger.EVENT_CREATE_UPDATE, updatedEvent);
            } else {
                this.webhookPublisher.createWebhookTask(WebhookTrigger.EVENT_DELETE, updatedEvent);
            }

            return "redirect:/administrator/events/view/" + event.getKey();
        } catch (EventNotFoundException | EventInvalidException | IOException e) {
            redirect.addFlashAttribute(OBJ_EVENT, event);
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());

            return "redirect:/administrator/events/edit/" + event.getKey();
        }
    }

    /**
     * Method overview ...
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
            Event event = eventService.getByKey(key);
            List<Ticket> tickets = event.getProducts().stream()
                    .flatMap(product -> ticketService.getAllByProduct(product).stream())
                    .collect(Collectors.toList());

            model.addAttribute(OBJ_EVENT, event);
            model.addAttribute(OBJ_TICKETS, tickets);
            model.addAttribute("attendance", eventService.getAttendance(event));
            return "admin/events/overview";
        } catch (EventNotFoundException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());

            return "redirect:/administrator/events";
        }
    }

    /**
     *
     */
    @GetMapping(value = "/overview/csv/{key}", produces = "text/csv")
    public HttpEntity<? extends Object> csvExport(@PathVariable String key) {
        try {
            Event event = eventService.getByKey(key);
            List<Ticket> tickets = event.getProducts().stream()
                    .flatMap(product -> ticketService.getAllByProduct(product).stream())
                    .collect(Collectors.toList());
            String csvData = tickets.stream()
                    .map(t -> t.getOwner().getName() + ";" + t.getOwner().getEmail() + ";" + (t.getStatus() == TicketStatus.SCANNED ? "Yes" : "No") + ";" + t.getProduct().title)
                    .collect(Collectors.joining("\n"));
            csvData = "Name;Email;Scanned;Product\n" + csvData;
            InputStream bufferedInputStream = new ByteArrayInputStream(csvData.getBytes(StandardCharsets.UTF_8));
            InputStreamResource fileInputStream = new InputStreamResource(bufferedInputStream);

            String filename = event.getTitle() + "_export.csv";

            // setting HTTP headers
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename);
            // defining the custom Content-Type
            headers.set(HttpHeaders.CONTENT_TYPE, "text/csv");

            return new ResponseEntity<>(
                    fileInputStream,
                    headers,
                    HttpStatus.OK
            );
        } catch (EventNotFoundException e) {
            HttpHeaders headers = new HttpHeaders();
            headers.add("Location", "/administrator/events/");
            return new ResponseEntity<String>(headers,HttpStatus.FOUND);
        }
    }

    /**
     * CSV with the contact details of everyone who has a ticket for the event but none of whose tickets has been
     * scanned (yet), e.g. to e-mail them a reminder to come. One line per person.
     *
     * @param key event key
     * @return the CSV file, or a redirect to the events overview if the event doesn't exist
     */
    @GetMapping(value = {"/overview/csv/{key}/not-checked-in", "/overview/csv/{key}/not-checked-in/"}, produces = "text/csv")
    public ResponseEntity<?> notCheckedInCsvExport(@PathVariable String key) {
        try {
            Event event = eventService.getByKey(key);
            StringBuilder csv = new StringBuilder(Csv.line(List.of("Name", "Email", "Tickets", "Products"))).append('\n');
            for (NotCheckedIn person : attendanceService.getNotCheckedIn(event)) {
                csv.append(Csv.line(List.of(
                        person.name(), person.email(), person.tickets(), String.join(", ", person.products())
                ))).append('\n');
            }

            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.CONTENT_DISPOSITION,
                    "attachment; filename=\"" + Csv.fileName(event.getTitle(), "not_checked_in.csv") + "\"");
            headers.set(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8");
            // A byte order mark, so Excel reads names with accents as UTF-8.
            return new ResponseEntity<>(("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
        } catch (EventNotFoundException e) {
            HttpHeaders headers = new HttpHeaders();
            headers.add("Location", "/administrator/events/");
            return new ResponseEntity<String>(headers, HttpStatus.FOUND);
        }
    }

    /**
     * Post request to delete event by Key.
     *
     * @param redirect of type RedirectAttributes
     * @param key      PathVariable key of the Event
     *
     * @return redirect
     */
    @PostMapping("/delete/{key}")
    public String deleteEvent(RedirectAttributes redirect, @PathVariable String key) {
        try {
            Event event = eventService.getByKey(key);
            eventService.delete(event);
            webhookPublisher.createWebhookTask(WebhookTrigger.EVENT_DELETE, event);
            redirect.addFlashAttribute(FLASH_SUCCESS, "Event " + event.getTitle() + " has been deleted!");
        } catch (EventNotFoundException e) {
            redirect.addFlashAttribute(FLASH_ERROR, "Event with key not-found not found!");
        }

        return "redirect:/administrator/events";
    }

    /** Content types accepted for event images. */
    private static final Set<String> IMAGE_TYPES = Set.of("image/png", "image/jpeg", "image/gif", "image/webp");

    /**
     * Store an uploaded image and attach it to the event. Does nothing when no file was chosen.
     *
     * @param event of type Event
     * @param file  of type MultipartFile
     *
     * @throws EventInvalidException when the file is not an image
     * @throws IOException           when the file cannot be read
     */
    private void storeImage(Event event, MultipartFile file) throws EventInvalidException, IOException {
        if (file.isEmpty()) {
            return;
        }

        // Set.of(...).contains(null) throws, and a multipart part may have no content type.
        if (file.getContentType() == null || !IMAGE_TYPES.contains(file.getContentType())) {
            throw new EventInvalidException("The image must be a PNG, JPEG, GIF or WebP file.");
        }

        eventService.addDocumentImage(event, documentService.storeDocument(file));
    }
}
