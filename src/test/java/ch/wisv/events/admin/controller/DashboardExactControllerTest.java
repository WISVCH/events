package ch.wisv.events.admin.controller;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.exact.ExactCommitteeAccount;
import ch.wisv.events.core.model.exact.ExactProductMapping;
import ch.wisv.events.core.model.exact.ExactSettings;
import ch.wisv.events.core.model.exact.ExactVatCode;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderStatus;
import ch.wisv.events.core.model.product.Product;
import ch.wisv.events.core.repository.ExactCommitteeAccountRepository;
import ch.wisv.events.core.repository.ExactMembershipTypeRepository;
import ch.wisv.events.core.service.exact.ExactBooking;
import ch.wisv.events.core.service.exact.ExactBookingRequest;
import ch.wisv.events.core.service.exact.ExactConfigService;
import ch.wisv.events.core.service.exact.ExactMissingMapping;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import org.springframework.test.web.servlet.MvcResult;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Account numbers here are made up.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class)
@ActiveProfiles("test")
public class DashboardExactControllerTest extends ControllerTest {

    private static final String PRODUCT_TITLE = "Exact test borrel ticket";

    @Autowired
    private ExactConfigService exactConfigService;

    @Autowired
    private ExactCommitteeAccountRepository committeeAccountRepository;

    @Autowired
    private ExactMembershipTypeRepository membershipTypeRepository;

    private final LocalDate today = LocalDate.now();

    @Test
    public void testIndex() throws Exception {
        mockMvc.perform(get("/administrator/exact"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/exact/index"))
                .andExpect(model().attribute("settingsReady", false))
                .andExpect(content().string(containsString("The export is not set up yet")));
    }

    @Test
    public void testIndexIsReadyOnceARelationCodeIsSet() throws Exception {
        ExactSettings settings = exactConfigService.getSettings();
        settings.setChpayRelationCode(222);
        exactConfigService.saveSettings(settings);

        mockMvc.perform(get("/administrator/exact"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("settingsReady", true))
                .andExpect(content().string(not(containsString("The export is not set up yet"))));
    }

    @Test
    public void testPreviewListsMissingProduct() throws Exception {
        paidOrder(2L);

        MvcResult result = mockMvc.perform(previewRequest())
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(PRODUCT_TITLE)))
                .andReturn();

        ExactBooking booking = (ExactBooking) result.getModelAndView().getModel().get("booking");
        assertFalse(booking.complete());
        ExactMissingMapping missing = booking.missing().stream()
                .filter(mapping -> mapping.productTitle().equals(PRODUCT_TITLE))
                .findFirst().orElseThrow();
        assertEquals("BEHEER", missing.committee());
        assertFalse("Beheer has no account yet, which is asked once for the committee", missing.needsGlAccount());
        assertTrue(missing.needsVatCode());
        assertTrue(booking.missingCommittees().stream().anyMatch(committee -> committee.committee().equals("BEHEER")));
        // createProduct sets VAT_HIGH, so that is the first suggestion.
        assertEquals(ExactVatCode.HIGH, missing.suggestedVatCode());
    }

    @Test
    public void testDecimalCommaInAmounts() throws Exception {
        MvcResult result = mockMvc.perform(get("/administrator/exact/preview")
                        .param("year", "2026").param("month", "8").param("system", "MOLLIE")
                        .param("receivedAmount", "1.234,56").param("topUpAmount", "€ 12,5"))
                .andExpect(status().isOk())
                .andReturn();

        ExactBookingRequest request = (ExactBookingRequest) result.getModelAndView().getModel().get("request");
        assertEquals(new BigDecimal("1234.56"), request.getReceivedAmount());
        assertEquals(new BigDecimal("12.5"), request.getTopUpAmount());
    }

    @Test
    public void testExponentAmountIsRejected() throws Exception {
        MvcResult result = mockMvc.perform(get("/administrator/exact/preview")
                        .param("year", "2026").param("month", "8").param("system", "MOLLIE")
                        .param("receivedAmount", "1E+999999999"))
                .andExpect(status().isOk())
                .andReturn();

        assertTrue(result.getModelAndView().getModel().containsKey("error"));
        assertFalse(result.getModelAndView().getModel().containsKey("booking"));

        mockMvc.perform(get("/administrator/exact/download")
                        .param("year", "2026").param("month", "8").param("system", "MOLLIE")
                        .param("receivedAmount", "1E+999999999"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/exact"))
                .andExpect(flash().attributeExists("error"));
    }

    @Test
    public void testYearOutOfRange() throws Exception {
        MvcResult result = mockMvc.perform(get("/administrator/exact/preview")
                        .param("year", "2147483647").param("month", "8").param("system", "CHPAY"))
                .andExpect(status().isOk())
                .andReturn();

        assertEquals("The year must be between 2000 and 2999.", result.getModelAndView().getModel().get("error"));
    }

    @Test
    public void testInvalidMembershipFeeIsRefused() throws Exception {
        mockMvc.perform(post("/administrator/exact/settings/general")
                        .param("financialYearStartMonth", "8")
                        .param("membershipCurrentYearFee", "NaN"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("error"));

        assertEquals(5.0, exactConfigService.getSettings().getMembershipCurrentYearFee(), 0.001);
    }

    @Test
    public void testDownloadIncompleteRedirectsToPreview() throws Exception {
        paidOrder(1L);

        mockMvc.perform(get("/administrator/exact/download")
                        .param("year", String.valueOf(today.getYear()))
                        .param("month", String.valueOf(today.getMonthValue()))
                        .param("system", "MOLLIE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/exact/preview?year=" + today.getYear() + "&month="
                        + today.getMonthValue() + "&system=MOLLIE"))
                .andExpect(flash().attributeExists("error"));
    }

    @Test
    public void testDownloadLinkIncludesContextPath() throws Exception {
        // Production and the devcontainer serve the app under /events; the link must keep that prefix.
        ExactSettings settings = exactConfigService.getSettings();
        settings.setMollieRelationCode(111);
        settings.setTransactionCostsAccount(9001);
        settings.setTopUpAccount(9002);
        exactConfigService.saveSettings(settings);
        exactConfigService.saveCommitteeAccount("BEHEER", 4000, false);
        exactConfigService.saveMapping("BEHEER", PRODUCT_TITLE, null, ExactVatCode.HIGH);
        paidOrder(2L);

        mockMvc.perform(get("/events/administrator/exact/preview").contextPath("/events")
                        .param("year", String.valueOf(today.getYear()))
                        .param("month", String.valueOf(today.getMonthValue()))
                        .param("system", "MOLLIE")
                        .param("receivedAmount", "5"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/events/administrator/exact/download?year="
                        + today.getYear() + "&amp;month=" + today.getMonthValue() + "&amp;system=MOLLIE&amp;receivedAmount=5\"")));
    }

    @Test
    public void testSaveChoicesThenDownload() throws Exception {
        ExactSettings settings = exactConfigService.getSettings();
        settings.setMollieRelationCode(111);
        settings.setTransactionCostsAccount(9001);
        settings.setTopUpAccount(9002);
        exactConfigService.saveSettings(settings);

        Product product = paidOrder(2L);

        mockMvc.perform(post("/administrator/exact/choices")
                        .param("year", String.valueOf(today.getYear()))
                        .param("month", String.valueOf(today.getMonthValue()))
                        .param("system", "MOLLIE")
                        .param("receivedAmount", "1.50")
                        .param("committees[0].committee", "BEHEER")
                        .param("committees[0].glAccount", "4000")
                        .param("choices[0].committee", "BEHEER")
                        .param("choices[0].productTitle", PRODUCT_TITLE)
                        .param("choices[0].vatCode", "21I"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/exact/preview?year=" + today.getYear() + "&month="
                        + today.getMonthValue() + "&system=MOLLIE&receivedAmount=1.50"))
                .andExpect(flash().attribute("success", "Saved 1 committee and 1 product."));

        assertEquals(Integer.valueOf(4000), committeeAccountRepository.findById("BEHEER").orElseThrow().getGlAccount());
        ExactProductMapping mapping = exactConfigService.getMappings().stream()
                .filter(m -> m.getProductTitle().equals(PRODUCT_TITLE)).findFirst().orElseThrow();
        assertEquals(ExactVatCode.HIGH, mapping.getVatCode());

        MvcResult result = mockMvc.perform(get("/administrator/exact/download")
                        .param("year", String.valueOf(today.getYear()))
                        .param("month", String.valueOf(today.getMonthValue()))
                        .param("system", "MOLLIE")
                        .param("receivedAmount", "1.50"))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals("application/vnd.ms-excel", result.getResponse().getContentType());
        assertTrue(result.getResponse().getHeader("Content-Disposition").contains("Verkoopboeking Mollie"));

        try (HSSFWorkbook workbook = new HSSFWorkbook(new ByteArrayInputStream(result.getResponse().getContentAsByteArray()))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals("Boekjaar", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Aantal", sheet.getRow(0).getCell(10).getStringCellValue());

            Row ours = null;
            for (Row row : sheet) {
                if (row.getRowNum() > 0 && ("Tickets " + PRODUCT_TITLE).equals(row.getCell(7).getStringCellValue())) {
                    ours = row;
                }
            }
            assertNotNull(ours);
            assertEquals(111, (int) ours.getCell(5).getNumericCellValue());
            assertEquals(4000, (int) ours.getCell(6).getNumericCellValue());
            assertEquals("21I", ours.getCell(8).getStringCellValue());
            assertEquals(product.getCost() * 2, ours.getCell(9).getNumericCellValue(), 0.001);
            assertEquals(2, (int) ours.getCell(10).getNumericCellValue());

            Row last = sheet.getRow(sheet.getLastRowNum());
            assertTrue(last.getCell(7).getStringCellValue().startsWith("Transaction costs Mollie payments"));
            assertEquals(9001, (int) last.getCell(6).getNumericCellValue());
        }
    }

    @Test
    public void testSettingsPage() throws Exception {
        exactConfigService.saveCommitteeAccount("LUCIE", 7012, false);
        exactConfigService.saveMapping("BESTUUR", "Pizza Funghi", 7312, ExactVatCode.EXEMPT);
        exactConfigService.saveMembershipType("1st year", 7410, 7141);

        mockMvc.perform(get("/administrator/exact/settings"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/exact/settings"))
                .andExpect(content().string(containsString("Pizza Funghi")))
                .andExpect(content().string(containsString("7312")))
                .andExpect(content().string(containsString("1st year")));
    }

    @Test
    public void testSaveGeneralSettings() throws Exception {
        mockMvc.perform(post("/administrator/exact/settings/general")
                        .param("financialYearStartMonth", "9")
                        .param("paymentConditionCode", "ON")
                        .param("membershipCurrentYearFee", "6.5")
                        .param("mollieRelationCode", "123")
                        .param("chpayRelationCode", "")
                        .param("transactionCostsAccount", "9001")
                        .param("topUpAccount", "9002"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/exact/settings"))
                .andExpect(flash().attribute("success", "Settings saved."));

        ExactSettings settings = exactConfigService.getSettings();
        assertEquals(9, settings.getFinancialYearStartMonth());
        assertEquals(6.5, settings.getMembershipCurrentYearFee(), 0.001);
        assertEquals(Integer.valueOf(123), settings.getMollieRelationCode());
        assertEquals(null, settings.getChpayRelationCode());
    }

    @Test
    public void testSaveAndDeleteMappings() throws Exception {
        exactConfigService.saveMapping("BESTUUR", "Pizza Funghi", 7312, ExactVatCode.EXEMPT);
        exactConfigService.saveMapping("BESTUUR", "Pizza Margherita", 7312, ExactVatCode.EXEMPT);

        mockMvc.perform(post("/administrator/exact/settings/mappings")
                        .param("rows[0].committee", "BESTUUR")
                        .param("rows[0].productTitle", "pizza funghi")
                        .param("rows[0].glAccount", "6313")
                        .param("rows[0].vatCode", "LOW")
                        .param("rows[1].committee", "BESTUUR")
                        .param("rows[1].productTitle", "Pizza Margherita")
                        .param("rows[1].delete", "true"))
                .andExpect(status().is3xxRedirection());

        assertEquals(1, exactConfigService.getMappings().size());
        ExactProductMapping funghi = exactConfigService.getMappings().get(0);
        assertEquals("Pizza Funghi", funghi.getProductTitle());
        assertEquals(Integer.valueOf(6313), funghi.getGlAccount());
        assertEquals(ExactVatCode.LOW, funghi.getVatCode());
    }

    @Test
    public void testSaveMembershipTypes() throws Exception {
        exactConfigService.saveMembershipType("Master", 7440, 7144);

        mockMvc.perform(post("/administrator/exact/settings/memberships")
                        .param("rows[0].label", "Master")
                        .param("rows[0].currentYearAccount", "8441")
                        .param("rows[0].reserveAccount", "7144")
                        .param("rows[1].label", "Exchange")
                        .param("rows[1].currentYearAccount", "7450")
                        .param("rows[1].reserveAccount", ""))
                .andExpect(status().is3xxRedirection());

        assertEquals(Integer.valueOf(8441), membershipTypeRepository.findById("Master").orElseThrow().getCurrentYearAccount());
        assertEquals(null, membershipTypeRepository.findById("Exchange").orElseThrow().getReserveAccount());

        mockMvc.perform(post("/administrator/exact/settings/memberships")
                        .param("rows[0].label", "Master")
                        .param("rows[0].delete", "true"))
                .andExpect(status().is3xxRedirection());
        assertFalse(membershipTypeRepository.existsById("Master"));
    }

    @Test
    public void testImportConfig() throws Exception {
        String json = """
                {
                  "settings": {"boekjaarstart_maand": 8, "code_betalingsconditie": "ON", "membership_current_year_fee": 5.0},
                  "payment_systems": {
                    "mollie": {"label": "Mollie", "relatiecode": 111},
                    "chpay": {"label": "CHpay", "relatiecode": 222}
                  },
                  "grootboekrekeningen": {
                    "LuCie": {"gbk": 7012, "btw": {"Alcohol ticket": "21I", "Weird ticket": "X"}},
                    "Bedrijvenreis": {"gbk": 7002, "btw": {}},
                    "SympoCie": {"gbk": 7017, "btw": {}},
                    "strikken": {"gbk": 7301, "btw": {}},
                    "Bestuur": {"gbk": {"Pizza Funghi": 7312}, "btw": {"Pizza Funghi": "G", "Valentines rose": "9"}},
                    "Membership": {
                      "1st year": {"current_year_account": 7410, "reserve_account": 7141},
                      "Exchange": {"current_year_account": 7450, "reserve_account": null}
                    },
                    "Transactiekosten": 9001,
                    "Top up": 9002
                  }
                }
                """;
        MockMultipartFile file = new MockMultipartFile("file", "config.json", "application/json",
                json.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/administrator/exact/settings/import").file(file))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/administrator/exact/settings"))
                .andExpect(flash().attribute("success", startsWith("Imported 4 committee accounts, 4 product accounts")))
                .andExpect(flash().attribute("warning", containsString("strikken")))
                .andExpect(flash().attribute("warning", containsString("Weird ticket")));

        ExactSettings settings = exactConfigService.getSettings();
        assertEquals(Integer.valueOf(111), settings.getMollieRelationCode());
        assertEquals(Integer.valueOf(222), settings.getChpayRelationCode());
        assertEquals(Integer.valueOf(9001), settings.getTransactionCostsAccount());
        assertEquals(Integer.valueOf(9002), settings.getTopUpAccount());

        assertEquals(Integer.valueOf(7012), committeeAccountRepository.findById("LUCIE").orElseThrow().getGlAccount());
        assertEquals(Integer.valueOf(7002), committeeAccountRepository.findById("BT").orElseThrow().getGlAccount());
        assertEquals(Integer.valueOf(7017), committeeAccountRepository.findById("SYMPOSIUM").orElseThrow().getGlAccount());
        ExactCommitteeAccount board = committeeAccountRepository.findById("BESTUUR").orElseThrow();
        assertTrue(board.isPerProduct());

        ExactProductMapping funghi = exactConfigService.getMappings().stream()
                .filter(m -> m.getProductTitle().equals("Pizza Funghi")).findFirst().orElseThrow();
        assertEquals("BESTUUR", funghi.getCommittee());
        assertEquals(Integer.valueOf(7312), funghi.getGlAccount());
        assertEquals(ExactVatCode.EXEMPT, funghi.getVatCode());
        ExactProductMapping rose = exactConfigService.getMappings().stream()
                .filter(m -> m.getProductTitle().equals("Valentines rose")).findFirst().orElseThrow();
        assertEquals(ExactVatCode.LOW, rose.getVatCode());

        assertEquals(2, membershipTypeRepository.count());
        assertEquals(null, membershipTypeRepository.findById("Exchange").orElseThrow().getReserveAccount());
    }

    @Test
    public void testImportRejectsOtherJson() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "other.json", "application/json",
                "{\"foo\": 1}".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/administrator/exact/settings/import").file(file))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("error", containsString("grootboekrekeningen")));
    }

    private org.springframework.test.web.servlet.RequestBuilder previewRequest() {
        return get("/administrator/exact/preview")
                .param("year", String.valueOf(today.getYear()))
                .param("month", String.valueOf(today.getMonthValue()))
                .param("system", "MOLLIE")
                .param("receivedAmount", "100");
    }

    /**
     * A product of a Beheer event, paid with Mollie today.
     */
    private Product paidOrder(long amount) throws Exception {
        Event event = createEvent();
        Customer customer = createCustomer();
        Product product = createProduct();
        product.setTitle(PRODUCT_TITLE);
        product.setCost(2.5);
        event.addProduct(product);

        Order order = createOrderSingleProduct(customer, product, amount, OrderStatus.PENDING, "test");
        orderService.updateOrderStatus(order, OrderStatus.PAID);
        return product;
    }
}
