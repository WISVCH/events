package ch.wisv.events.core.repository;

import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.product.Product;
import ch.wisv.events.core.model.ticket.CheckInCount;
import ch.wisv.events.core.model.ticket.CustomerEventAttendance;
import ch.wisv.events.core.model.ticket.ReminderTicket;
import ch.wisv.events.core.model.ticket.Ticket;
import ch.wisv.events.core.model.ticket.TicketHolder;
import java.time.LocalDateTime;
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

    /**
     * For every customer and every event they had a ticket for: whether one of those tickets was scanned. Only events
     * that ended before {@code now}, started at or after {@code since}, and where at least one ticket was scanned at
     * all (events without scanning would make every ticket holder a no-show).
     *
     * @param since earliest event start
     * @param now   current moment
     * @return one row per customer and event
     */
    @Query("select new ch.wisv.events.core.model.ticket.CustomerEventAttendance("
            + "o.id, o.key, o.name, o.email, e.id, e.title, e.start, "
            + "max(case when t.status = ch.wisv.events.core.model.ticket.TicketStatus.SCANNED then 1 else 0 end), "
            + "max(p.cost)) "
            + "from Ticket t join t.owner o join t.product p join p.event e "
            + "where e.ending < :now and e.start >= :since "
            + "and e.id in (select p2.event.id from Ticket t2 join t2.product p2 "
            + "where t2.status = ch.wisv.events.core.model.ticket.TicketStatus.SCANNED) "
            + "group by o.id, o.key, o.name, o.email, e.id, e.title, e.start")
    List<CustomerEventAttendance> findAttendancePerCustomerAndEvent(
            @Param("since") LocalDateTime since, @Param("now") LocalDateTime now);

    /**
     * Every ticket of the event's products with its owner's contact details, without loading Ticket entities.
     *
     * @param event the event
     * @return one row per ticket
     */
    @Query("select new ch.wisv.events.core.model.ticket.TicketHolder(o.id, o.name, o.email, p.title, t.status) "
            + "from Ticket t join t.owner o join t.product p where p.event = :event order by o.name, o.id")
    List<TicketHolder> findTicketHoldersByEvent(@Param("event") Event event);

    /**
     * The valid tickets of PAID orders for the event's products, with their owner's contact details, for the
     * reminder mail. Owners who opted out of reminders are left out. Sorted by owner, so one owner's tickets are
     * adjacent.
     *
     * @param event the event
     * @return one row per ticket
     */
    @Query("select new ch.wisv.events.core.model.ticket.ReminderTicket(o.id, o.key, o.name, o.email, p.title, t.key) "
            + "from Ticket t join t.owner o join t.product p join t.order ord "
            + "where p.event = :event and t.valid = true "
            + "and ord.status = ch.wisv.events.core.model.order.OrderStatus.PAID "
            + "and o.reminderOptOut = false "
            + "order by o.id, p.title, t.id")
    List<ReminderTicket> findReminderTicketsByEvent(@Param("event") Event event);
}
