package ch.wisv.events.core.service.exact;

import ch.wisv.events.core.model.committee.Committee;
import ch.wisv.events.core.model.exact.ExactCommitteeAccount;
import ch.wisv.events.core.model.exact.ExactMembershipType;
import ch.wisv.events.core.model.exact.ExactProductMapping;
import ch.wisv.events.core.model.exact.ExactSettings;
import ch.wisv.events.core.model.exact.ExactVatCode;
import ch.wisv.events.core.repository.ExactCommitteeAccountRepository;
import ch.wisv.events.core.repository.ExactMembershipTypeRepository;
import ch.wisv.events.core.repository.ExactProductMappingRepository;
import ch.wisv.events.core.repository.ExactSettingsRepository;
import ch.wisv.events.core.service.committee.CommitteeService;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * ExactConfigServiceImpl class.
 */
@Service
public class ExactConfigServiceImpl implements ExactConfigService {

    /** Entries of "grootboekrekeningen" in config.json that are not committees. */
    private static final String MEMBERSHIP_KEY = "Membership";

    private static final String TRANSACTION_COSTS_KEY = "Transactiekosten";

    private static final String TOP_UP_KEY = "Top up";

    /** Names the script's config used for committees that events calls differently, lower case. */
    private static final Map<String, String> COMMITTEE_ALIASES = Map.of(
            "bedrijvenreis", "BT",
            "hackathon", "HACKDELFT",
            "sympocie", "SYMPOSIUM"
    );

    private final ExactSettingsRepository settingsRepository;

    private final ExactCommitteeAccountRepository committeeAccountRepository;

    private final ExactProductMappingRepository mappingRepository;

    private final ExactMembershipTypeRepository membershipTypeRepository;

    private final CommitteeService committeeService;

    /**
     * ExactConfigServiceImpl constructor.
     *
     * @param settingsRepository         of type ExactSettingsRepository
     * @param committeeAccountRepository of type ExactCommitteeAccountRepository
     * @param mappingRepository          of type ExactProductMappingRepository
     * @param membershipTypeRepository   of type ExactMembershipTypeRepository
     * @param committeeService           of type CommitteeService
     */
    public ExactConfigServiceImpl(
            ExactSettingsRepository settingsRepository,
            ExactCommitteeAccountRepository committeeAccountRepository,
            ExactProductMappingRepository mappingRepository,
            ExactMembershipTypeRepository membershipTypeRepository,
            CommitteeService committeeService
    ) {
        this.settingsRepository = settingsRepository;
        this.committeeAccountRepository = committeeAccountRepository;
        this.mappingRepository = mappingRepository;
        this.membershipTypeRepository = membershipTypeRepository;
        this.committeeService = committeeService;
    }

    @Override
    public ExactSettings getSettings() {
        return settingsRepository.findById(ExactSettings.SINGLETON_ID).orElseGet(ExactSettings::new);
    }

    @Override
    public void saveSettings(ExactSettings settings) {
        if (settings.getFinancialYearStartMonth() < 1 || settings.getFinancialYearStartMonth() > 12) {
            throw new IllegalArgumentException("The month the financial year starts in must be between 1 and 12.");
        }
        double fee = settings.getMembershipCurrentYearFee();
        if (!Double.isFinite(fee) || fee < 0 || fee > 10_000) {
            throw new IllegalArgumentException("The membership current-year fee must be an amount between 0 and 10000.");
        }
        settings.setId(ExactSettings.SINGLETON_ID);
        settings.setPaymentConditionCode(StringUtils.trimToNull(settings.getPaymentConditionCode()));
        settingsRepository.save(settings);
    }

    @Override
    public List<ExactCommitteeAccount> getCommitteeAccounts() {
        Map<String, ExactCommitteeAccount> saved = new HashMap<>();
        committeeAccountRepository.findAll().forEach(account -> saved.put(account.getCommittee(), account));

        return committeeService.getAll().stream()
                .map(committee -> saved.getOrDefault(committee.getName(), new ExactCommitteeAccount(committee.getName())))
                .toList();
    }

    @Override
    @Transactional
    public void saveCommitteeAccount(String committee, Integer glAccount, boolean perProduct) {
        if (glAccount == null && !perProduct) {
            committeeAccountRepository.deleteById(committee);
            return;
        }
        ExactCommitteeAccount account = committeeAccountRepository.findById(committee)
                .orElseGet(() -> new ExactCommitteeAccount(committee));
        account.setGlAccount(perProduct ? null : glAccount);
        account.setPerProduct(perProduct);
        committeeAccountRepository.save(account);
    }

    @Override
    public List<ExactMembershipType> getMembershipTypes() {
        return membershipTypeRepository.findAllByOrderByLabelAsc();
    }

    @Override
    public void saveMembershipType(String label, Integer currentYearAccount, Integer reserveAccount) {
        String trimmed = StringUtils.trimToNull(label);
        if (trimmed == null) {
            throw new IllegalArgumentException("A membership type needs a label.");
        }
        ExactMembershipType type = membershipTypeRepository.findById(trimmed)
                .orElseGet(() -> new ExactMembershipType(trimmed));
        type.setCurrentYearAccount(currentYearAccount);
        type.setReserveAccount(reserveAccount);
        membershipTypeRepository.save(type);
    }

    @Override
    public void deleteMembershipType(String label) {
        membershipTypeRepository.deleteById(label);
    }

    @Override
    public List<ExactProductMapping> getMappings() {
        return mappingRepository.findAllByOrderByCommitteeAscProductTitleAsc();
    }

    @Override
    @Transactional
    public void saveMapping(String committee, String productTitle, Integer glAccount, ExactVatCode vatCode) {
        Optional<ExactProductMapping> existing = findMapping(committee, productTitle);
        if (glAccount == null && vatCode == null) {
            existing.ifPresent(mappingRepository::delete);
            return;
        }
        ExactProductMapping mapping = existing.orElseGet(() -> new ExactProductMapping(committee, productTitle.trim()));
        mapping.setGlAccount(glAccount);
        mapping.setVatCode(vatCode);
        mappingRepository.save(mapping);
    }

    @Override
    @Transactional
    public void applyChoice(String committee, String productTitle, Integer glAccount, ExactVatCode vatCode) {
        if (glAccount == null && vatCode == null) {
            return;
        }
        ExactProductMapping mapping = findMapping(committee, productTitle)
                .orElseGet(() -> new ExactProductMapping(committee, productTitle.trim()));
        if (glAccount != null) {
            mapping.setGlAccount(glAccount);
        }
        if (vatCode != null) {
            mapping.setVatCode(vatCode);
        }
        mappingRepository.save(mapping);
    }

    @Override
    @Transactional
    public ExactImportResult importConfig(InputStream json) {
        JsonNode root;
        try {
            root = JsonMapper.builder().build().readTree(json);
        } catch (JacksonException e) {
            throw new IllegalArgumentException("The file is not valid JSON: " + e.getOriginalMessage());
        }
        JsonNode accounts = root == null ? null : root.path("grootboekrekeningen");
        if (accounts == null || !accounts.isObject()) {
            throw new IllegalArgumentException("The file has no \"grootboekrekeningen\"; is it the script's config.json?");
        }

        List<String> skipped = new ArrayList<>();
        importSettings(root, accounts);

        int membershipTypes = 0;
        for (Map.Entry<String, JsonNode> type : accounts.path(MEMBERSHIP_KEY).properties()) {
            saveMembershipType(type.getKey(), intOrNull(type.getValue().path("current_year_account")),
                    intOrNull(type.getValue().path("reserve_account")));
            membershipTypes++;
        }

        int committees = 0;
        int mappings = 0;
        for (Map.Entry<String, JsonNode> entry : accounts.properties()) {
            String name = entry.getKey();
            if (List.of(MEMBERSHIP_KEY, TRANSACTION_COSTS_KEY, TOP_UP_KEY).contains(name)) {
                continue;
            }
            Optional<String> committee = resolveCommittee(name);
            if (committee.isEmpty()) {
                skipped.add(name + ": there is no committee with this name in events");
                continue;
            }

            JsonNode gbk = entry.getValue().isNumber() ? entry.getValue() : entry.getValue().path("gbk");
            if (gbk.isNumber()) {
                saveCommitteeAccount(committee.get(), gbk.asInt(), false);
                committees++;
            } else if (gbk.isObject()) {
                saveCommitteeAccount(committee.get(), null, true);
                committees++;
                for (Map.Entry<String, JsonNode> product : gbk.properties()) {
                    if (product.getValue().isNumber()) {
                        applyChoice(committee.get(), product.getKey(), product.getValue().asInt(), null);
                        mappings++;
                    }
                }
            }

            for (Map.Entry<String, JsonNode> product : entry.getValue().path("btw").properties()) {
                Optional<ExactVatCode> code = ExactVatCode.fromCode(product.getValue().asString(""));
                if (code.isPresent()) {
                    applyChoice(committee.get(), product.getKey(), null, code.get());
                    mappings++;
                } else {
                    skipped.add(name + " / " + product.getKey() + ": unknown Btw-code " + product.getValue());
                }
            }
        }

        return new ExactImportResult(committees, mappings, membershipTypes, skipped);
    }

    private void importSettings(JsonNode root, JsonNode accounts) {
        ExactSettings settings = getSettings();
        JsonNode general = root.path("settings");
        if (general.path("boekjaarstart_maand").isNumber()) {
            settings.setFinancialYearStartMonth(general.path("boekjaarstart_maand").asInt());
        }
        if (general.path("code_betalingsconditie").isString()) {
            settings.setPaymentConditionCode(general.path("code_betalingsconditie").asString());
        }
        if (general.path("membership_current_year_fee").isNumber()) {
            settings.setMembershipCurrentYearFee(general.path("membership_current_year_fee").asDouble());
        }
        JsonNode systems = root.path("payment_systems");
        if (systems.path("mollie").path("relatiecode").isNumber()) {
            settings.setMollieRelationCode(systems.path("mollie").path("relatiecode").asInt());
        }
        if (systems.path("chpay").path("relatiecode").isNumber()) {
            settings.setChpayRelationCode(systems.path("chpay").path("relatiecode").asInt());
        }
        if (accounts.path(TRANSACTION_COSTS_KEY).isNumber()) {
            settings.setTransactionCostsAccount(accounts.path(TRANSACTION_COSTS_KEY).asInt());
        }
        if (accounts.path(TOP_UP_KEY).isNumber()) {
            settings.setTopUpAccount(accounts.path(TOP_UP_KEY).asInt());
        }
        saveSettings(settings);
    }

    /**
     * The events committee a name in config.json stands for: matched on name or display name without regard to
     * case, or through {@link #COMMITTEE_ALIASES}.
     */
    private Optional<String> resolveCommittee(String name) {
        String lower = name.trim().toLowerCase(Locale.ROOT);
        String wanted = COMMITTEE_ALIASES.getOrDefault(lower, name.trim());
        return committeeService.getAll().stream()
                .filter(committee -> committee.getName().equalsIgnoreCase(wanted)
                        || committee.getDisplayName().equalsIgnoreCase(wanted))
                .map(Committee::getName)
                .findFirst();
    }

    private Optional<ExactProductMapping> findMapping(String committee, String productTitle) {
        String key = ExactBookingBuilder.key(committee, productTitle);
        return mappingRepository.findAll().stream()
                .filter(mapping -> ExactBookingBuilder.key(mapping.getCommittee(), mapping.getProductTitle()).equals(key))
                .findFirst();
    }

    private static Integer intOrNull(JsonNode node) {
        return node.isNumber() ? node.asInt() : null;
    }

    @Override
    public ExactBookingBuilder builder() {
        return new ExactBookingBuilder(
                getSettings(),
                committeeAccountRepository.findAll(),
                mappingRepository.findAll(),
                membershipTypeRepository.findAll(),
                committeeService::displayName);
    }
}
