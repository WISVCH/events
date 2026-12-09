package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.exact.ExactCommitteeAccount;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * ExactCommitteeAccountRepository interface.
 */
public interface ExactCommitteeAccountRepository extends JpaRepository<ExactCommitteeAccount, String> {
}
