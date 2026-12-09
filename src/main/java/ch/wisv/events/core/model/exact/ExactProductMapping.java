package ch.wisv.events.core.model.exact;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * How the treasurer books a product in Exact: its Btw-code and, if it does not use the committee account, its own
 * GL account.
 *
 * <p>Keyed by committee and product title rather than by product, because events create a new product for every
 * edition (a "Pizza Funghi" at every study evening) and those should book the same way. Titles are matched without
 * regard to case.
 */
@Entity
@Table(name = "exact_product_mapping", uniqueConstraints = @UniqueConstraint(
        name = "uk_exact_product_mapping", columnNames = {"committee", "product_title"}))
@Getter
@Setter
@NoArgsConstructor
public class ExactProductMapping {

    /** ID. */
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "exact_product_mapping_seq")
    private Integer id;

    /** Committee name, as stored on events. */
    @Column(name = "committee", nullable = false)
    private String committee;

    /** Product title. */
    @Column(name = "product_title", nullable = false)
    private String productTitle;

    /** GL account for this product; null means the committee account. */
    @Column(name = "gl_account")
    private Integer glAccount;

    /** Btw-code; null when not known yet. */
    @Enumerated(EnumType.STRING)
    @Column(name = "vat_code")
    private ExactVatCode vatCode;

    /**
     * ExactProductMapping constructor.
     *
     * @param committee    committee name
     * @param productTitle product title
     */
    public ExactProductMapping(String committee, String productTitle) {
        this.committee = committee;
        this.productTitle = productTitle;
    }
}
