package ch.wisv.events.core.service.order;

import ch.wisv.events.core.exception.normal.OrderExceedCustomerLimitException;
import ch.wisv.events.core.exception.normal.OrderExceedEventLimitException;
import ch.wisv.events.core.exception.normal.OrderExceedProductLimitException;
import ch.wisv.events.core.exception.normal.OrderInvalidException;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.order.Order;

/**
 * OrderValidationService interface.
 */
public interface OrderValidationService {

    /**
     * Assert if an Order is valid.
     *
     * @param order of type Order when the Order is invalid
     *
     * @throws OrderInvalidException            when Order is invalid
     * @throws OrderExceedEventLimitException   when Event limit will be exceeded
     * @throws OrderExceedProductLimitException when Product limit will be exceeded
     */
    void assertOrderIsValid(Order order) throws OrderInvalidException, OrderExceedEventLimitException, OrderExceedProductLimitException;

    /**
     * Assert that every product in an Order may be bought in the webshop: it belongs to an event that is published or
     * link only. Point-of-sale orders do not use this check, as sales can also sell products of unpublished events
     * and products without an event.
     *
     * @param order of type Order
     *
     * @throws OrderInvalidException when a product may not be bought in the webshop
     */
    void assertOrderIsOpenToBuyers(Order order) throws OrderInvalidException;

    /**
     * Assert if an Order is valid of a given Customer.
     *
     * @param order    of type Order
     * @param customer of type Customer
     *
     * @throws OrderExceedCustomerLimitException when Customer limit will be exceeded
     */
    void assertOrderIsValidForCustomer(Order order, Customer customer) throws OrderExceedCustomerLimitException;

    /**
     * Assert if an Order is valid to go to the payment process.
     *
     * @param order of type Order
     *
     * @throws OrderInvalidException when order is invalid.
     */
    void assertOrderIsValidForPayment(Order order) throws OrderInvalidException;
}
