package ch.wisv.events.core.service.order;

import ch.wisv.events.core.exception.normal.EventsException;
import ch.wisv.events.core.exception.normal.OrderInvalidException;
import ch.wisv.events.core.exception.normal.OrderNotFoundException;
import ch.wisv.events.core.exception.normal.ProductNotFoundException;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderOverviewRow;
import ch.wisv.events.core.model.order.OrderProductDto;
import ch.wisv.events.core.model.order.OrderStatus;
import ch.wisv.events.core.model.product.Product;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * OrderService interface.
 */
public interface OrderService {

    /**
     * Add a Customer to an Order.
     *
     * @param order    of type Order
     * @param customer of type Customer
     * @throws EventsException when Customer can not be added
     */
    void addCustomerToOrder(Order order, Customer customer) throws EventsException;

    /**
     * Method create creates and order.
     *
     * @param order of type Order
     * @throws EventsException when something is wrong with the Order
     */
    void create(Order order) throws EventsException;

    /**
     * Create an Order form a OrderProductDto.
     *
     * @param orderProductDto of type OrderProductDto
     * @return Order order
     * @throws ProductNotFoundException when the a Product in the OrderProductDto is not found
     */
    Order createOrderByOrderProductDto(OrderProductDto orderProductDto) throws ProductNotFoundException;

    /**
     * Update an existing order.
     *
     * @param order of type Order
     * @throws OrderNotFoundException when Order is not found
     * @throws OrderInvalidException  when the updates make the Order invalid
     */
    void update(Order order) throws OrderNotFoundException, OrderInvalidException;

    /**
     * Update the Order status.
     *
     * @param order  of type Order
     * @param status of type OrderStatus
     * @throws EventsException when the status update will put the Order in an invalid state
     */
    void updateOrderStatus(Order order, OrderStatus status) throws EventsException;

    /**
     * Get all order by a Customer.
     *
     * @param customer of type Customer
     * @return List of Order
     */
    List<Order> getReservationByOwner(Customer customer);

    /**
     * Get all order by a Customer.
     *
     * @param owner of type Customer
     * @return List of Order
     */
    List<Order> getAllByOwner(Customer owner);

    /**
     * Get all Orders that were never completed (status ANONYMOUS or ASSIGNED) and were created before a moment.
     *
     * @param createdBefore of type LocalDateTime
     *
     * @return List of Orders
     */
    List<Order> getAllUnfinishedCreatedBefore(LocalDateTime createdBefore);

    /**
     * Get all PENDING Orders (sent to a payment provider, no outcome yet) that were created before a moment.
     *
     * @param createdBefore of type LocalDateTime
     *
     * @return List of Orders
     */
    List<Order> getAllPendingCreatedBefore(LocalDateTime createdBefore);

    /**
     * One page of order summaries for the admin overview, without loading Order entities.
     *
     * @param search   free text, split into words that must all occur in the reference, customer name or e-mail, or a
     *                 product title (case-insensitive); null/blank = all
     * @param statuses only orders with one of these statuses, null or empty for all
     * @param eventKey only orders with a product of this event, null for all
     * @param pageable page and sort (sort on "createdAt" or "amount")
     * @return page of OrderOverviewRow
     */
    Page<OrderOverviewRow> getOverview(String search, List<OrderStatus> statuses, String eventKey, Pageable pageable);

    /**
     * Get the count of all orders.
     *
     * @return number of orders
     */
    long count();

    /**
     * Get a list of all the Reservation Orders.
     *
     * @return List of Orders
     */
    List<Order> getAllReservations();

    /**
     * Get all the paid Order.
     *
     * @return List of Orders
     */
    List<Order> getAllPaid();

    /**
     * Get all Orders by product.
     *
     * @param product of type Product
     * @return List of Orders
     */
    List<Order> getAllByProduct(Product product);

    /**
     * Method getByReference returns Order with the given Reference.
     *
     * @param reference of type String
     * @return Order by reference
     * @throws OrderNotFoundException when Order is not found
     */
    Order getByReference(String reference) throws OrderNotFoundException;

    /**
     * Get Order by ChPaymentsReference.
     *
     * @param chPaymentsReference of type String
     * @return Order
     * @throws OrderNotFoundException when Order is not found
     */
    Order getByChPaymentsReference(String chPaymentsReference) throws OrderNotFoundException;

    /**
     * Check if order contains CH only Product.
     *
     * @param order of type Order
     * @return boolean
     */
    boolean containsChOnlyProduct(Order order);

    /**
     * Check if order contains only reservable products.
     *
     * @param order of type Order
     * @return boolean
     */
    boolean containsOnlyReservable(Order order);

    /**
     * Delete an Order (use with caution!).
     *
     * @param order of type Order
     */
    void delete(Order order);

    Order saveAndFlush(Order order);

}
