package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.exact.ExactMembershipType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * ExactMembershipTypeRepository interface.
 */
public interface ExactMembershipTypeRepository extends JpaRepository<ExactMembershipType, String> {

    /**
     * All membership types, by label.
     *
     * @return List of ExactMembershipType
     */
    List<ExactMembershipType> findAllByOrderByLabelAsc();
}
