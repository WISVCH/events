package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.exact.ExactProductMapping;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * ExactProductMappingRepository interface.
 */
public interface ExactProductMappingRepository extends JpaRepository<ExactProductMapping, Integer> {

    /**
     * All mappings, by committee and product title.
     *
     * @return List of ExactProductMapping
     */
    List<ExactProductMapping> findAllByOrderByCommitteeAscProductTitleAsc();
}
