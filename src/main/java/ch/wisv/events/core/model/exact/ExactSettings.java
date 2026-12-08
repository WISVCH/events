package ch.wisv.events.core.model.exact;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Settings of the Exact export that are the same every month. There is a single row, with id 1.
 *
 * <p>They live in the database rather than in the code or application config because the account numbers are not
 * meant to be in the public repository.
 */
@Entity
@Table(name = "exact_settings")
@Getter
@Setter
public class ExactSettings {

    /** ID of the only row. */
    public static final int SINGLETON_ID = 1;

    /** ID, always {@link #SINGLETON_ID}. */
    @Id
    private Integer id = SINGLETON_ID;

    /** Calendar month the financial year (boekjaar) starts in; 8 is August. */
    @Column(name = "financial_year_start_month", nullable = false)
    private int financialYearStartMonth = 8;

    /** Code betalingsconditie written on every line. */
    @Column(name = "payment_condition_code")
    private String paymentConditionCode = "ON";

    /** Part of a membership fee, per member, that is income for the current year. */
    @Column(name = "membership_current_year_fee", nullable = false)
    private double membershipCurrentYearFee = 5.0;

    /** Relatiecode of Mollie. */
    @Column(name = "mollie_relation_code")
    private Integer mollieRelationCode;

    /** Relatiecode of CH Pay. */
    @Column(name = "chpay_relation_code")
    private Integer chpayRelationCode;

    /** GL account of the Mollie transaction costs line. */
    @Column(name = "transaction_costs_account")
    private Integer transactionCostsAccount;

    /** GL account of the Mollie top up line. */
    @Column(name = "top_up_account")
    private Integer topUpAccount;

    /**
     * Relatiecode of a payment system.
     *
     * @param system payment system
     *
     * @return relatiecode, or null when not set
     */
    public Integer relationCode(ExactPaymentSystem system) {
        return system == ExactPaymentSystem.MOLLIE ? mollieRelationCode : chpayRelationCode;
    }
}
