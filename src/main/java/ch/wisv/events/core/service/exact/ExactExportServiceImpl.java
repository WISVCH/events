package ch.wisv.events.core.service.exact;

import ch.wisv.events.core.admin.TreasurerData;
import ch.wisv.events.core.repository.OrderRepository;
import ch.wisv.events.core.util.VatRate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * ExactExportServiceImpl class.
 */
@Service
public class ExactExportServiceImpl implements ExactExportService {

    /** Dutch month names, for the file name the treasurer is used to. */
    private static final List<String> DUTCH_MONTHS = List.of("Januari", "Februari", "Maart", "April", "Mei", "Juni",
            "Juli", "Augustus", "September", "Oktober", "November", "December");

    private final OrderRepository orderRepository;

    private final ExactConfigService configService;

    /**
     * ExactExportServiceImpl constructor.
     *
     * @param orderRepository of type OrderRepository
     * @param configService   of type ExactConfigService
     */
    public ExactExportServiceImpl(OrderRepository orderRepository, ExactConfigService configService) {
        this.orderRepository = orderRepository;
        this.configService = configService;
    }

    @Override
    @Transactional(readOnly = true)
    public ExactBooking preview(ExactBookingRequest request) {
        if (request.getMonth() < 1 || request.getMonth() > 12) {
            throw new IllegalArgumentException("The month must be between 1 and 12.");
        }
        if (request.getYear() < 2000 || request.getYear() > 2999) {
            throw new IllegalArgumentException("The year must be between 2000 and 2999.");
        }
        return configService.builder().build(request, sales(request));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] export(ExactBookingRequest request) {
        ExactBooking booking = preview(request);
        if (!booking.complete()) {
            throw new IllegalStateException("The booking is not complete yet.");
        }
        return ExactXlsWriter.write(booking);
    }

    @Override
    public String fileName(ExactBookingRequest request) {
        return "Verkoopboeking " + request.getSystem().getLabel() + " " + DUTCH_MONTHS.get(request.getMonth() - 1)
                + " " + request.getYear() + ".xls";
    }

    /**
     * Paid sales of the month for the request's payment system, one per product. Free products are left out.
     */
    private List<ExactSale> sales(ExactBookingRequest request) {
        List<TreasurerData> rows = orderRepository.findallPaymentsByMonth(request.getMonth(), request.getYear(),
                List.of(request.getSystem().getPaymentMethod().toInt()), false);

        Map<Integer, List<TreasurerData>> byProduct = new LinkedHashMap<>();
        rows.forEach(row -> byProduct.computeIfAbsent(row.getProductId(), id -> new ArrayList<>()).add(row));

        return byProduct.values().stream().map(productRows -> {
            TreasurerData first = productRows.get(0);
            BigDecimal income = productRows.stream()
                    .map(row -> BigDecimal.valueOf(row.getPrice()).multiply(BigDecimal.valueOf(row.getAmount())))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            long amount = productRows.stream().mapToLong(TreasurerData::getAmount).sum();
            return new ExactSale(first.getProductId(), first.getOrganizedBy(), first.getEventTitle(),
                    first.getProductTitle(), vatRate(first.getVatRate()), income, amount);
        }).toList();
    }

    private static VatRate vatRate(String name) {
        try {
            return name == null ? null : VatRate.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
