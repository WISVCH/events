package ch.wisv.events.admin.controller;

import ch.wisv.events.ChConnectConfiguration;
import ch.wisv.events.core.model.committee.Committee;
import ch.wisv.events.core.service.committee.CommitteeService;
import ch.wisv.events.core.service.webhook.WebhookService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Settings hub: links to the pages that configure the application (committees, webhooks) and a read-only overview of
 * the configuration that comes from the deployment. Secret values are never shown, only whether they are set.
 */
@Controller
@RequestMapping("/administrator/settings")
@PreAuthorize("hasRole('ADMIN')")
public class DashboardSettingsController extends DashboardController {

    /** CommitteeService. */
    private final CommitteeService committeeService;

    /** WebhookService. */
    private final WebhookService webhookService;

    /** CH Connect settings (admin groups), absent in tests. */
    private final ObjectProvider<ChConnectConfiguration> connectConfiguration;

    /** Flyway, absent when migrations are disabled (as in development). */
    private final ObjectProvider<Flyway> flyway;

    /** Mollie API key. */
    private final String mollieApiKey;

    /** CH Pay API key. */
    private final String chPayApiKey;

    /** SMTP host. */
    private final String mailHost;

    /** Secret of the unsubscribe links in reminder mails. */
    private final String remindersSecret;

    /** Path of the Google Wallet service account key. */
    private final String googleWalletKeyPath;

    /** Administration costs per paid order. */
    private final double administrationCosts;

    /** Link to the general terms and conditions. */
    private final String gtcLink;

    /**
     * DashboardSettingsController constructor.
     *
     * @param committeeService     of type CommitteeService
     * @param webhookService       of type WebhookService
     * @param connectConfiguration of type ObjectProvider
     * @param flyway               of type ObjectProvider
     * @param mollieApiKey         Mollie API key
     * @param chPayApiKey          CH Pay API key
     * @param mailHost             SMTP host
     * @param remindersSecret      reminder unsubscribe secret
     * @param googleWalletKeyPath  Google Wallet key path
     * @param administrationCosts  administration costs
     * @param gtcLink              terms and conditions link
     */
    public DashboardSettingsController(
            CommitteeService committeeService,
            WebhookService webhookService,
            ObjectProvider<ChConnectConfiguration> connectConfiguration,
            ObjectProvider<Flyway> flyway,
            @Value("${mollie.apikey:}") String mollieApiKey,
            @Value("${wisvch.chpay.api-key:}") String chPayApiKey,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${events.reminders.secret:}") String remindersSecret,
            @Value("${googleWallet.serviceKeyPath:}") String googleWalletKeyPath,
            @Value("${administrationCosts}") double administrationCosts,
            @Value("${links.gtc:}") String gtcLink
    ) {
        this.committeeService = committeeService;
        this.webhookService = webhookService;
        this.connectConfiguration = connectConfiguration;
        this.flyway = flyway;
        this.mollieApiKey = mollieApiKey;
        this.chPayApiKey = chPayApiKey;
        this.mailHost = mailHost;
        this.remindersSecret = remindersSecret;
        this.googleWalletKeyPath = googleWalletKeyPath;
        this.administrationCosts = administrationCosts;
        this.gtcLink = gtcLink;
    }

    /**
     * Settings hub [GET "/"].
     *
     * @param model of type Model
     *
     * @return template
     */
    @GetMapping
    public String index(Model model) {
        List<Committee> committees = committeeService.getAll();
        model.addAttribute("committeeCount", committees.size());
        model.addAttribute("activeCommitteeCount", committees.stream().filter(Committee::isActive).count());
        model.addAttribute("webhookCount", webhookService.getAll().size());
        model.addAttribute("configuration", this.configuration());

        return "admin/settings/index";
    }

    /**
     * The deployment's configuration, without secret values.
     *
     * @return rows of the configuration table
     */
    private List<ConfigurationRow> configuration() {
        List<ConfigurationRow> rows = new ArrayList<>();
        rows.add(this.mollie());
        rows.add(isSet(chPayApiKey)
                ? ConfigurationRow.ok("CH Pay", "API key set")
                : ConfigurationRow.warning("CH Pay", "No API key: CH Pay payments fail"));
        rows.add(isSet(mailHost)
                ? ConfigurationRow.ok("Mail", "SMTP server set")
                : ConfigurationRow.warning("Mail", "No SMTP server: no mails are sent"));
        rows.add(isSet(remindersSecret)
                ? ConfigurationRow.ok("Reminder mails", "Unsubscribe secret set")
                : ConfigurationRow.warning("Reminder mails",
                        "No unsubscribe secret: unsubscribe links stop working after a restart"));
        rows.add(isSet(googleWalletKeyPath) && Files.isReadable(Path.of(googleWalletKeyPath))
                ? ConfigurationRow.ok("Google Wallet", "Service account key found")
                : ConfigurationRow.warning("Google Wallet", "No service account key: wallet passes fail"));
        rows.add(ConfigurationRow.info("Administration costs",
                String.format("€%.2f per paid order", administrationCosts)));
        rows.add(ConfigurationRow.info("Terms and conditions", isSet(gtcLink) ? gtcLink : "Not set"));
        ChConnectConfiguration connect = connectConfiguration.getIfAvailable();
        List<String> adminGroups = connect == null ? null : connect.getAdminGroups();
        rows.add(ConfigurationRow.info("Admin groups",
                adminGroups == null || adminGroups.isEmpty() ? "None" : String.join(", ", adminGroups)));
        rows.add(ConfigurationRow.info("Database version", this.databaseVersion()));

        return rows;
    }

    /**
     * Mollie row: live or test mode, judged by the key's prefix.
     *
     * @return ConfigurationRow
     */
    private ConfigurationRow mollie() {
        if (mollieApiKey.startsWith("live_")) {
            return ConfigurationRow.ok("Mollie", "Live mode");
        }
        if (mollieApiKey.startsWith("test_")) {
            return ConfigurationRow.warning("Mollie", "Test mode: payments are not real");
        }

        return ConfigurationRow.warning("Mollie", isSet(mollieApiKey)
                ? "API key is not a Mollie live_ or test_ key: iDEAL and card payments fail"
                : "No API key: iDEAL and card payments fail");
    }

    /**
     * Latest applied migration.
     *
     * @return version and description, or a note when migrations are off
     */
    private String databaseVersion() {
        Flyway instance = flyway.getIfAvailable();
        if (instance == null) {
            return "Migrations disabled";
        }
        MigrationInfo current = instance.info().current();

        return current == null ? "No migrations applied" : current.getVersion() + " (" + current.getDescription() + ")";
    }

    /**
     * Whether a property has a value. Spring's "null" placeholder default counts as unset.
     *
     * @param value property value
     *
     * @return boolean
     */
    private static boolean isSet(String value) {
        return value != null && !value.isBlank() && !"null".equals(value);
    }

    /**
     * One row of the configuration table.
     *
     * @param name   setting name
     * @param value  what to show
     * @param status ok, warning or info
     */
    public record ConfigurationRow(String name, String value, String status) {

        static ConfigurationRow ok(String name, String value) {
            return new ConfigurationRow(name, value, "ok");
        }

        static ConfigurationRow warning(String name, String value) {
            return new ConfigurationRow(name, value, "warning");
        }

        static ConfigurationRow info(String name, String value) {
            return new ConfigurationRow(name, value, "info");
        }
    }
}
