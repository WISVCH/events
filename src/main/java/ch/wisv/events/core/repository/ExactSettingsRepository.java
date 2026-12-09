package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.exact.ExactSettings;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * ExactSettingsRepository interface.
 */
public interface ExactSettingsRepository extends JpaRepository<ExactSettings, Integer> {
}
