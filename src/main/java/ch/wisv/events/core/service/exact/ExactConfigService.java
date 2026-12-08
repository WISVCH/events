package ch.wisv.events.core.service.exact;

import ch.wisv.events.core.model.exact.ExactCommitteeAccount;
import ch.wisv.events.core.model.exact.ExactMembershipType;
import ch.wisv.events.core.model.exact.ExactProductMapping;
import ch.wisv.events.core.model.exact.ExactSettings;
import ch.wisv.events.core.model.exact.ExactVatCode;
import java.io.InputStream;
import java.util.List;

/**
 * The treasurer's settings for the Exact export: fixed settings, GL accounts of committees, GL accounts and Btw-codes
 * per committee and product title, and membership types.
 */
public interface ExactConfigService {

    /**
     * The settings, or the defaults when they were never saved.
     *
     * @return ExactSettings
     */
    ExactSettings getSettings();

    /**
     * Save the settings.
     *
     * @param settings settings
     */
    void saveSettings(ExactSettings settings);

    /**
     * An account entry for every committee, by display name; committees without one get an empty, unsaved entry.
     *
     * @return List of ExactCommitteeAccount
     */
    List<ExactCommitteeAccount> getCommitteeAccounts();

    /**
     * Save a committee's GL account. A committee without account that does not book per product is removed.
     *
     * @param committee  committee name
     * @param glAccount  GL account, or null
     * @param perProduct whether each product of the committee is booked to its own account
     */
    void saveCommitteeAccount(String committee, Integer glAccount, boolean perProduct);

    /**
     * All membership types, by label.
     *
     * @return List of ExactMembershipType
     */
    List<ExactMembershipType> getMembershipTypes();

    /**
     * Add or change a membership type.
     *
     * @param label              text to look for in the product title
     * @param currentYearAccount GL account of the current-year part
     * @param reserveAccount     GL account of the reserve part, or null for no split
     */
    void saveMembershipType(String label, Integer currentYearAccount, Integer reserveAccount);

    /**
     * Remove a membership type.
     *
     * @param label label
     */
    void deleteMembershipType(String label);

    /**
     * All saved GL accounts and Btw-codes per committee and product title.
     *
     * @return List of ExactProductMapping
     */
    List<ExactProductMapping> getMappings();

    /**
     * Set the GL account and Btw-code of a committee and product title, matching the title without regard to case.
     * When both are null the entry is removed.
     *
     * @param committee    committee name
     * @param productTitle product title
     * @param glAccount    GL account, or null for the committee account
     * @param vatCode      Btw-code, or null
     */
    void saveMapping(String committee, String productTitle, Integer glAccount, ExactVatCode vatCode);

    /**
     * Save what the treasurer filled in for a product on the export page. Only the given values change.
     *
     * @param committee    committee name
     * @param productTitle product title
     * @param glAccount    the product's own GL account, or null to leave it as it is
     * @param vatCode      Btw-code, or null to leave it as it is
     */
    void applyChoice(String committee, String productTitle, Integer glAccount, ExactVatCode vatCode);

    /**
     * Import the config.json of the script the treasurer used before. Existing values are overwritten by the ones in
     * the file; values not in the file stay.
     *
     * @param json config.json
     *
     * @return what was imported
     *
     * @throws IllegalArgumentException if the file is not a config.json
     */
    ExactImportResult importConfig(InputStream json);

    /**
     * A builder with the current settings.
     *
     * @return ExactBookingBuilder
     */
    ExactBookingBuilder builder();
}
