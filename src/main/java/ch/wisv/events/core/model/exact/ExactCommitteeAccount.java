package ch.wisv.events.core.model.exact;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * GL account (grootboekrekening) a committee's ticket sales are booked to in Exact.
 *
 * <p>Some committees (the board, Beheer) book every product to its own account. Those are marked per product and
 * have no committee account; their accounts are in {@link ExactProductMapping}.
 */
@Entity
@Table(name = "exact_committee_account")
@Getter
@Setter
@NoArgsConstructor
public class ExactCommitteeAccount {

    /** Committee name, as stored on events. */
    @Id
    @Column(name = "committee", nullable = false, updatable = false)
    private String committee;

    /** GL account for all of the committee's products, unless a product has its own. */
    @Column(name = "gl_account")
    private Integer glAccount;

    /** Whether each product of this committee is booked to its own account instead of a committee account. */
    @Column(name = "per_product", nullable = false)
    private boolean perProduct;

    /**
     * ExactCommitteeAccount constructor.
     *
     * @param committee committee name
     */
    public ExactCommitteeAccount(String committee) {
        this.committee = committee;
    }
}
