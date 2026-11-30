package ch.wisv.events.core.service.customer;

import ch.wisv.events.core.exception.normal.CustomerInvalidException;
import ch.wisv.events.core.exception.normal.CustomerNotFoundException;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.customer.CustomerOverviewRow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.time.LocalDateTime;
import java.util.List;

/**
 * CustomerService interface.
 */
public interface CustomerService {

    /**
     * Get all customers.
     *
     * @return list of all customers
     */
    List<Customer> getAllCustomers();

    /**
     * One page of customer summaries for the admin overview, without loading Customer entities.
     *
     * @param search   free text, split into words that must all occur in the name, e-mail or sub (case-insensitive);
     *                 null/blank = all
     * @param pageable page and sort (sort on "name" or "email")
     * @return page of CustomerOverviewRow
     */
    Page<CustomerOverviewRow> getOverview(String search, Pageable pageable);

    /**
     * Get count of customers.
     *
     * @return customer count
     */
    long count();

    /**
     * Method getAllCustomerCreatedAfter ...
     *
     * @param after of type LocalDateTime
     *
     * @return List
     */
    List<Customer> getAllCustomerCreatedAfter(LocalDateTime after);

    /**
     * Method getAllCustomerCreatedAfter ...
     *
     * @param after of type LocalDateTime
     *
     * @return long
     */
    long countAllCustomerCreatedAfter(LocalDateTime after);

    /**
     * Get a customer by key.
     *
     * @param key key
     *
     * @return Customer
     *
     * @throws CustomerNotFoundException when Customer is not found
     */
    Customer getByKey(String key) throws CustomerNotFoundException;

    /**
     * Get a Customer by its sub.
     *
     * @param sub of type String
     *
     * @return Customer
     *
     * @throws CustomerNotFoundException when Customer is not found
     */
    Customer getBySub(String sub) throws CustomerNotFoundException;

    /**
     * Get a customer by Email.
     *
     * @param email of type String
     *
     * @return Customer
     *
     * @throws CustomerNotFoundException when Customer is not found
     */
    Customer getByEmail(String email) throws CustomerNotFoundException;

    /**
     * Get a customer by rfidToken.
     *
     * @param query of type String
     *
     * @return Customer
     *
     * @throws CustomerNotFoundException when Customer is not found
     */
    Customer getByRfidToken(String query) throws CustomerNotFoundException;

    /**
     * Add a new customer.
     *
     * @param customer customer model
     *
     * @throws CustomerInvalidException when Customer is invalid
     */
    void create(Customer customer) throws CustomerInvalidException;

    /**
     * Add a new customer by OidcUser.
     *
     * @param userInfo of type OidcUser
     *
     * @throws CustomerInvalidException when Customer is invalid
     *
     * @return customer
     */
    Customer createByOidcUser(OidcUser userInfo) throws CustomerInvalidException;

    /**
     * Update a existing customer.
     *
     * @param customer customer model
     *
     * @throws CustomerInvalidException  when Customer is invalid
     * @throws CustomerNotFoundException when Customer is not found
     */
    void update(Customer customer) throws CustomerInvalidException, CustomerNotFoundException;

    /**
     * Delete a customer.
     *
     * @param customer customer model
     */
    void delete(Customer customer);
}
