package ch.wisv.events.core.service.attendance;

import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.ticket.CustomerEventAttendance;
import ch.wisv.events.core.model.ticket.TicketHolder;
import ch.wisv.events.core.model.ticket.TicketStatus;
import ch.wisv.events.core.repository.TicketRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class AttendanceServiceImpl implements AttendanceService {

    private final TicketRepository ticketRepository;

    public AttendanceServiceImpl(TicketRepository ticketRepository) {
        this.ticketRepository = ticketRepository;
    }

    @Override
    public List<NoShowSummary> getNoShows(LocalDateTime since, boolean freeOnly, int minEvents, LocalDateTime now) {
        Map<Integer, List<CustomerEventAttendance>> perCustomer = new LinkedHashMap<>();
        for (CustomerEventAttendance row : ticketRepository.findAttendancePerCustomerAndEvent(since, now)) {
            if (!freeOnly || row.free()) {
                perCustomer.computeIfAbsent(row.customerId(), id -> new ArrayList<>()).add(row);
            }
        }

        List<NoShowSummary> result = new ArrayList<>();
        for (List<CustomerEventAttendance> rows : perCustomer.values()) {
            int showedUp = (int) rows.stream().filter(CustomerEventAttendance::showedUp).count();
            if (rows.size() < minEvents || showedUp == rows.size()) {
                continue;
            }
            CustomerEventAttendance lastNoShow = rows.stream()
                    .filter(row -> !row.showedUp())
                    .max(Comparator.comparing(CustomerEventAttendance::eventStart))
                    .orElseThrow();
            CustomerEventAttendance first = rows.get(0);
            result.add(new NoShowSummary(
                    first.customerKey(), first.customerName(), first.customerEmail(), rows.size(), showedUp,
                    lastNoShow.eventTitle(), lastNoShow.eventStart()
            ));
        }

        result.sort(Comparator.comparingInt(NoShowSummary::noShows).reversed()
                .thenComparingInt(NoShowSummary::showUpPercentage)
                .thenComparing(NoShowSummary::name, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return result;
    }

    @Override
    public List<NotCheckedIn> getNotCheckedIn(Event event) {
        Map<Integer, List<TicketHolder>> perCustomer = new LinkedHashMap<>();
        for (TicketHolder holder : ticketRepository.findTicketHoldersByEvent(event)) {
            perCustomer.computeIfAbsent(holder.customerId(), id -> new ArrayList<>()).add(holder);
        }

        List<NotCheckedIn> result = new ArrayList<>();
        for (List<TicketHolder> tickets : perCustomer.values()) {
            if (tickets.stream().anyMatch(ticket -> ticket.status() == TicketStatus.SCANNED)) {
                continue; // already showed up with one of their tickets
            }
            Set<String> products = new LinkedHashSet<>();
            tickets.forEach(ticket -> products.add(ticket.productTitle()));
            TicketHolder first = tickets.get(0);
            result.add(new NotCheckedIn(first.customerName(), first.customerEmail(), tickets.size(), List.copyOf(products)));
        }

        result.sort(Comparator.comparing(NotCheckedIn::name, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return result;
    }
}
