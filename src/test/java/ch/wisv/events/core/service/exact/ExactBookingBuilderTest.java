package ch.wisv.events.core.service.exact;

import ch.wisv.events.core.model.exact.ExactCommitteeAccount;
import ch.wisv.events.core.model.exact.ExactMembershipType;
import ch.wisv.events.core.model.exact.ExactPaymentSystem;
import ch.wisv.events.core.model.exact.ExactProductMapping;
import ch.wisv.events.core.model.exact.ExactSettings;
import ch.wisv.events.core.model.exact.ExactVatCode;
import ch.wisv.events.core.util.VatRate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Account numbers here are made up.
 */
public class ExactBookingBuilderTest {

    private ExactSettings settings;

    private List<ExactCommitteeAccount> committeeAccounts;

    private List<ExactProductMapping> mappings;

    private List<ExactMembershipType> membershipTypes;

    @Before
    public void setUp() {
        settings = new ExactSettings();
        settings.setMollieRelationCode(111);
        settings.setChpayRelationCode(222);
        settings.setTransactionCostsAccount(9001);
        settings.setTopUpAccount(9002);

        committeeAccounts = new ArrayList<>();
        committeeAccounts.add(committee("LUCIE", 7012, false));
        committeeAccounts.add(committee("BESTUUR", null, true));

        mappings = new ArrayList<>();
        mappings.add(mapping("LUCIE", "Alcohol ticket + Loempia", null, ExactVatCode.HIGH));
        mappings.add(mapping("LUCIE", "Alcoholvrij ticket + Loempia", null, ExactVatCode.LOW));
        mappings.add(mapping("BESTUUR", "Pizza Funghi", 7312, ExactVatCode.EXEMPT));
        mappings.add(mapping("BESTUUR", "Members LunCH - Ticket", 7336, ExactVatCode.LOW));

        membershipTypes = new ArrayList<>();
        membershipTypes.add(membership("1st year", 7410, 7141));
        membershipTypes.add(membership("Exchange", 7450, null));
    }

    @Test
    public void testHeaderFromMonth() {
        ExactBookingHeader august = builder().header(request(2026, 8, ExactPaymentSystem.MOLLIE));
        assertEquals(2026, august.financialYear());
        assertEquals(1, august.period());
        assertEquals("31/08/2026", august.invoiceDate());
        assertEquals("Mollie payments August", august.description());
        assertEquals(Integer.valueOf(111), august.relationCode());
        assertEquals("ON", august.paymentConditionCode());

        ExactBookingHeader june = builder().header(request(2026, 6, ExactPaymentSystem.CHPAY));
        assertEquals(2025, june.financialYear());
        assertEquals(11, june.period());
        assertEquals("30/06/2026", june.invoiceDate());
        assertEquals("CHpay payments June", june.description());
        assertEquals(Integer.valueOf(222), june.relationCode());
    }

    @Test
    public void testHeaderCorrections() {
        ExactBookingRequest request = request(2026, 8, ExactPaymentSystem.MOLLIE);
        request.setFinancialYear(2030);
        request.setPeriod(4);
        request.setInvoiceDate("01/09/2026");
        request.setDescription("Mollie payments August (corrected)");

        ExactBookingHeader header = builder().header(request);
        assertEquals(2030, header.financialYear());
        assertEquals(4, header.period());
        assertEquals("01/09/2026", header.invoiceDate());
        assertEquals("Mollie payments August (corrected)", header.description());
    }

    @Test
    public void testKnownProductsUseCommitteeOrProductAccount() {
        ExactBooking booking = builder().build(request(2026, 8, ExactPaymentSystem.CHPAY), List.of(
                sale(1, "LUCIE", "alcohol TICKET + loempia", "12.50", 5),
                sale(2, "BESTUUR", "Pizza Funghi", "30.00", 3)));

        assertTrue(booking.complete());
        assertEquals(2, booking.lines().size());

        ExactBookingLine pizza = booking.lines().get(0);
        assertEquals("Tickets Pizza Funghi", pizza.description());
        assertEquals(Integer.valueOf(7312), pizza.glAccount());
        assertEquals(ExactVatCode.EXEMPT, pizza.vatCode());
        assertEquals(new BigDecimal("30.00"), pizza.amount());
        assertEquals(Integer.valueOf(3), pizza.count());

        ExactBookingLine loempia = booking.lines().get(1);
        assertEquals(Integer.valueOf(7012), loempia.glAccount());
        assertEquals(ExactVatCode.HIGH, loempia.vatCode());
    }

    @Test
    public void testChpayHasNoTopUpOrTransactionCosts() {
        ExactBookingRequest request = request(2026, 8, ExactPaymentSystem.CHPAY);
        request.setTopUpAmount(new BigDecimal("10"));
        ExactBooking booking = builder().build(request, List.of(sale(1, "LUCIE", "Alcohol ticket + Loempia", "10", 1)));

        assertEquals(1, booking.lines().size());
        assertTrue(booking.problems().isEmpty());
    }

    @Test
    public void testMissingVatCodeSuggestions() {
        ExactBooking booking = builder().build(request(2026, 8, ExactPaymentSystem.CHPAY), List.of(
                sale(1, "LUCIE", "Alcoholvrij ticket + Bamihap", "8", 2, VatRate.VAT_HIGH)));

        assertFalse(booking.complete());
        ExactBookingLine line = booking.lines().get(0);
        assertEquals(Integer.valueOf(7012), line.glAccount());
        assertNull(line.vatCode());

        assertEquals(1, booking.missing().size());
        ExactMissingMapping missing = booking.missing().get(0);
        assertFalse(missing.needsGlAccount());
        assertTrue(missing.needsVatCode());
        // The VAT rate a board member set on the product comes first, then similarly named products.
        assertEquals(ExactVatCode.HIGH, missing.suggestedVatCode());
        // Suggestions with the same code are merged into one.
        assertEquals(2, missing.vatSuggestions().size());
        assertEquals("VAT rate set on the product, Alcohol ticket + Loempia (Display LUCIE)",
                missing.vatSuggestions().get(0).source());
        assertEquals(ExactVatCode.LOW, missing.vatSuggestions().get(1).value());
        assertEquals("Alcoholvrij ticket + Loempia (Display LUCIE)", missing.vatSuggestions().get(1).source());
    }

    @Test
    public void testMergeNamesAtMostTwoSources() {
        List<ExactSuggestion<Integer>> merged = ExactBookingBuilder.merge(List.of(
                new ExactSuggestion<>(1, "A"), new ExactSuggestion<>(2, "B"), new ExactSuggestion<>(1, "C"),
                new ExactSuggestion<>(1, "D"), new ExactSuggestion<>(1, "E")));

        assertEquals(2, merged.size());
        assertEquals("A, C and 2 more", merged.get(0).source());
        assertEquals("B", merged.get(1).source());
    }

    @Test
    public void testDefaultVatRateIsNoSuggestion() {
        ExactBooking booking = builder().build(request(2026, 8, ExactPaymentSystem.CHPAY), List.of(
                sale(1, "LUCIE", "Alcoholvrij ticket + Bamihap", "8", 2, VatRate.VAT_FREE)));

        assertEquals(ExactVatCode.LOW, booking.missing().get(0).suggestedVatCode());
    }

    @Test
    public void testMissingAccountOfPerProductCommittee() {
        ExactBooking booking = builder().build(request(2026, 8, ExactPaymentSystem.CHPAY), List.of(
                sale(1, "BESTUUR", "Pizza Funghi (vegan)", "6", 1),
                sale(2, "BESTUUR", "Pizza Funghi (vegan)", "12", 2)));

        assertEquals(2, booking.lines().size());
        assertEquals("One entry for both products with this title", 1, booking.missing().size());
        assertTrue("Board products each have their own account", booking.missingCommittees().isEmpty());
        ExactMissingMapping missing = booking.missing().get(0);
        assertTrue(missing.needsGlAccount());
        assertEquals(Integer.valueOf(7312), missing.suggestedGlAccount());
        assertEquals(Integer.valueOf(7336), missing.glSuggestions().get(1).value());
    }

    @Test
    public void testMissingAccountOfUnknownCommittee() {
        ExactBooking booking = builder().build(request(2026, 8, ExactPaymentSystem.CHPAY), List.of(
                sale(1, "COMMA", "Alcohol ticket", "5", 1),
                sale(2, "COMMA", "Alcoholvrij ticket", "4", 1)));

        assertFalse(booking.complete());
        assertEquals("The committee account is asked once", 1, booking.missingCommittees().size());
        ExactMissingCommittee committee = booking.missingCommittees().get(0);
        assertEquals("COMMA", committee.committee());
        assertEquals(List.of("Alcohol ticket", "Alcoholvrij ticket"), committee.productTitles());
        assertEquals("Account of similar products elsewhere", Integer.valueOf(7012), committee.suggestedGlAccount());
        assertEquals("One suggestion per account", 1, committee.glSuggestions().size());

        // The Btw-codes are still asked per product, but not their account.
        assertEquals(2, booking.missing().size());
        assertFalse(booking.missing().get(0).needsGlAccount());
        assertTrue(booking.missing().get(0).needsVatCode());
    }

    @Test
    public void testMembershipSplit() {
        ExactBooking booking = builder().build(request(2026, 8, ExactPaymentSystem.CHPAY), List.of(
                sale(1, "BESTUUR", "Membership 1st year student", "105", 3),
                sale(2, "BESTUUR", "Membership Exchange student", "10", 2)));

        assertTrue(booking.complete());
        assertEquals(3, booking.lines().size());

        ExactBookingLine currentYear = booking.lines().get(0);
        assertEquals(Integer.valueOf(7410), currentYear.glAccount());
        assertEquals(new BigDecimal("15.00"), currentYear.amount());
        assertEquals(ExactVatCode.EXEMPT, currentYear.vatCode());
        assertEquals(Integer.valueOf(3), currentYear.count());

        ExactBookingLine reserve = booking.lines().get(1);
        assertEquals(Integer.valueOf(7141), reserve.glAccount());
        assertEquals(new BigDecimal("90.00"), reserve.amount());
        assertEquals("Tickets Membership 1st year student", reserve.description());

        ExactBookingLine exchange = booking.lines().get(2);
        assertEquals(Integer.valueOf(7450), exchange.glAccount());
        assertEquals(new BigDecimal("10.00"), exchange.amount());
    }

    @Test
    public void testUnknownMembershipTypeIsOneLineWithWarning() {
        ExactBooking booking = builder().build(request(2026, 8, ExactPaymentSystem.CHPAY), List.of(
                sale(1, "BESTUUR", "Membership PhD", "35", 1)));

        assertEquals(1, booking.lines().size());
        assertEquals(1, booking.warnings().size());
        assertTrue(booking.warnings().get(0).contains("Membership PhD"));
        assertEquals(1, booking.missing().size());
    }

    @Test
    public void testMollieTopUpAndTransactionCosts() {
        ExactBookingRequest request = request(2026, 8, ExactPaymentSystem.MOLLIE);
        request.setReceivedAmount(new BigDecimal("107.10"));
        request.setTopUpAmount(new BigDecimal("50"));
        request.setTopUpCount(4);

        ExactBooking booking = builder().build(request, List.of(sale(1, "LUCIE", "Alcohol ticket + Loempia", "60", 6)));

        assertTrue(booking.complete());
        assertEquals(3, booking.lines().size());

        ExactBookingLine topUp = booking.lines().get(1);
        assertEquals("Tickets Top up", topUp.description());
        assertEquals(Integer.valueOf(9002), topUp.glAccount());
        assertEquals(new BigDecimal("50.00"), topUp.amount());
        assertEquals(Integer.valueOf(4), topUp.count());

        ExactBookingLine costs = booking.lines().get(2);
        assertEquals("Transaction costs Mollie payments August", costs.description());
        assertEquals(Integer.valueOf(9001), costs.glAccount());
        assertEquals(new BigDecimal("-2.90"), costs.amount());
        assertEquals(Integer.valueOf(1), costs.count());
        assertEquals(0, new BigDecimal("107.10").compareTo(booking.total()));
        assertTrue(booking.warnings().isEmpty());
    }

    @Test
    public void testLargeTransactionCostsWarn() {
        ExactBookingRequest request = request(2026, 8, ExactPaymentSystem.MOLLIE);
        request.setReceivedAmount(new BigDecimal("40"));

        ExactBooking booking = builder().build(request, List.of(sale(1, "LUCIE", "Alcohol ticket + Loempia", "60", 6)));

        assertEquals(2, booking.lines().size());
        assertEquals(1, booking.warnings().size());
    }

    @Test
    public void testMollieNeedsReceivedAmountAndRelationCode() {
        settings.setMollieRelationCode(null);
        ExactBooking booking = builder().build(request(2026, 8, ExactPaymentSystem.MOLLIE),
                List.of(sale(1, "LUCIE", "Alcohol ticket + Loempia", "60", 6)));

        assertFalse(booking.complete());
        assertEquals(2, booking.problems().size());
        assertEquals(1, booking.lines().size());
    }

    @Test
    public void testSimilarityMatchesDifflib() {
        // difflib.SequenceMatcher(None, "abcd", "bcde").ratio() == 0.75
        assertEquals(0.75, ExactNameMatcher.similarity("abcd", "bcde"), 1e-9);
        assertEquals(1.0, ExactNameMatcher.similarity("Pizza", " pizza "), 1e-9);
        assertEquals(0.0, ExactNameMatcher.similarity("abc", "xyz"), 1e-9);
    }

    @Test
    public void testVatCodeParsing() {
        assertEquals(ExactVatCode.LOW, ExactVatCode.fromCode("9").orElseThrow());
        assertEquals(ExactVatCode.HIGH, ExactVatCode.fromCode("21i").orElseThrow());
        assertEquals(ExactVatCode.EXEMPT, ExactVatCode.fromCode("g").orElseThrow());
        assertTrue(ExactVatCode.fromCode("").isEmpty());
        assertTrue(ExactVatCode.fromCode("6").isEmpty());
    }

    private ExactBookingBuilder builder() {
        return new ExactBookingBuilder(settings, committeeAccounts, mappings, membershipTypes, name -> "Display " + name);
    }

    private static ExactBookingRequest request(int year, int month, ExactPaymentSystem system) {
        ExactBookingRequest request = new ExactBookingRequest();
        request.setYear(year);
        request.setMonth(month);
        request.setSystem(system);
        return request;
    }

    private static ExactSale sale(int id, String committee, String title, String income, long amount) {
        return sale(id, committee, title, income, amount, VatRate.VAT_FREE);
    }

    private static ExactSale sale(int id, String committee, String title, String income, long amount, VatRate vatRate) {
        return new ExactSale(id, committee, "Event " + id, title, vatRate, new BigDecimal(income), amount);
    }

    private static ExactCommitteeAccount committee(String name, Integer glAccount, boolean perProduct) {
        ExactCommitteeAccount account = new ExactCommitteeAccount(name);
        account.setGlAccount(glAccount);
        account.setPerProduct(perProduct);
        return account;
    }

    private static ExactProductMapping mapping(String committee, String title, Integer glAccount, ExactVatCode vatCode) {
        ExactProductMapping mapping = new ExactProductMapping(committee, title);
        mapping.setGlAccount(glAccount);
        mapping.setVatCode(vatCode);
        return mapping;
    }

    private static ExactMembershipType membership(String label, Integer currentYear, Integer reserve) {
        ExactMembershipType type = new ExactMembershipType(label);
        type.setCurrentYearAccount(currentYear);
        type.setReserveAccount(reserve);
        return type;
    }
}
