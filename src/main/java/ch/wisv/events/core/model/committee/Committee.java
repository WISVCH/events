package ch.wisv.events.core.model.committee;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.List;
import java.util.Objects;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A committee (or board role) that can organize events, own webhooks and sell tickets for its own events.
 *
 * <p>The name is the committee's group name as the CH login sends it in the groups claim, in upper case (for example
 * "BEHEER" for the group "beheer"). Events, webhooks and customer memberships refer to a committee by this name, so
 * it cannot change once the committee exists; the display name can.
 */
@Entity
@Table(name = "committee")
@Getter
@Setter
@NoArgsConstructor
public class Committee {

    /** Committee that organizes an event unless another one is chosen. */
    public static final String DEFAULT_ORGANIZER = "BESTUUR";

    /** Committee whose webhooks receive changes to every event, not only their own. */
    public static final String ALL_EVENTS_WEBHOOK_GROUP = "BEHEER";

    /** Committees that exist when the table is still empty (development and test databases), as name and display name. */
    public static final List<List<String>> DEFAULTS = List.of(
            List.of("AKCIE", "AkCie"), List.of("ANNUCIE", "AnnuCie"), List.of("BT", "Business Tour"),
            List.of("BEHEER", "Beheer"), List.of("CHIPCIE", "CHipCie"), List.of("CHOCO", "CHoCo"),
            List.of("COMMA", "ComMA"), List.of("DIES", "Dies"), List.of("DIENST2", "Dienst2"),
            List.of("FACIE", "FaCie"), List.of("FILMCREW", "Filmcrew"), List.of("FLITCIE", "FlitCie"),
            List.of("GALACIE", "GalaCie"), List.of("ICOM", "iCom"), List.of("LANCIE", "LANcie"),
            List.of("LUCIE", "LuCie"), List.of("MACHAZINE", "MaCHazine"), List.of("MAPHYA", "MaPhyA"),
            List.of("MATCH", "MatCH"), List.of("MEISCIE", "MeisCie"), List.of("REISCOMMISSIE", "Reiscommissie"),
            List.of("SJAARCIE", "SjaarCie"), List.of("SYMPOSIUM", "Symposiumcommissie"),
            List.of("VERDIEPCIE", "VerdiepCie"), List.of("W3CIE", "W3Cie"), List.of("WHISCO", "WhisCo"),
            List.of("WIFI", "WiFi"), List.of("BESTUUR", "Bestuur"), List.of("VOORZITTER", "Voorzitter"),
            List.of("SECRETARIS", "Secretaris"), List.of("PENNINGMEESTER", "Penningmeester"), List.of("COW", "COW"),
            List.of("COI", "COI"), List.of("CPR", "CPR"), List.of("CC", "CC"), List.of("HACKDELFT", "HackDelft"),
            List.of("CHESSCO", "CHessCo"), List.of("COH", "CoH"), List.of("EIWEIW", "EIWEIW"),
            List.of("PUZZLEPIECIE", "PuzzlePieCie")
    );

    /** Group name in upper case; also the value stored on events, webhooks and customers. */
    @Id
    @Column(name = "name", nullable = false, updatable = false)
    private String name;

    /** Name shown in the admin panel and exports. */
    @Column(name = "display_name", nullable = false)
    private String displayName;

    /** Inactive committees are no longer offered for new events and webhooks, but existing ones keep them. */
    @Column(name = "active", nullable = false)
    private boolean active = true;

    /**
     * Committee constructor.
     *
     * @param name        group name, upper case
     * @param displayName name shown in the admin panel
     */
    public Committee(String name, String displayName) {
        this.name = name;
        this.displayName = displayName;
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof Committee other && Objects.equals(name, other.name));
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(name);
    }
}
