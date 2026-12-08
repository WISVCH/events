package ch.wisv.events.core.model.exact;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A kind of membership and the accounts its sales are booked to.
 *
 * <p>A membership sale is split: the current-year fee per member is income for this year, the rest goes to a reserve
 * that is released in the following years. A type without reserve account (exchange students, who only pay the
 * fee) is booked as one line. The type of a membership product is found by looking for the label in its title.
 */
@Entity
@Table(name = "exact_membership_type")
@Getter
@Setter
@NoArgsConstructor
public class ExactMembershipType {

    /** Text to look for in the product title, such as "1st year" or "Master". */
    @Id
    @Column(name = "label", nullable = false, updatable = false)
    private String label;

    /** GL account for the current-year part. */
    @Column(name = "current_year_account")
    private Integer currentYearAccount;

    /** GL account for the reserve part; null books the whole payment to the current-year account. */
    @Column(name = "reserve_account")
    private Integer reserveAccount;

    /**
     * ExactMembershipType constructor.
     *
     * @param label text to look for in the product title
     */
    public ExactMembershipType(String label) {
        this.label = label;
    }
}
