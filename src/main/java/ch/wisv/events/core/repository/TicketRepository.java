package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.product.Product;
import ch.wisv.events.core.model.ticket.CheckInCount;
import ch.wisv.events.core.model.ticket.Ticket;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * TicketRepository interface.
 */
public interface TicketRepository extends JpaRepository<Ticket, Integer> {

    /**
     * Find all Ticket by Product and Customer.
     *
     * @param product of type Product
     * @param owner   of type Customer
     *
     * @return List
     */
    List<Ticket> findAllByProductAndOwner(Product product, Customer owner);

    /**
     * Find all Ticket by Products and Customer.
     *
     * @param products of type List<Product></Product>
     * @param owner   of type Customer
     *
     * @return List
     */
    List<Ticket> findAllByProductInAndOwner(List<Product> products, Customer owner);

    /**
     * Find all Ticket by Product.
     *
     * @param product of type Product
     *
     * @return List
     */
    @EntityGraph(attributePaths = {"order.owner", "order.orderProducts"})
    List<Ticket> findAllByProduct(Product product);

    /**
     * Find all Ticket by Customer.
     *
     * @param owner of type Customer
     *
     * @return List
     */
    List<Ticket> findAllByOwnerOrderByIdDesc(Customer owner);

    /**
     * Find all Ticket by Order.
     *
     * @param order of type Order
     *
     * @return List
     */
    List<Ticket> findAllByOrder(Order order);

    /**
     * Check if there exists a Ticket with a Product and a Unique code.
     *
     * @param product    of type Product
     * @param uniqueCode of type String
     *
     * @return boolean
     */
    boolean existsByProductAndUniqueCode(Product product, String uniqueCode);

    /**
     * Find a Ticket by Product and UniqueCode.
     *
     * @param product    of type Product
     * @param uniqueCode of type String
     *
     * @return Optional
     */
    Optional<Ticket> findByProductAndUniqueCode(Product product, String uniqueCode);

    /**
     * Find tickets of the given products whose holder's name matches a pattern, for checking people in by name.
     *
     * @param products    products of the event
     * @param namePattern lower-case LIKE pattern with '\' as escape character
     * @param pageable    maximum number of results
     *
     * @return List of Ticket, by holder name
     */
    @Query("select t from Ticket t join fetch t.owner c join fetch t.product p "
            + "where p in :products and lower(c.name) like :namePattern escape '\\' order by c.name, t.id")
    List<Ticket> findByProductInAndOwnerNameLike(@Param("products") List<Product> products,
                                                @Param("namePattern") String namePattern, Pageable pageable);

    /**
     * Find Ticket by key.
     *
     * @param key of type String
     *
     * @return Optional
     */
    Optional<Ticket> findByKey(String key);

    /**
     * Count the tickets of the given products and how many of them are scanned, in a single pass over the tickets.
     *
     * @param products products of an event, not empty
     *
     * @return CheckInCount
     */
    @Query("select new ch.wisv.events.core.model.ticket.CheckInCount("
            + "coalesce(sum(case when t.status = ch.wisv.events.core.model.ticket.TicketStatus.SCANNED then 1 else 0 end), 0), "
            + "count(t)) from Ticket t where t.product in :products")
    CheckInCount countCheckIns(@Param("products") List<Product> products);
}
