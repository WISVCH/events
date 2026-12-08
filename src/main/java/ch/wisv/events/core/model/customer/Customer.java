package ch.wisv.events.core.model.customer;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

/**
 * Customer object.
 */
@Entity
@Data
public class Customer {

    /**
     * Field id of the customer.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "customer_seq")
    @Setter(AccessLevel.NONE)
    private Integer id;

    /**
     * Field key UUID of the customer.
     */
    @Column(unique = true)
    private String key;

    /**
     * Field sub is the OIDC auth unique ID.
     */
    @Column(unique = true)
    private String sub;

    /**
     * Field name of the customer.
     */
    @Getter
    private String name;

    /**
     * Field email of the customer.
     */
    @Column(unique = true)
    private String email;

    /**
     * Field rfidToken of the customer.
     */
    private String rfidToken;

    /**
     * Field verifiedChMember of the customers.
     */
    private boolean verifiedChMember;

    /**
     * Field ldapGroups.
     */
    @ElementCollection
    private List<String> ldapGroups;

    /**
     * Field createdAt when the Customer has been created.
     */
    private LocalDateTime createdAt;

    /**
     * Field reminderOptOut, true if the customer does not want reminder mails before events.
     */
    @Column(nullable = false)
    @ColumnDefault("false")
    private boolean reminderOptOut;

    /**
     * Constructor Customer creates a new Customer instance.
     */
    public Customer() {
        this.key = UUID.randomUUID().toString();
        this.createdAt = LocalDateTime.now();
        this.ldapGroups = new ArrayList<>();
        this.verifiedChMember = false;
    }

    /**
     * Constructor Customer creates a new Customer instance.
     *
     * @param sub        of type String
     * @param name       of type String
     * @param email      of type String
     * @param rfidToken  of type String
     */
    public Customer(String sub, String name, String email, String rfidToken) {
        this();
        this.sub = sub;
        this.name = name;
        this.email = email;
        this.rfidToken = rfidToken;
    }
}
