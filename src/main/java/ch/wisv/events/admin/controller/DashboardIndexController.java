package ch.wisv.events.admin.controller;

import ch.wisv.events.core.admin.Attendance;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.repository.EventRepository;
import ch.wisv.events.core.service.customer.CustomerService;
import ch.wisv.events.core.service.event.EventService;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * DashboardController.
 */
@Controller
@RequestMapping(value = "/administrator")
@PreAuthorize("hasRole('ADMIN')")
public class DashboardIndexController extends DashboardController {

    /** EventService. */
    private final EventService eventService;

    /** CustomerService. */
    private final CustomerService customerService;

    /** EventRepository. */
    private final EventRepository eventRepository;

    /**
     * DashboardController constructor.
     *
     * @param eventService    of type EventService
     * @param customerService of type CustomerService
     * @param eventRepository   of type eventRepository
     */
    @Autowired
    public DashboardIndexController(
            EventService eventService, CustomerService customerService, EventRepository eventRepository
    ) {
        this.eventService = eventService;
        this.customerService = customerService;
        this.eventRepository = eventRepository;
    }

    /**
     * Get request on "/" will show index.
     *
     * @param model SpringUI Model
     *
     * @return path to Thymeleaf template
     */
    @GetMapping()
    public String index(Model model) {
        List<Event> upcomingEvents = this.determineUpcomingEvents();

        long totalEvents = this.eventService.count();
        model.addAttribute("totalEvents", totalEvents);
        model.addAttribute("increaseEvents", this.calculateChangePercentage(this.determineTotalEventsOfMonth(1), this.determineTotalEventsOfMonth(0)));

        long totalCustomers = this.customerService.count();
        model.addAttribute("totalCustomers", totalCustomers);
        model.addAttribute("increaseCustomers", this.calculateChangePercentage(totalCustomers - this.determineTotalCustomersLastMonth(), totalCustomers));

        // The past month, compared with the same month a year earlier (the previous board).
        LocalDateTime now = LocalDateTime.now();
        Attendance attCurrBoard = this.eventRepository.getAttendanceFromEventsInDateRange(now.minusMonths(1), now);
        Attendance attLastBoard =
                this.eventRepository.getAttendanceFromEventsInDateRange(now.minusYears(1).minusMonths(1), now.minusYears(1));

        Double attendanceRate = attCurrBoard.getTicketsCount() != 0 ? attCurrBoard.getPercentageScanned() : null;
        Double attendanceRateLastYear = attLastBoard.getTicketsCount() != 0 ? attLastBoard.getPercentageScanned() : null;

        model.addAttribute("averageAttendanceRate", attendanceRate);
        // Difference in percentage points, e.g. 75% now against 70% a year ago is +5.
        model.addAttribute(
                "changeAttendanceRate",
                attendanceRate != null && attendanceRateLastYear != null
                        ? Math.round((attendanceRate - attendanceRateLastYear) * 10.d) / 10.d
                        : null
        );

        model.addAttribute("upcoming", upcomingEvents);
        model.addAttribute("previous", this.determinePreviousEventAttendance());

        return "admin/index";
    }

    /**
     * The change from previous to current in percent, rounded to one decimal, e.g. 12.5 for a 12.5% increase.
     *
     * @param previous of type double
     * @param current  of type double
     *
     * @return the change in percent, or null when there is nothing to compare with (previous is 0)
     */
    static Double calculateChangePercentage(double previous, double current) {
        if (previous == 0) {
            return null;
        }

        return Math.round((current - previous) / previous * 1000.d) / 10.d;
    }

    /**
     * Method determinePreviousEventAttendance ...
     *
     * @return HashMap
     */
    private HashMap<Event, Double> determinePreviousEventAttendance() {
        HashMap<Event, Double> events = new HashMap<>();

        this.eventService.getPreviousEventsLastTwoWeeks().forEach(event -> events.put(event, eventService.getAttendance(event).getPercentageScanned()));

        return events;
    }

    /**
     * Method determineTotalCustomersLastMonth ...
     *
     * @return int
     */
    private int determineTotalCustomersLastMonth() {
        return (int) this.customerService.countAllCustomerCreatedAfter(LocalDateTime.now().minusMonths(1));
    }

    /**
     * Determine the total amount of events in a month period.
     *
     * @param yearsBack The amount of years you want to look back
     *
     * @return double
     */
    private double determineTotalEventsOfMonth(int yearsBack) {
        return (double) this.eventService.getCountOfAllBetween(LocalDateTime.now().minusMonths(1).minusYears(yearsBack), LocalDateTime.now().minusYears(yearsBack));
    }

    /**
     * Method determineUpcomingEvents ...
     *
     * @return List
     */
    private List<Event> determineUpcomingEvents() {
        return this.eventService.getUpcoming().stream().filter(event -> event.getStart().isBefore(LocalDateTime.now().plusWeeks(2))).collect(
                Collectors.toList());
    }
}
