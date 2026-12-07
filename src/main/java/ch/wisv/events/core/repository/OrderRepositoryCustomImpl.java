package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.order.OrderOverviewRow;
import ch.wisv.events.core.model.order.OrderStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;

/**
 * Implementation of {@link OrderRepositoryCustom}, picked up by Spring Data as a fragment of {@link OrderRepository}.
 */
class OrderRepositoryCustomImpl implements OrderRepositoryCustom {

    /** Sort properties that may be used, mapped to their JPQL path (whitelist: never put client input in JPQL). */
    private static final Map<String, String> SORTABLE = Map.of("createdAt", "o.createdAt", "amount", "o.amount", "id", "o.id");

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Page<OrderOverviewRow> findOverview(List<String> patterns, List<OrderStatus> statuses, String eventKey, Pageable pageable) {
        String where = buildWhere(patterns, statuses, eventKey);

        TypedQuery<Object[]> query = entityManager.createQuery(
                "select o.id, o.publicReference, o.createdAt, c.key, c.name, o.amount, o.status "
                        + "from Order o left join o.owner c"
                        + where
                        + OverviewSearch.orderBy(pageable.getSort(), SORTABLE, "o.createdAt desc, o.id desc"),
                Object[].class);
        bind(query, patterns, statuses, eventKey);
        if (pageable.isPaged()) {
            query.setFirstResult((int) pageable.getOffset());
            query.setMaxResults(pageable.getPageSize());
        }
        List<Object[]> rows = query.getResultList();
        Map<Integer, String> products = productsByOrder(rows.stream().map(row -> (Integer) row[0]).toList());

        List<OrderOverviewRow> content = new ArrayList<>();
        for (Object[] row : rows) {
            content.add(new OrderOverviewRow((String) row[1], (LocalDateTime) row[2], (String) row[3], (String) row[4],
                    (Double) row[5], (OrderStatus) row[6], products.getOrDefault((Integer) row[0], "")));
        }

        return PageableExecutionUtils.getPage(content, pageable, () -> {
            TypedQuery<Long> count = entityManager.createQuery(
                    "select count(o) from Order o left join o.owner c" + where, Long.class);
            bind(count, patterns, statuses, eventKey);
            return count.getSingleResult();
        });
    }

    /** The order lines of the given orders as "Title (2x), Other (1x)", in one query. */
    private Map<Integer, String> productsByOrder(List<Integer> orderIds) {
        Map<Integer, List<String>> lines = new LinkedHashMap<>();
        if (!orderIds.isEmpty()) {
            entityManager.createQuery(
                            "select o.id, p.title, op.amount from Order o join o.orderProducts op join op.product p "
                                    + "where o.id in :ids order by op.id", Object[].class)
                    .setParameter("ids", orderIds)
                    .getResultList()
                    .forEach(row -> lines.computeIfAbsent((Integer) row[0], id -> new ArrayList<>())
                            .add(row[1] + " (" + row[2] + "x)"));
        }
        Map<Integer, String> products = new LinkedHashMap<>();
        lines.forEach((id, titles) -> products.put(id, String.join(", ", titles)));
        return products;
    }

    private static String buildWhere(List<String> patterns, List<OrderStatus> statuses, String eventKey) {
        List<String> conditions = new ArrayList<>();
        for (int i = 0; i < patterns.size(); i++) {
            String p = ":pattern" + i;
            conditions.add("(lower(o.publicReference) like " + p + " escape '\\'"
                    + " or lower(c.name) like " + p + " escape '\\'"
                    + " or lower(c.email) like " + p + " escape '\\'"
                    // Uncorrelated subqueries: Postgres computes them once instead of once per order.
                    + " or o.id in (select so.id from Order so join so.orderProducts sop"
                    + " where lower(sop.product.title) like " + p + " escape '\\'))");
        }
        if (statuses != null && !statuses.isEmpty()) {
            conditions.add("o.status in :statuses");
        }
        if (eventKey != null) {
            conditions.add("o.id in (select eo.id from Order eo join eo.orderProducts eop"
                    + " where eop.product.event.key = :eventKey)");
        }
        return conditions.isEmpty() ? "" : " where " + String.join(" and ", conditions);
    }

    private static void bind(TypedQuery<?> query, List<String> patterns, List<OrderStatus> statuses, String eventKey) {
        for (int i = 0; i < patterns.size(); i++) {
            query.setParameter("pattern" + i, patterns.get(i));
        }
        if (statuses != null && !statuses.isEmpty()) {
            query.setParameter("statuses", statuses);
        }
        if (eventKey != null) {
            query.setParameter("eventKey", eventKey);
        }
    }
}
