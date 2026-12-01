package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.customer.CustomerOverviewRow;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;

/**
 * Implementation of {@link CustomerRepositoryCustom}, picked up by Spring Data as a fragment of
 * {@link CustomerRepository}.
 */
class CustomerRepositoryCustomImpl implements CustomerRepositoryCustom {

    /** Sort properties that may be used, mapped to their JPQL path (whitelist: never put client input in JPQL). */
    private static final Map<String, String> SORTABLE = Map.of("name", "c.name", "email", "c.email", "id", "c.id");

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Page<CustomerOverviewRow> findOverview(List<String> patterns, Pageable pageable) {
        String where = buildWhere(patterns);

        TypedQuery<CustomerOverviewRow> query = entityManager.createQuery(
                "select new ch.wisv.events.core.model.customer.CustomerOverviewRow("
                        + "c.key, c.name, c.email, c.sub, c.verifiedChMember) "
                        + "from Customer c"
                        + where
                        + OverviewSearch.orderBy(pageable.getSort(), SORTABLE, "c.name asc, c.id asc"),
                CustomerOverviewRow.class);
        bind(query, patterns);
        if (pageable.isPaged()) {
            query.setFirstResult((int) pageable.getOffset());
            query.setMaxResults(pageable.getPageSize());
        }
        List<CustomerOverviewRow> content = query.getResultList();

        return PageableExecutionUtils.getPage(content, pageable, () -> {
            TypedQuery<Long> count = entityManager.createQuery("select count(c) from Customer c" + where, Long.class);
            bind(count, patterns);
            return count.getSingleResult();
        });
    }

    private static String buildWhere(List<String> patterns) {
        StringBuilder where = new StringBuilder();
        for (int i = 0; i < patterns.size(); i++) {
            where.append(i == 0 ? " where " : " and ")
                    .append("(lower(c.name) like :pattern").append(i).append(" escape '\\'")
                    .append(" or lower(c.email) like :pattern").append(i).append(" escape '\\'")
                    .append(" or lower(c.sub) like :pattern").append(i).append(" escape '\\'")
                    .append(')');
        }
        return where.toString();
    }

    private static void bind(TypedQuery<?> query, List<String> patterns) {
        for (int i = 0; i < patterns.size(); i++) {
            query.setParameter("pattern" + i, patterns.get(i));
        }
    }
}
