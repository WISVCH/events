package ch.wisv.events.admin.controller;

import ch.wisv.events.admin.utils.ExactForms;
import ch.wisv.events.core.model.exact.ExactCommitteeAccount;
import ch.wisv.events.core.model.exact.ExactPaymentSystem;
import ch.wisv.events.core.model.exact.ExactProductMapping;
import ch.wisv.events.core.model.exact.ExactSettings;
import ch.wisv.events.core.model.exact.ExactVatCode;
import ch.wisv.events.core.service.committee.CommitteeService;
import ch.wisv.events.core.service.exact.ExactBooking;
import ch.wisv.events.core.service.exact.ExactBookingRequest;
import ch.wisv.events.core.service.exact.ExactConfigService;
import ch.wisv.events.core.service.exact.ExactExportService;
import ch.wisv.events.core.service.exact.ExactImportResult;
import java.beans.PropertyEditorSupport;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Monthly booking file for the treasurer's Exact import, and the settings it needs.
 *
 * <p>The treasurer picks a month and payment system and enters the figures that are not in events. The page then
 * shows every line of the booking. Products without a known GL account or Btw-code are listed with suggestions; what
 * the treasurer saves there is remembered for the next months. The file can be downloaded once nothing is missing.
 */
@Controller
@RequestMapping("/administrator/exact")
@PreAuthorize("hasRole('ADMIN')")
public class DashboardExactController extends DashboardController {

    private static final String BASE = "/administrator/exact";

    private static final String REDIRECT_SETTINGS = "redirect:" + BASE + "/settings";

    /** More rows than Spring's default limit of 256 can be posted at once (all saved products). */
    private static final int MAX_FORM_ROWS = 10_000;

    /** An amount in euros, after a decimal comma has been turned into a point. */
    private static final Pattern AMOUNT = Pattern.compile("-?\\d{1,12}(\\.\\d{1,6})?");

    private final ExactExportService exportService;

    private final ExactConfigService configService;

    private final CommitteeService committeeService;

    /**
     * DashboardExactController constructor.
     *
     * @param exportService    of type ExactExportService
     * @param configService    of type ExactConfigService
     * @param committeeService of type CommitteeService
     */
    public DashboardExactController(
            ExactExportService exportService,
            ExactConfigService configService,
            CommitteeService committeeService
    ) {
        this.exportService = exportService;
        this.configService = configService;
        this.committeeService = committeeService;
    }

    /**
     * Accept amounts written with a decimal comma, and allow posting many rows.
     *
     * @param binder of type WebDataBinder
     */
    @InitBinder
    public void initBinder(WebDataBinder binder) {
        binder.setAutoGrowCollectionLimit(MAX_FORM_ROWS);
        binder.registerCustomEditor(BigDecimal.class, new PropertyEditorSupport() {
            @Override
            public void setAsText(String text) {
                String cleaned = StringUtils.deleteWhitespace(StringUtils.defaultString(text)).replace("€", "");
                if (cleaned.isEmpty()) {
                    setValue(null);
                    return;
                }
                // "1.234,56" and "1234,56" are Dutch notation; "1234.56" is not changed.
                if (cleaned.contains(",")) {
                    cleaned = cleaned.replace(".", "").replace(',', '.');
                }
                // Plain amounts only: exponent notation such as 1E+999999999 would make rounding build a huge number.
                if (!AMOUNT.matcher(cleaned).matches()) {
                    throw new IllegalArgumentException("Not an amount: " + text);
                }
                setValue(new BigDecimal(cleaned));
            }

            @Override
            public String getAsText() {
                return getValue() == null ? "" : ((BigDecimal) getValue()).toPlainString();
            }
        });
    }

    /**
     * Export page without a booking [GET "/"].
     *
     * @param model of type Model
     *
     * @return template
     */
    @GetMapping
    public String index(Model model) {
        model.addAttribute("request", new ExactBookingRequest());
        addFormAttributes(model);

        return "admin/exact/index";
    }

    /**
     * Export page with the booking for a month [GET "/preview"].
     *
     * @param request       month, payment system and figures
     * @param bindingResult binding errors, such as text in a number field
     * @param model         of type Model
     *
     * @return template
     */
    @GetMapping("/preview")
    public String preview(@ModelAttribute("request") ExactBookingRequest request, BindingResult bindingResult, Model model) {
        addFormAttributes(model);
        if (bindingResult.hasErrors()) {
            model.addAttribute(FLASH_ERROR, "Some fields could not be read: " + bindingResult.getFieldErrors().stream()
                    .map(error -> error.getField()).distinct().collect(Collectors.joining(", ")) + ".");
            return "admin/exact/index";
        }
        try {
            ExactBooking booking = exportService.preview(request);
            model.addAttribute("booking", booking);
            model.addAttribute("choices", new ExactForms.Choices());
            model.addAttribute("downloadUrl", url("/download", request));
            model.addAttribute("fileName", exportService.fileName(request));
        } catch (IllegalArgumentException e) {
            model.addAttribute(FLASH_ERROR, e.getMessage());
        }

        return "admin/exact/index";
    }

    /**
     * Save the GL accounts and Btw-codes filled in on the export page [POST "/choices"].
     *
     * @param request  month and figures, to return to the same booking
     * @param choices  what was filled in
     * @param redirect of type RedirectAttributes
     *
     * @return redirect to the booking
     */
    @PostMapping("/choices")
    public String saveChoices(
            @ModelAttribute("request") ExactBookingRequest request,
            @ModelAttribute("choices") ExactForms.Choices choices,
            RedirectAttributes redirect
    ) {
        int committees = 0;
        for (ExactForms.CommitteeAccount committee : choices.getCommittees()) {
            if (StringUtils.isBlank(committee.getCommittee())
                    || (committee.getGlAccount() == null && !committee.isPerProduct())) {
                continue;
            }
            configService.saveCommitteeAccount(committee.getCommittee(), committee.getGlAccount(), committee.isPerProduct());
            committees++;
        }

        int products = 0;
        for (ExactForms.Choice choice : choices.getChoices()) {
            if (StringUtils.isAnyBlank(choice.getCommittee(), choice.getProductTitle())) {
                continue;
            }
            ExactVatCode vatCode = ExactVatCode.fromCode(choice.getVatCode()).orElse(null);
            if (choice.getGlAccount() == null && vatCode == null) {
                continue;
            }
            configService.applyChoice(choice.getCommittee(), choice.getProductTitle(), choice.getGlAccount(), vatCode);
            products++;
        }
        redirect.addFlashAttribute(FLASH_SUCCESS, "Saved " + count(committees, "committee") + " and "
                + count(products, "product") + ".");

        return "redirect:" + url("/preview", request);
    }

    /**
     * Download the Exact import file [GET "/download"].
     *
     * @param request       month, payment system and figures
     * @param bindingResult binding errors, such as text in a number field
     * @param redirect      of type RedirectAttributes
     *
     * @return the .xls file, or a redirect to the booking when it is not complete
     */
    @GetMapping("/download")
    public Object download(@ModelAttribute("request") ExactBookingRequest request, BindingResult bindingResult,
            RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            redirect.addFlashAttribute(FLASH_ERROR, "Some fields could not be read. Check them and show the booking again.");
            return "redirect:" + BASE;
        }
        try {
            byte[] file = exportService.export(request);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                            .filename(exportService.fileName(request)).build().toString())
                    .contentType(MediaType.parseMediaType("application/vnd.ms-excel"))
                    .body(file);
        } catch (IllegalStateException | IllegalArgumentException e) {
            redirect.addFlashAttribute(FLASH_ERROR, "The file cannot be made yet: " + e.getMessage()
                    + " Fill in what is missing below first.");
            return "redirect:" + url("/preview", request);
        }
    }

    /**
     * Settings page [GET "/settings"].
     *
     * @param model of type Model
     *
     * @return template
     */
    @GetMapping("/settings")
    public String settings(Model model) {
        model.addAttribute("settings", configService.getSettings());

        ExactForms.CommitteeAccounts committees = new ExactForms.CommitteeAccounts();
        for (ExactCommitteeAccount account : configService.getCommitteeAccounts()) {
            ExactForms.CommitteeAccount row = new ExactForms.CommitteeAccount();
            row.setCommittee(account.getCommittee());
            row.setGlAccount(account.getGlAccount());
            row.setPerProduct(account.isPerProduct());
            committees.getRows().add(row);
        }
        model.addAttribute("committees", committees);

        ExactForms.MembershipTypes memberships = new ExactForms.MembershipTypes();
        configService.getMembershipTypes().forEach(type -> {
            ExactForms.MembershipType row = new ExactForms.MembershipType();
            row.setLabel(type.getLabel());
            row.setCurrentYearAccount(type.getCurrentYearAccount());
            row.setReserveAccount(type.getReserveAccount());
            memberships.getRows().add(row);
        });
        memberships.getRows().add(new ExactForms.MembershipType());
        model.addAttribute("memberships", memberships);

        ExactForms.Mappings mappings = new ExactForms.Mappings();
        for (ExactProductMapping mapping : configService.getMappings()) {
            ExactForms.Mapping row = new ExactForms.Mapping();
            row.setCommittee(mapping.getCommittee());
            row.setProductTitle(mapping.getProductTitle());
            row.setGlAccount(mapping.getGlAccount());
            row.setVatCode(mapping.getVatCode() == null ? null : mapping.getVatCode().name());
            mappings.getRows().add(row);
        }
        model.addAttribute("mappings", mappings);

        model.addAttribute("committeeNames", committeeNames());
        model.addAttribute("vatCodes", ExactVatCode.values());

        return "admin/exact/settings";
    }

    /**
     * Save the general settings [POST "/settings/general"].
     *
     * @param settings      settings
     * @param bindingResult binding errors
     * @param redirect      of type RedirectAttributes
     *
     * @return redirect
     */
    @PostMapping("/settings/general")
    public String saveSettings(@ModelAttribute ExactSettings settings, BindingResult bindingResult, RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            redirect.addFlashAttribute(FLASH_ERROR, "Fill in whole numbers for months, codes and accounts.");
            return REDIRECT_SETTINGS;
        }
        try {
            configService.saveSettings(settings);
            redirect.addFlashAttribute(FLASH_SUCCESS, "Settings saved.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());
        }

        return REDIRECT_SETTINGS;
    }

    /**
     * Save the GL accounts of the committees [POST "/settings/committees"].
     *
     * @param committees committee accounts
     * @param redirect   of type RedirectAttributes
     *
     * @return redirect
     */
    @PostMapping("/settings/committees")
    public String saveCommittees(@ModelAttribute("committees") ExactForms.CommitteeAccounts committees,
            RedirectAttributes redirect) {
        committees.getRows().stream()
                .filter(row -> StringUtils.isNotBlank(row.getCommittee()))
                .forEach(row -> configService.saveCommitteeAccount(row.getCommittee(), row.getGlAccount(), row.isPerProduct()));
        redirect.addFlashAttribute(FLASH_SUCCESS, "Committee accounts saved.");

        return REDIRECT_SETTINGS;
    }

    /**
     * Save, add and remove membership types [POST "/settings/memberships"].
     *
     * @param memberships membership types
     * @param redirect    of type RedirectAttributes
     *
     * @return redirect
     */
    @PostMapping("/settings/memberships")
    public String saveMemberships(@ModelAttribute("memberships") ExactForms.MembershipTypes memberships,
            RedirectAttributes redirect) {
        for (ExactForms.MembershipType row : memberships.getRows()) {
            if (StringUtils.isBlank(row.getLabel())) {
                continue;
            }
            if (row.isDelete()) {
                configService.deleteMembershipType(row.getLabel().trim());
            } else {
                configService.saveMembershipType(row.getLabel(), row.getCurrentYearAccount(), row.getReserveAccount());
            }
        }
        redirect.addFlashAttribute(FLASH_SUCCESS, "Membership types saved.");

        return REDIRECT_SETTINGS;
    }

    /**
     * Save and remove product GL accounts and Btw-codes [POST "/settings/mappings"].
     *
     * @param mappings product GL accounts and Btw-codes
     * @param redirect of type RedirectAttributes
     *
     * @return redirect
     */
    @PostMapping("/settings/mappings")
    public String saveMappings(@ModelAttribute("mappings") ExactForms.Mappings mappings, RedirectAttributes redirect) {
        for (ExactForms.Mapping row : mappings.getRows()) {
            if (StringUtils.isAnyBlank(row.getCommittee(), row.getProductTitle())) {
                continue;
            }
            if (row.isDelete()) {
                configService.saveMapping(row.getCommittee(), row.getProductTitle(), null, null);
            } else {
                configService.saveMapping(row.getCommittee(), row.getProductTitle(), row.getGlAccount(),
                        ExactVatCode.fromCode(row.getVatCode()).orElse(null));
            }
        }
        redirect.addFlashAttribute(FLASH_SUCCESS, "Products saved.");

        return REDIRECT_SETTINGS;
    }

    /**
     * Import the config.json of the old script [POST "/settings/import"].
     *
     * @param file     config.json
     * @param redirect of type RedirectAttributes
     *
     * @return redirect
     */
    @PostMapping("/settings/import")
    public String importConfig(@RequestParam("file") MultipartFile file, RedirectAttributes redirect) {
        if (file.isEmpty()) {
            redirect.addFlashAttribute(FLASH_ERROR, "Choose the config.json file to import.");
            return REDIRECT_SETTINGS;
        }
        try (InputStream json = file.getInputStream()) {
            ExactImportResult result = configService.importConfig(json);
            redirect.addFlashAttribute(FLASH_SUCCESS, "Imported " + result.committees() + " committee accounts, "
                    + result.mappings() + " product accounts and Btw-codes, and " + result.membershipTypes()
                    + " membership types.");
            if (!result.skipped().isEmpty()) {
                redirect.addFlashAttribute("warning", "Not imported: " + String.join("; ", result.skipped()) + ".");
            }
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());
        } catch (IOException e) {
            redirect.addFlashAttribute(FLASH_ERROR, "The file could not be read.");
        }

        return REDIRECT_SETTINGS;
    }

    private void addFormAttributes(Model model) {
        model.addAttribute("systems", ExactPaymentSystem.values());
        model.addAttribute("vatCodes", ExactVatCode.values());
        ExactSettings settings = configService.getSettings();
        model.addAttribute("settingsReady", Arrays.stream(ExactPaymentSystem.values())
                .anyMatch(system -> settings.relationCode(system) != null));
    }

    private Map<String, String> committeeNames() {
        return committeeService.getAll().stream().collect(Collectors.toMap(
                committee -> committee.getName(), committee -> committee.getDisplayName(), (a, b) -> a));
    }

    /**
     * URL of a page of this controller with the request as query parameters.
     */
    private static String url(String path, ExactBookingRequest request) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(BASE + path)
                .queryParam("year", request.getYear())
                .queryParam("month", request.getMonth())
                .queryParam("system", request.getSystem().name());
        Map<String, Object> optional = new LinkedHashMap<>();
        optional.put("receivedAmount", plain(request.getReceivedAmount()));
        optional.put("topUpAmount", plain(request.getTopUpAmount()));
        optional.put("topUpCount", request.getTopUpCount());
        optional.put("financialYear", request.getFinancialYear());
        optional.put("period", request.getPeriod());
        optional.put("invoiceDate", StringUtils.trimToNull(request.getInvoiceDate()));
        optional.put("description", StringUtils.trimToNull(request.getDescription()));
        optional.forEach((name, value) -> {
            if (value != null) {
                builder.queryParam(name, value);
            }
        });
        return builder.encode().build().toUriString();
    }

    private static String count(int number, String noun) {
        return number + " " + noun + (number == 1 ? "" : "s");
    }

    private static String plain(BigDecimal amount) {
        return amount == null ? null : amount.toPlainString();
    }
}
