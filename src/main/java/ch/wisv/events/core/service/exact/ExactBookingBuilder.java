package ch.wisv.events.core.service.exact;

import ch.wisv.events.core.model.committee.Committee;
import ch.wisv.events.core.model.exact.ExactCommitteeAccount;
import ch.wisv.events.core.model.exact.ExactMembershipType;
import ch.wisv.events.core.model.exact.ExactPaymentSystem;
import ch.wisv.events.core.model.exact.ExactProductMapping;
import ch.wisv.events.core.model.exact.ExactSettings;
import ch.wisv.events.core.model.exact.ExactVatCode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;

/**
 * Turns a month of sales into an Exact booking, using the treasurer's settings and saved GL accounts and Btw-codes.
 *
 * <p>The rules are those of the script the treasurer used before:
 * <ul>
 *     <li>each product is one line, "Tickets {product}", booked to the product's own GL account or else its
 *     committee's, with the Btw-code saved for its committee and title;</li>
 *     <li>a membership sale of the board is split into the current-year fee per member and a reserve for the rest;</li>
 *     <li>for Mollie, a top up line and a transaction costs line that closes the booking to the amount received;</li>
 *     <li>boekjaar, periode, factuurdatum and kopregel follow from the month.</li>
 * </ul>
 * Nothing here touches the database, so the builder can be tested on its own.
 */
public class ExactBookingBuilder {

    /** Committee whose products starting with "Membership" are memberships. */
    static final String MEMBERSHIP_COMMITTEE = Committee.DEFAULT_ORGANIZER;

    /** Product titles of memberships. */
    private static final Pattern MEMBERSHIP_TITLE = Pattern.compile("^\\s*membership\\b", Pattern.CASE_INSENSITIVE);

    /** Transaction costs above this, in euros either way, are worth a second look. */
    private static final BigDecimal LARGE_TRANSACTION_COSTS = new BigDecimal("5");

    /** Most suggestions shown for one field. */
    private static final int MAX_SUGGESTIONS = 5;

    /** Most similarly named products suggested. */
    private static final int MAX_SIMILAR = 3;

    private static final DateTimeFormatter INVOICE_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ExactSettings settings;

    private final Map<String, ExactCommitteeAccount> committeeAccounts;

    private final List<ExactProductMapping> mappings;

    private final Map<String, ExactProductMapping> mappingsByKey;

    private final List<ExactMembershipType> membershipTypes;

    private final Function<String, String> committeeNames;

    /**
     * ExactBookingBuilder constructor.
     *
     * @param settings          export settings
     * @param committeeAccounts GL accounts of the committees
     * @param mappings          saved GL accounts and Btw-codes per committee and product title
     * @param membershipTypes   membership types
     * @param committeeNames    display name of a committee name
     */
    public ExactBookingBuilder(
            ExactSettings settings,
            List<ExactCommitteeAccount> committeeAccounts,
            List<ExactProductMapping> mappings,
            List<ExactMembershipType> membershipTypes,
            Function<String, String> committeeNames
    ) {
        this.settings = settings;
        this.committeeAccounts = committeeAccounts.stream()
                .collect(Collectors.toMap(ExactCommitteeAccount::getCommittee, Function.identity()));
        this.mappings = mappings;
        this.mappingsByKey = new LinkedHashMap<>();
        mappings.forEach(mapping -> mappingsByKey.putIfAbsent(key(mapping.getCommittee(), mapping.getProductTitle()), mapping));
        // Longest label first, so a label that contains another one wins.
        this.membershipTypes = membershipTypes.stream()
                .sorted(Comparator.comparingInt((ExactMembershipType type) -> type.getLabel().length()).reversed())
                .toList();
        this.committeeNames = committeeNames;
    }

    /**
     * Key of a committee and product title, matching titles without regard to case.
     *
     * @param committee    committee name
     * @param productTitle product title
     *
     * @return key
     */
    static String key(String committee, String productTitle) {
        return committee + "\u0000" + StringUtils.trimToEmpty(productTitle).toLowerCase(Locale.ROOT);
    }

    /**
     * Build the booking.
     *
     * @param request what was asked for
     * @param sales   sales of the month for the request's payment system
     *
     * @return booking
     */
    public ExactBooking build(ExactBookingRequest request, List<ExactSale> sales) {
        ExactPaymentSystem system = request.getSystem();
        List<String> problems = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        ExactBookingHeader header = header(request);
        if (header.relationCode() == null) {
            problems.add("There is no relatiecode for " + system.getLabel() + ". Fill it in on the settings page.");
        }

        List<ExactBookingLine> lines = new ArrayList<>();
        Map<String, MissingCollector> missing = new LinkedHashMap<>();
        Map<String, Set<String>> missingCommittees = new LinkedHashMap<>();

        List<ExactSale> sorted = sales.stream()
                .sorted(Comparator.comparing((ExactSale sale) -> committeeNames.apply(sale.committee()), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(ExactSale::eventTitle, Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(ExactSale::productTitle, Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER))
                        .thenComparingInt(ExactSale::productId))
                .toList();

        for (ExactSale sale : sorted) {
            if (isMembership(sale)) {
                ExactMembershipType type = membershipType(sale.productTitle());
                if (type != null) {
                    lines.addAll(membershipLines(sale, type, problems));
                    continue;
                }
                warnings.add("Membership product '" + sale.productTitle() + "' matches none of the membership types ("
                        + membershipTypes.stream().map(ExactMembershipType::getLabel).sorted().collect(Collectors.joining(", "))
                        + "), so it is booked as one line instead of being split. Add its type on the settings page.");
            }

            ExactProductMapping mapping = mappingsByKey.get(key(sale.committee(), sale.productTitle()));
            Integer glAccount = mapping != null && mapping.getGlAccount() != null
                    ? mapping.getGlAccount()
                    : committeeGlAccount(sale.committee());
            ExactVatCode vatCode = mapping != null ? mapping.getVatCode() : null;

            lines.add(new ExactBookingLine(ExactBookingLine.Kind.SALE, glAccount, "Tickets " + sale.productTitle(), vatCode,
                    scale(sale.totalIncome()), Math.toIntExact(sale.totalAmount()), sale.committee(),
                    committeeNames.apply(sale.committee()), sale.eventTitle(), sale.productTitle()));

            // Without account, a committee that books per product needs one for this product; any other committee
            // needs one for the whole committee, asked once.
            boolean productNeedsAccount = glAccount == null && isPerProduct(sale.committee());
            if (glAccount == null && !productNeedsAccount) {
                missingCommittees.computeIfAbsent(sale.committee(), k -> new LinkedHashSet<>()).add(sale.productTitle());
            }
            if (productNeedsAccount || vatCode == null) {
                missing.computeIfAbsent(key(sale.committee(), sale.productTitle()), k -> new MissingCollector(sale))
                        .add(sale, productNeedsAccount, vatCode == null);
            }
        }

        if (system.isSettledWithCosts()) {
            addTopUpLine(request, lines, problems);
            addTransactionCostsLine(request, header, lines, problems, warnings);
        }

        List<ExactMissingCommittee> committees = missingCommittees.entrySet().stream()
                .map(entry -> new ExactMissingCommittee(entry.getKey(), committeeNames.apply(entry.getKey()),
                        List.copyOf(entry.getValue()), committeeGlSuggestions(entry.getValue())))
                .toList();
        List<ExactMissingMapping> missingMappings = missing.values().stream().map(this::toMissingMapping).toList();

        return new ExactBooking(request, header, lines, committees, missingMappings, problems, warnings);
    }

    /**
     * Header fields from the month and the financial year start month, with the request's corrections applied.
     *
     * @param request request
     *
     * @return header
     */
    ExactBookingHeader header(ExactBookingRequest request) {
        YearMonth month = YearMonth.of(request.getYear(), request.getMonth());
        int offset = request.getMonth() - settings.getFinancialYearStartMonth();
        int financialYear = offset >= 0 ? request.getYear() : request.getYear() - 1;
        int period = offset >= 0 ? offset + 1 : offset + 13;
        String description = request.getSystem().getLabel() + " payments "
                + month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH);

        return new ExactBookingHeader(
                request.getFinancialYear() != null ? request.getFinancialYear() : financialYear,
                request.getPeriod() != null ? request.getPeriod() : period,
                StringUtils.defaultIfBlank(request.getDescription(), description).trim(),
                StringUtils.defaultIfBlank(request.getInvoiceDate(), month.atEndOfMonth().format(INVOICE_DATE)).trim(),
                settings.getPaymentConditionCode(),
                settings.relationCode(request.getSystem()));
    }

    private boolean isMembership(ExactSale sale) {
        return MEMBERSHIP_COMMITTEE.equals(sale.committee())
                && sale.productTitle() != null
                && MEMBERSHIP_TITLE.matcher(sale.productTitle()).find();
    }

    private ExactMembershipType membershipType(String productTitle) {
        String title = productTitle.toLowerCase(Locale.ROOT);
        return membershipTypes.stream()
                .filter(type -> title.contains(type.getLabel().toLowerCase(Locale.ROOT)))
                .findFirst()
                .orElse(null);
    }

    private List<ExactBookingLine> membershipLines(ExactSale sale, ExactMembershipType type, List<String> problems) {
        if (type.getCurrentYearAccount() == null) {
            problems.add("Membership type '" + type.getLabel() + "' has no current-year GL account. Fill it in on the settings page.");
        }
        String description = "Tickets " + sale.productTitle();
        int count = Math.toIntExact(sale.totalAmount());
        BigDecimal income = scale(sale.totalIncome());
        String committeeName = committeeNames.apply(sale.committee());

        if (type.getReserveAccount() == null) {
            // Members of this type only pay the current-year fee, so there is nothing to reserve.
            return List.of(new ExactBookingLine(ExactBookingLine.Kind.MEMBERSHIP_CURRENT_YEAR, type.getCurrentYearAccount(),
                    description, ExactVatCode.EXEMPT, income, count, sale.committee(), committeeName, sale.eventTitle(),
                    sale.productTitle()));
        }

        BigDecimal currentYear = scale(BigDecimal.valueOf(settings.getMembershipCurrentYearFee()).multiply(BigDecimal.valueOf(count)));
        BigDecimal reserve = income.subtract(currentYear);
        return List.of(
                new ExactBookingLine(ExactBookingLine.Kind.MEMBERSHIP_CURRENT_YEAR, type.getCurrentYearAccount(), description,
                        ExactVatCode.EXEMPT, currentYear, count, sale.committee(), committeeName, sale.eventTitle(),
                        sale.productTitle()),
                new ExactBookingLine(ExactBookingLine.Kind.MEMBERSHIP_RESERVE, type.getReserveAccount(), description,
                        ExactVatCode.EXEMPT, reserve, count, sale.committee(), committeeName, sale.eventTitle(),
                        sale.productTitle()));
    }

    private void addTopUpLine(ExactBookingRequest request, List<ExactBookingLine> lines, List<String> problems) {
        if (request.getTopUpAmount() == null) {
            return;
        }
        if (settings.getTopUpAccount() == null) {
            problems.add("There is no GL account for the top up line. Fill it in on the settings page.");
        }
        lines.add(new ExactBookingLine(ExactBookingLine.Kind.TOP_UP, settings.getTopUpAccount(), "Tickets Top up",
                ExactVatCode.EXEMPT, scale(request.getTopUpAmount()), request.getTopUpCount(), null, null, null, null));
    }

    private void addTransactionCostsLine(
            ExactBookingRequest request,
            ExactBookingHeader header,
            List<ExactBookingLine> lines,
            List<String> problems,
            List<String> warnings
    ) {
        if (request.getReceivedAmount() == null) {
            problems.add("Fill in the amount " + request.getSystem().getLabel()
                    + " paid out for this month, so the transaction costs can be worked out.");
            return;
        }
        if (settings.getTransactionCostsAccount() == null) {
            problems.add("There is no GL account for the transaction costs line. Fill it in on the settings page.");
        }
        BigDecimal booked = lines.stream().map(ExactBookingLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal costs = scale(request.getReceivedAmount()).subtract(booked);
        lines.add(new ExactBookingLine(ExactBookingLine.Kind.TRANSACTION_COSTS, settings.getTransactionCostsAccount(),
                "Transaction costs " + header.description(), ExactVatCode.EXEMPT, costs, 1, null, null, null, null));
        if (costs.abs().compareTo(LARGE_TRANSACTION_COSTS) > 0) {
            warnings.add("The transaction costs come out at " + costs.toPlainString()
                    + ", which is a lot. Check the received amount and the top up.");
        }
    }

    private Integer committeeGlAccount(String committee) {
        ExactCommitteeAccount account = committeeAccounts.get(committee);
        return account != null && !account.isPerProduct() ? account.getGlAccount() : null;
    }

    private boolean isPerProduct(String committee) {
        ExactCommitteeAccount account = committeeAccounts.get(committee);
        return account != null && account.isPerProduct();
    }

    private ExactMissingMapping toMissingMapping(MissingCollector collector) {
        return new ExactMissingMapping(
                collector.committee,
                committeeNames.apply(collector.committee),
                collector.productTitle,
                List.copyOf(collector.eventTitles),
                collector.needsGlAccount,
                collector.needsVatCode,
                collector.needsGlAccount ? productGlSuggestions(collector.committee, collector.productTitle) : List.of(),
                collector.needsVatCode ? vatSuggestions(collector) : List.of());
    }

    /**
     * Btw-code suggestions, best first: a VAT rate set on the product, then similarly named products of the same
     * committee, then similarly named products of other committees, then the committee's other products (a committee
     * usually has one VAT treatment).
     */
    private List<ExactSuggestion<ExactVatCode>> vatSuggestions(MissingCollector collector) {
        List<ExactSuggestion<ExactVatCode>> suggestions = new ArrayList<>();
        collector.chosenVatCodes.forEach(code -> suggestions.add(new ExactSuggestion<>(code, "VAT rate set on the product")));

        List<ExactProductMapping> withVat = mappings.stream().filter(mapping -> mapping.getVatCode() != null).toList();
        addMappingSuggestions(suggestions, ordered(collector.committee, collector.productTitle, withVat),
                ExactProductMapping::getVatCode);

        return merge(suggestions);
    }

    /**
     * One suggestion per value, in order of first appearance, naming at most two of the products it comes from.
     */
    static <T> List<ExactSuggestion<T>> merge(List<ExactSuggestion<T>> suggestions) {
        Map<T, List<String>> sources = new LinkedHashMap<>();
        suggestions.forEach(suggestion -> sources.computeIfAbsent(suggestion.value(), value -> new ArrayList<>())
                .add(suggestion.source()));
        return sources.entrySet().stream()
                .limit(MAX_SUGGESTIONS)
                .map(entry -> {
                    List<String> names = entry.getValue().stream().distinct().toList();
                    String source = String.join(", ", names.subList(0, Math.min(2, names.size())))
                            + (names.size() > 2 ? " and " + (names.size() - 2) + " more" : "");
                    return new ExactSuggestion<>(entry.getKey(), source);
                })
                .toList();
    }

    /**
     * GL account suggestions for a product of a committee that books per product, best first: similarly named
     * products of the committee, then its other products.
     */
    private List<ExactSuggestion<Integer>> productGlSuggestions(String committee, String productTitle) {
        List<ExactSuggestion<Integer>> suggestions = new ArrayList<>();
        List<ExactProductMapping> own = mappings.stream()
                .filter(mapping -> committee.equals(mapping.getCommittee()) && mapping.getGlAccount() != null)
                .toList();
        List<ExactProductMapping> ordered = new ArrayList<>(ExactNameMatcher.closest(productTitle, own,
                ExactProductMapping::getProductTitle, MAX_SIMILAR));
        own.stream().filter(mapping -> !ordered.contains(mapping)).forEach(ordered::add);
        addMappingSuggestions(suggestions, ordered, ExactProductMapping::getGlAccount);
        return merge(suggestions);
    }

    /**
     * GL account suggestions for a committee without account: the accounts of products elsewhere that are named like
     * the committee's products sold this month, one suggestion per account.
     */
    private List<ExactSuggestion<Integer>> committeeGlSuggestions(Set<String> productTitles) {
        List<ExactProductMapping> withAccount = mappings.stream()
                .filter(mapping -> effectiveGlAccount(mapping) != null)
                .toList();
        List<ExactSuggestion<Integer>> suggestions = new ArrayList<>();
        for (String title : productTitles) {
            addMappingSuggestions(suggestions, ExactNameMatcher.closest(title, withAccount,
                    ExactProductMapping::getProductTitle, MAX_SIMILAR), this::effectiveGlAccount);
        }
        return merge(suggestions);
    }

    private Integer effectiveGlAccount(ExactProductMapping mapping) {
        return mapping.getGlAccount() != null ? mapping.getGlAccount() : committeeGlAccount(mapping.getCommittee());
    }

    /**
     * Similarly named products of the same committee, then of other committees, then the committee's other products.
     */
    private List<ExactProductMapping> ordered(String committee, String productTitle, List<ExactProductMapping> candidates) {
        List<ExactProductMapping> similar = ExactNameMatcher.closest(productTitle, candidates,
                ExactProductMapping::getProductTitle, MAX_SIMILAR);
        Set<ExactProductMapping> ordered = new LinkedHashSet<>();
        similar.stream().filter(mapping -> committee.equals(mapping.getCommittee())).forEach(ordered::add);
        ordered.addAll(similar);
        candidates.stream().filter(mapping -> committee.equals(mapping.getCommittee())).forEach(ordered::add);
        return List.copyOf(ordered);
    }

    private <T> void addMappingSuggestions(
            List<ExactSuggestion<T>> suggestions,
            List<ExactProductMapping> ordered,
            Function<ExactProductMapping, T> value
    ) {
        for (ExactProductMapping mapping : ordered) {
            String source = mapping.getProductTitle() + " (" + committeeNames.apply(mapping.getCommittee()) + ")";
            suggestions.add(new ExactSuggestion<>(value.apply(mapping), source));
        }
    }

    private static BigDecimal scale(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    /** Collects the products of one committee and title that miss a GL account or Btw-code. */
    private static final class MissingCollector {

        private final String committee;

        private final String productTitle;

        private final Set<String> eventTitles = new LinkedHashSet<>();

        private final Set<ExactVatCode> chosenVatCodes = new LinkedHashSet<>();

        private boolean needsGlAccount;

        private boolean needsVatCode;

        MissingCollector(ExactSale sale) {
            this.committee = sale.committee();
            this.productTitle = sale.productTitle();
        }

        void add(ExactSale sale, boolean missingGlAccount, boolean missingVatCode) {
            if (sale.eventTitle() != null) {
                eventTitles.add(sale.eventTitle());
            }
            ExactVatCode.fromChosenVatRate(sale.vatRate()).ifPresent(chosenVatCodes::add);
            needsGlAccount |= missingGlAccount;
            needsVatCode |= missingVatCode;
        }
    }
}
