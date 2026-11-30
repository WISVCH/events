package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.event.EventOverviewRow;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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
    public Page<EventOverviewRow> findOverview(List<EventOverviewSearchTerm> terms, Pageable pageable) {
        String where = buildWhere(terms);

        TypedQuery<EventOverviewRow> query = entityManager.createQuery(
                "select new ch.wisv.events.core.model.event.EventOverviewRow("
                        + "e.key, e.title, e.start, e.published, e.organizedBy, e.target, "
                        + "coalesce(sum(p.sold), 0L), coalesce(sum(p.reserved), 0L)) "
                        + "from Event e left join e.products p"
                        + where
                        + " group by e.id, e.key, e.title, e.start, e.published, e.organizedBy, e.target"
                        + buildOrderBy(pageable.getSort()),
                EventOverviewRow.class);
        bind(query, terms);
        if (pageable.isPaged()) {
            query.setFirstResult((int) pageable.getOffset());
            query.setMaxResults(pageable.getPageSize());
        }
        List<EventOverviewRow> content = query.getResultList();

        return PageableExecutionUtils.getPage(content, pageable, () -> {
            TypedQuery<Long> count = entityManager.createQuery("select count(e) from Event e" + where, Long.class);
            bind(count, terms);
            return count.getSingleResult();
        });
    }

    private static String buildWhere(List<EventOverviewSearchTerm> terms) {
        StringBuilder where = new StringBuilder();
        for (int i = 0; i < terms.size(); i++) {
            where.append(i == 0 ? " where " : " and ")
                    .append("(lower(e.title) like :pattern").append(i).append(" escape '\\'")
                    .append(" or cast(e.start as String) like :pattern").append(i).append(" escape '\\'")
                    .append(" or e.organizedBy in :groups").append(i)
                    .append(" or e.published in :statuses").append(i)
                    .append(')');
        }
        return where.toString();
    }

    private static void bind(TypedQuery<?> query, List<EventOverviewSearchTerm> terms) {
        for (int i = 0; i < terms.size(); i++) {
            EventOverviewSearchTerm term = terms.get(i);
            query.setParameter("pattern" + i, term.likePattern());
            query.setParameter("groups" + i, term.groups());
            query.setParameter("statuses" + i, term.statuses());
        }
    }

    private static String buildOrderBy(Sort sort) {
        List<String> parts = new ArrayList<>();
        for (Sort.Order order : sort) {
            String path = SORTABLE.get(order.getProperty());
            if (path != null) {
                parts.add(path + (order.isAscending() ? " asc" : " desc"));
            }
        }
        return parts.isEmpty() ? " order by e.start desc, e.id desc" : " order by " + String.join(", ", parts);
    }
}
