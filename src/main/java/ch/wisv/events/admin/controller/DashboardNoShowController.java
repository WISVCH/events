package ch.wisv.events.admin.controller;

import ch.wisv.events.admin.utils.NoShowTableRow;
import ch.wisv.events.core.service.attendance.AttendanceService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * Overview of members who often have a ticket but don't show up, based on scanned tickets.
 */
@Controller
@RequestMapping("/administrator/no-shows")
@PreAuthorize("hasRole('ADMIN')")
public class DashboardNoShowController extends DashboardController {

    /** Periods that can be chosen, in months; 0 means all events. */
    static final List<Integer> PERIODS = List.of(3, 6, 12, 24, 0);

    static final int DEFAULT_MONTHS = 12;

    static final int DEFAULT_MIN_EVENTS = 3;

    private final AttendanceService attendanceService;

    public DashboardNoShowController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    /**
     * The no-shows page with its filter form; the table rows are loaded from {@link #data}.
     *
     * @param model  model
     * @param months period in months (see {@link #PERIODS}; other values mean the default)
     * @param free   only count free tickets
     * @param min    minimum number of events with a ticket, 1..50
     * @return template
     */
    @GetMapping
    public String index(
            Model model,
            @RequestParam(defaultValue = "" + DEFAULT_MONTHS) int months,
            @RequestParam(defaultValue = "false") boolean free,
            @RequestParam(defaultValue = "" + DEFAULT_MIN_EVENTS) int min
    ) {
        model.addAttribute("months", validMonths(months));
        model.addAttribute("free", free);
        model.addAttribute("min", validMin(min));
        model.addAttribute("periods", PERIODS);
        return "admin/noshows/index";
    }

    /**
     * The table rows for the chosen filters, for DataTables (sorted, searched and paged in the browser).
     *
     * @param months period in months
     * @param free   only count free tickets
     * @param min    minimum number of events with a ticket
     * @return {"data": rows}
     */
    @GetMapping("/data")
    @ResponseBody
    public Map<String, List<NoShowTableRow>> data(
            @RequestParam(defaultValue = "" + DEFAULT_MONTHS) int months,
            @RequestParam(defaultValue = "false") boolean free,
            @RequestParam(defaultValue = "" + DEFAULT_MIN_EVENTS) int min
    ) {
        LocalDateTime now = LocalDateTime.now();
        int period = validMonths(months);
        LocalDateTime since = period == 0 ? LocalDateTime.of(1970, 1, 1, 0, 0) : now.minusMonths(period);

        List<NoShowTableRow> rows = attendanceService.getNoShows(since, free, validMin(min), now).stream()
                .map(NoShowTableRow::of)
                .toList();
        return Map.of("data", rows);
    }

    private static int validMonths(int months) {
        return PERIODS.contains(months) ? months : DEFAULT_MONTHS;
    }

    private static int validMin(int min) {
        return Math.max(1, Math.min(min, 50));
    }
}
