package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.product.Product;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * ProductRepository class.
 */
public interface ProductRepository extends JpaRepository<Product, Integer>, ProductRepositoryCustom {

    /**
     * Find a Product by id.
     *
     * @param id id of a Product
     *
     * @return Product
     */
    Optional<Product> findById(Integer id);

    /**
     * Find a Product by key.
     *
     * @param key key of a Product
     *
     * @return Product
     */
    Optional<Product> findByKey(String key);

    /**
     * Find Products by after selling date and before.
     *
     * @param sellStart of type LocalDateTime
     */
    Collection<Product> findAllBySellStartBefore(LocalDateTime sellStart);

    /**
     * Atomically add delta to the sold counter of a Product in the database.
     *
     * @param id    id of the Product
     * @param delta amount to add (negative to subtract)
     *
     * @return number of updated rows
     */
    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("update Product p set p.sold = p.sold + :delta where p.id = :id")
    int increaseSold(@Param("id") Integer id, @Param("delta") int delta);

    /**
     * Atomically add delta to the reserved counter of a Product in the database.
     *
     * @param id    id of the Product
     * @param delta amount to add (negative to subtract)
     *
     * @return number of updated rows
     */
    @Transactional
    @Modifying(flushAutomatically = true)
    @Query("update Product p set p.reserved = p.reserved + :delta where p.id = :id")
    int increaseReserved(@Param("id") Integer id, @Param("delta") int delta);

}
