package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.event.EventOverviewRow;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;

/**
 * Implementation of {@link EventRepositoryCustom}, picked up by Spring Data as a fragment of {@link EventRepository}.
 */
class EventRepositoryCustomImpl implements EventRepositoryCustom {

    /** Sort properties that may be used, mapped to their JPQL path (whitelist: never put client input in JPQL). */
    private static final Map<String, String> SORTABLE = Map.of("title", "e.title", "start", "e.start", "id", "e.id");

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Page<EventOverviewRow> findOverview(
            List<EventOverviewSearchTerm> terms, EventOverviewPeriod period, LocalDateTime now, Pageable pageable
    ) {
        String where = buildWhere(terms, period);

        TypedQuery<EventOverviewRow> query = entityManager.createQuery(
                "select new ch.wisv.events.core.model.event.EventOverviewRow("
                        + "e.key, e.title, e.start, e.ending, e.published, e.organizedBy, e.target, "
                        + "coalesce(sum(p.sold), 0L), coalesce(sum(p.reserved), 0L)) "
                        + "from Event e left join e.products p"
                        + where
                        + " group by e.id, e.key, e.title, e.start, e.ending, e.published, e.organizedBy, e.target"
                        + OverviewSearch.orderBy(pageable.getSort(), SORTABLE, "e.start desc, e.id desc"),
                EventOverviewRow.class);
        bind(query, terms, period, now);
        if (pageable.isPaged()) {
            query.setFirstResult((int) pageable.getOffset());
            query.setMaxResults(pageable.getPageSize());
        }
        List<EventOverviewRow> content = query.getResultList();

        return PageableExecutionUtils.getPage(content, pageable, () -> {
            TypedQuery<Long> count = entityManager.createQuery("select count(e) from Event e" + where, Long.class);
            bind(count, terms, period, now);
            return count.getSingleResult();
        });
    }

    private static String buildWhere(List<EventOverviewSearchTerm> terms, EventOverviewPeriod period) {
        List<String> conditions = new ArrayList<>();
        if (period == EventOverviewPeriod.UPCOMING) {
            conditions.add("e.ending >= :now");
        } else if (period == EventOverviewPeriod.PAST) {
            conditions.add("e.ending < :now");
        }
        for (int i = 0; i < terms.size(); i++) {
            conditions.add("(lower(e.title) like :pattern" + i + " escape '\\'"
                    + " or cast(e.start as String) like :pattern" + i + " escape '\\'"
                    + " or e.organizedBy in :groups" + i
                    + " or e.published in :statuses" + i
                    + ")");
        }
        return conditions.isEmpty() ? "" : " where " + String.join(" and ", conditions);
    }

    private static void bind(
            TypedQuery<?> query, List<EventOverviewSearchTerm> terms, EventOverviewPeriod period, LocalDateTime now
    ) {
        if (period != EventOverviewPeriod.ALL) {
            query.setParameter("now", now);
        }
        for (int i = 0; i < terms.size(); i++) {
            EventOverviewSearchTerm term = terms.get(i);
            query.setParameter("pattern" + i, term.likePattern());
            query.setParameter("groups" + i, term.groups());
            query.setParameter("statuses" + i, term.statuses());
        }
    }
}
