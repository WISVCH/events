package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.product.ProductOverviewRow;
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
 * Implementation of {@link ProductRepositoryCustom}, picked up by Spring Data as a fragment of
 * {@link ProductRepository}.
 */
class ProductRepositoryCustomImpl implements ProductRepositoryCustom {

    /** Sort properties that may be used, mapped to their JPQL path (whitelist: never put client input in JPQL). */
    private static final Map<String, String> SORTABLE = Map.of(
            "title", "p.title", "eventStart", "e.start", "cost", "p.cost", "id", "p.id"
    );

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Page<ProductOverviewRow> findOverview(
            List<String> titlePatterns, EventOverviewPeriod period, LocalDateTime now, Pageable pageable
    ) {
        String where = buildWhere(titlePatterns, period);

        // A child product shares the stock pool of its parent (one level deep, see Product#getTotalSold and
        // Product#getMaxSold). "Root" below is the parent if there is one, else the product itself.
        TypedQuery<ProductOverviewRow> query = entityManager.createQuery(
                "select new ch.wisv.events.core.model.product.ProductOverviewRow("
                        + "p.key, p.title, p.cost, p.reserved, "
                        // sold of the root plus sold of all children of the root
                        + "coalesce(pp.sold, p.sold) + (select coalesce(sum(c.sold), 0L) from Product c "
                        + "where c.parentProduct.id = coalesce(pp.id, p.id)), "
                        // maxSold of the root (null = unlimited, so no coalesce)
                        + "case when pp.id is null then p.maxSold else pp.maxSold end, "
                        + "e.key, e.title, e.start, e.ending) "
                        + "from Product p left join p.parentProduct pp left join p.event e"
                        + where
                        + OverviewSearch.orderBy(pageable.getSort(), SORTABLE, "p.title asc, p.id asc"),
                ProductOverviewRow.class);
        bind(query, titlePatterns, period, now);
        if (pageable.isPaged()) {
            query.setFirstResult((int) pageable.getOffset());
            query.setMaxResults(pageable.getPageSize());
        }
        List<ProductOverviewRow> content = query.getResultList();

        return PageableExecutionUtils.getPage(content, pageable, () -> {
            TypedQuery<Long> count = entityManager.createQuery(
                    "select count(p) from Product p left join p.event e" + where, Long.class);
            bind(count, titlePatterns, period, now);
            return count.getSingleResult();
        });
    }

    private static String buildWhere(List<String> titlePatterns, EventOverviewPeriod period) {
        List<String> conditions = new ArrayList<>();
        if (period == EventOverviewPeriod.UPCOMING) {
            conditions.add("e.ending >= :now");
        } else if (period == EventOverviewPeriod.PAST) {
            conditions.add("e.ending < :now");
        }
        for (int i = 0; i < titlePatterns.size(); i++) {
            conditions.add("lower(p.title) like :pattern" + i + " escape '\\'");
        }
        return conditions.isEmpty() ? "" : " where " + String.join(" and ", conditions);
    }

    private static void bind(
            TypedQuery<?> query, List<String> titlePatterns, EventOverviewPeriod period, LocalDateTime now
    ) {
        if (period != EventOverviewPeriod.ALL) {
            query.setParameter("now", now);
        }
        for (int i = 0; i < titlePatterns.size(); i++) {
            query.setParameter("pattern" + i, titlePatterns.get(i));
        }
    }
}
