package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.product.ProductOverviewRow;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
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
    private static final Map<String, String> SORTABLE = Map.of("title", "p.title", "cost", "p.cost", "id", "p.id");

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Page<ProductOverviewRow> findOverview(List<String> titlePatterns, Pageable pageable) {
        String where = buildWhere(titlePatterns);

        // A child product shares the stock pool of its parent (one level deep, see Product#getTotalSold and
        // Product#getMaxSold). "Root" below is the parent if there is one, else the product itself.
        TypedQuery<ProductOverviewRow> query = entityManager.createQuery(
                "select new ch.wisv.events.core.model.product.ProductOverviewRow("
                        + "p.key, p.title, p.cost, p.reserved, "
                        // sold of the root plus sold of all children of the root
                        + "coalesce(pp.sold, p.sold) + (select coalesce(sum(c.sold), 0L) from Product c "
                        + "where c.parentProduct.id = coalesce(pp.id, p.id)), "
                        // maxSold of the root (null = unlimited, so no coalesce)
                        + "case when pp.id is null then p.maxSold else pp.maxSold end) "
                        + "from Product p left join p.parentProduct pp"
                        + where
                        + OverviewSearch.orderBy(pageable.getSort(), SORTABLE, "p.title asc, p.id asc"),
                ProductOverviewRow.class);
        bind(query, titlePatterns);
        if (pageable.isPaged()) {
            query.setFirstResult((int) pageable.getOffset());
            query.setMaxResults(pageable.getPageSize());
        }
        List<ProductOverviewRow> content = query.getResultList();

        return PageableExecutionUtils.getPage(content, pageable, () -> {
            TypedQuery<Long> count = entityManager.createQuery("select count(p) from Product p" + where, Long.class);
            bind(count, titlePatterns);
            return count.getSingleResult();
        });
    }

    private static String buildWhere(List<String> titlePatterns) {
        StringBuilder where = new StringBuilder();
        for (int i = 0; i < titlePatterns.size(); i++) {
            where.append(i == 0 ? " where " : " and ")
                    .append("lower(p.title) like :pattern").append(i).append(" escape '\\'");
        }
        return where.toString();
    }

    private static void bind(TypedQuery<?> query, List<String> titlePatterns) {
        for (int i = 0; i < titlePatterns.size(); i++) {
            query.setParameter("pattern" + i, titlePatterns.get(i));
        }
    }
}
