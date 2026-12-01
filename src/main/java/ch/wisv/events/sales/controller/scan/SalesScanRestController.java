package ch.wisv.events.sales.controller.scan;

import ch.wisv.events.core.admin.Attendance;
import ch.wisv.events.core.exception.normal.EventsException;
import ch.wisv.events.core.exception.normal.TicketNotFoundException;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.ticket.Ticket;
import ch.wisv.events.core.model.ticket.TicketStatus;
import ch.wisv.events.core.service.auth.AuthenticationService;
import ch.wisv.events.core.service.event.EventService;
import ch.wisv.events.core.service.ticket.TicketService;
import static ch.wisv.events.utils.ResponseEntityBuilder.createResponseEntity;
import java.util.Objects;

import ch.wisv.events.sales.model.ScanDto;
import ch.wisv.events.sales.service.SalesService;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * SalesScanRestController.
 */
@RestController
@RequestMapping(value = "/api/v1/sales/scan/event/{key}")
@PreAuthorize("hasRole('USER')")
public class SalesScanRestController {

    /** Unique code length. */
    private static final int UNIQUE_CODE_LEGACY_LENGTH = 6;
    private static final int UNIQUE_CODE_UUID_LENGTH = 36;

    /** Barcode length. */
    private static final int BARCODE_LENGTH = 13;

    /** EventService. */
    private final EventService eventService;

    /** TicketService. */
    private final TicketService ticketService;
    /** AuthenticationService. */
    private final AuthenticationService authenticationService;
    /** SalesService. */
    private final SalesService salesService;

    /**
     * SalesScanRestController.
     *
     * @param eventService          of type EventService
     * @param ticketService         of type TicketService
     * @param authenticationService of type AuthenticationService
     * @param salesService          of type SalesService
     */
    public SalesScanRestController(
            EventService eventService,
            TicketService ticketService,
            AuthenticationService authenticationService,
            SalesService salesService
    ) {
        this.eventService = eventService;
        this.ticketService = ticketService;
        this.authenticationService = authenticationService;
        this.salesService = salesService;
    }

    /**
     * @param key     of type String
     * @param barcode of type String
     *
     * @return String
     */
    @PostMapping("/barcode")
    public ResponseEntity barcodeScanner(@PathVariable String key, @RequestParam("barcode") String barcode) {
        if (barcode.length() != BARCODE_LENGTH) {
            return createResponseEntity(HttpStatus.BAD_REQUEST, "Invalid EAN 13 barcode length!");
        }

        String uniqueCode = barcode.substring(barcode.length() - (UNIQUE_CODE_LEGACY_LENGTH + 1), barcode.length() - 1);

        return this.handleScanTicket(key, uniqueCode);
    }

    /**
     * @param key  of type String
     * @param code of type String
     *
     * @return String
     */
    @PostMapping("/code")
    public ResponseEntity codeScanner(@PathVariable String key, @RequestParam("code") String code) {
        if (code.length() != UNIQUE_CODE_UUID_LENGTH && code.length() != UNIQUE_CODE_LEGACY_LENGTH) {
            return createResponseEntity(HttpStatus.BAD_REQUEST, "Invalid unique code length!");
        }

        return this.handleScanTicket(key, code);
    }

    /**
     * Find tickets of the event by (part of) the holder's name, for people who can't show their QR code. Each result
     * carries the ticket's code, which can then be checked in with {@link #codeScanner}.
     *
     * @param key  event key
     * @param name part of the holder's name
     *
     * @return ResponseEntity with at most 20 tickets
     */
    @GetMapping("/search")
    public ResponseEntity searchByName(@PathVariable String key, @RequestParam("name") String name) {
        try {
            Event event = eventService.getByKey(key);
            if (!salesService.hasAccessToEvent(authenticationService.getCurrentCustomer(), event)) {
                return createResponseEntity(HttpStatus.FORBIDDEN, "You do not have access to this event.");
            }

            JSONArray tickets = new JSONArray();
            for (Ticket ticket : ticketService.searchByEventAndOwnerName(event, name)) {
                JSONObject row = new JSONObject();
                row.put("name", ticket.getOwner().getName());
                row.put("product", ticket.getProduct().getTitle());
                row.put("scanned", ticket.getStatus() != TicketStatus.OPEN);
                row.put("code", ticket.getUniqueCode());
                tickets.add(row);
            }
            JSONObject json = new JSONObject();
            json.put("tickets", tickets);

            return createResponseEntity(HttpStatus.OK, tickets.size() + " ticket(s) found", json);
        } catch (EventsException e) {
            return createResponseEntity(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    /**
     * Scan a Ticket using a unique code.
     *
     * @param event      of type Event
     * @param uniqueCode of type String
     *
     * @return Ticket
     *
     * @throws EventsException when Ticket is not found or ticket has already been scanned
     */
    private Ticket getTicketByUniqueCode(Event event, String uniqueCode) throws EventsException {
        return event.getProducts().stream()
                .map(product -> {
                    try {
                        return ticketService.getByUniqueCode(product, uniqueCode);
                    } catch (TicketNotFoundException ignored) {
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .findFirst()
                .orElseThrow(() -> new TicketNotFoundException("Ticket does not exist."));
    }

    /**
     * Handle scan Tickets.
     *
     * @param key  of type String
     * @param code of type String
     *
     * @return String
     */
    private ResponseEntity handleScanTicket(String key, String code) {
        JSONObject json = new JSONObject();

        try {
            Event event = eventService.getByKey(key);
            Customer currentUser = authenticationService.getCurrentCustomer();
            if (!salesService.hasAccessToEvent(currentUser, event)) {
                return createResponseEntity(HttpStatus.FORBIDDEN, "You do not have access to this event.");
            }
            Ticket ticket = this.getTicketByUniqueCode(event, code);
            ScanDto scan = new ScanDto(ticket.getProduct().getTitle(), ticket.getOwner().getName());

            json.put("ticket", scan);

            boolean firstScan = ticket.getStatus() == TicketStatus.OPEN;
            if (firstScan) {
                ticketService.updateStatus(ticket, TicketStatus.SCANNED);
            }
            // Running count for the door staff: "312 of 1540 checked in".
            Attendance attendance = eventService.getAttendance(event);
            json.put("checkedIn", attendance.getScannedCount());
            json.put("total", attendance.getTicketsCount());

            return firstScan
                    ? createResponseEntity(HttpStatus.OK, "Ticket scan successful", json)
                    : createResponseEntity(HttpStatus.ALREADY_REPORTED, "Ticket has already been scanned", json);
        } catch (EventsException e) {
            return createResponseEntity(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

}
