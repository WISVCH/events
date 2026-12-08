package ch.wisv.events.core.service.committee;

import ch.wisv.events.core.model.committee.Committee;
import ch.wisv.events.core.repository.CommitteeRepository;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Fills an empty committee table with the default committees. Production gets them from the migration that created
 * the table; this covers databases that Hibernate creates (development and tests).
 */
@Component
@Slf4j
public class CommitteeSeeder {

    /** CommitteeRepository. */
    private final CommitteeRepository committeeRepository;

    /**
     * CommitteeSeeder constructor.
     *
     * @param committeeRepository of type CommitteeRepository
     */
    public CommitteeSeeder(CommitteeRepository committeeRepository) {
        this.committeeRepository = committeeRepository;
    }

    /**
     * Add the default committees if there are none.
     */
    @EventListener(ApplicationStartedEvent.class)
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public void seed() {
        if (committeeRepository.count() > 0) {
            return;
        }
        List<Committee> defaults = Committee.DEFAULTS.stream()
                .map(pair -> new Committee(pair.get(0), pair.get(1)))
                .toList();
        committeeRepository.saveAll(defaults);
        log.info("Added " + defaults.size() + " default committees");
    }
}
