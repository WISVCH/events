package ch.wisv.events.core.service.customer;

import ch.wisv.events.core.exception.normal.CustomerInvalidException;
import ch.wisv.events.core.exception.normal.CustomerNotFoundException;
import ch.wisv.events.core.exception.runtime.CustomerAlreadyPlacedOrdersException;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.model.customer.CustomerOverviewRow;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.repository.CustomerRepository;
import ch.wisv.events.core.repository.OrderRepository;
import ch.wisv.events.core.repository.OverviewSearch;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

/**
 * CustomerService implementation.
 */
@Service
public class CustomerServiceImpl implements CustomerService {

    /**
     * Field customerRepository.
     */
    private final CustomerRepository customerRepository;

    /**
     * Field orderRepository.
     */
    private final OrderRepository orderRepository;

    /**
     * Constructor CustomerServiceImpl creates a new CustomerServiceImpl instance.
     *
     * @param customerRepository of type CustomerRepository
     * @param orderRepository    of type OrderRepository
     */
    @Autowired
    public CustomerServiceImpl(CustomerRepository customerRepository, OrderRepository orderRepository) {
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
    }

    /**
     * Get all customers.
     *
     * @return list of all customers
     */
    @Override
    public List<Customer> getAllCustomers() {
        return customerRepository.findAll();
    }

    @Override
    public Page<CustomerOverviewRow> getOverview(String search, Pageable pageable) {
        return customerRepository.findOverview(OverviewSearch.containsPatterns(search), pageable);
    }

    /**
     * Get count of customers.
     *
     * @return customer count
     */
    @Override
    public long count() {
        return customerRepository.count();
    }

    /**
     * Method getAllCustomerCreatedAfter ...
     *
     * @param after of type LocalDateTime
     *
     * @return List
     */
    @Override
    public List<Customer> getAllCustomerCreatedAfter(LocalDateTime after) {
        return customerRepository.findAllByCreatedAtAfter(after);
    }

    /**
     * Method getAllCustomerCreatedAfter ...
     *
     * @param after of type LocalDateTime
     *
     * @return long
     */
    @Override
    public long countAllCustomerCreatedAfter(LocalDateTime after) {
        return customerRepository.countAllByCreatedAtAfter(after);
    }


    /**
     * Get a customer by key.
     *
     * @param key key
     *
     * @return Customer
     */
    @Override
    public Customer getByKey(String key) throws CustomerNotFoundException {
        Optional<Customer> customer = customerRepository.findByKey(key);

        return customer.orElseThrow(() -> new CustomerNotFoundException("key " + key));
    }

    /**
     * Get a Customer by its sub.
     *
     * @param sub of type String
     *
     * @return Customer
     */
    @Override
    public Customer getBySub(String sub) throws CustomerNotFoundException {
        Optional<Customer> customer = customerRepository.findBySub(sub);

        return customer.orElseThrow(() -> new CustomerNotFoundException("sub " + sub));
    }

    /**
     * Get a customer by CH username.
     *
     * @param email of type String
     *
     * @return Customer
     */
    @Override
    public Customer getByEmail(String email) throws CustomerNotFoundException {
        Optional<Customer> customer = customerRepository.findByEmailIgnoreCase(email);

        return customer.orElseThrow(() -> new CustomerNotFoundException("email " + email));
    }

    /**
     * Get a customer by rfidToken.
     *
     * @param token of type String
     *
     * @return Customer
     */
    @Override
    public Customer getByRfidToken(String token) throws CustomerNotFoundException {
        Optional<Customer> customer = customerRepository.findByRfidToken(token);

        return customer.orElseThrow(() -> new CustomerNotFoundException("rfid token " + token));
    }

    /**
     * Add a new customer.
     *
     * @param customer customer model
     */
    @Override
    public void create(Customer customer) throws CustomerInvalidException {
        this.assertIsValidCustomer(customer);
        customer.setEmail(customer.getEmail().toLowerCase());

        customerRepository.saveAndFlush(customer);
    }

    /**
     * Add a new customer by OidcUser.
     *
     * @param userInfo of type OidcUser
     */
    @Override
    public Customer createByOidcUser(OidcUser userInfo) throws CustomerInvalidException {
        Customer customer = new Customer(userInfo.getSubject(), userInfo.getGivenName(), userInfo.getEmail(), "");
        this.create(customer);

        return customer;
    }

    /**
     * Update a existing customer.
     *
     * @param customer customer model
     */
    @Override
    public void update(Customer customer) throws CustomerInvalidException, CustomerNotFoundException {
        this.assertIsValidCustomer(customer);
        
        Customer model = this.getByKey(customer.getKey());
        
        model.setName(customer.getName());
        model.setEmail(customer.getEmail());
        model.setRfidToken(customer.getRfidToken());
        model.setLdapGroups(customer.getLdapGroups());
        model.setVerifiedChMember(customer.isVerifiedChMember());

        customerRepository.save(model);
    }

    /**
     * Delete a customer.
     *
     * @param customer customer model
     */
    @Override
    public void delete(Customer customer) {
        List<Order> orders = orderRepository.findAllByOwnerOrderByCreatedAtDesc(customer);
        if (orders.size() > 0) {
            throw new CustomerAlreadyPlacedOrdersException();
        }

        customerRepository.delete(customer);
    }

    /**
     * Will check all the required fields if they are valid.
     *
     * @param customer of type Customer
     *
     * @throws CustomerInvalidException when one of the required fields is not valid
     */
    private void assertIsValidCustomer(Customer customer) throws CustomerInvalidException {
        if (customer == null) {
            throw new CustomerInvalidException("Customer can not be null!");
        }

        if (customer.getName() == null || customer.getName().equals("")) {
            throw new CustomerInvalidException("Name is empty, but a required field, so please fill in this field!");
        }

        if (customer.getEmail() == null || customer.getEmail().equals("")) {
            throw new CustomerInvalidException("Email is empty, but a required field, so please fill in this field!");
        }

        if (customer.getCreatedAt() == null) {
            throw new CustomerInvalidException("Customer should contain a created at timestamp.");
        }

        if (customer.getRfidToken() != null && !customer.getRfidToken().equals("") && this.isNotUniqueRfidToken(customer)) {
            throw new CustomerInvalidException("RFID token is already used!");
        }

        if (this.isNotUniqueEmail(customer)) {
            throw new CustomerInvalidException("Email address is already used!");
        }
    }

    /**
     * Method check if given email is not used by another Customer.
     *
     * @param customer of type Customer
     *
     * @return boolean
     */
    private boolean isNotUniqueEmail(Customer customer) {
        Optional<Customer> optional = customerRepository.findByEmailIgnoreCase(customer.getEmail());

        if (optional.isPresent()) {
            Customer temp = optional.get();

            return !(customer.getKey().equals(temp.getKey()));
        } else {
            return false;
        }
    }

    /**
     * Method check if given rfidToken is not used by another Customer.
     *
     * @param customer of type Customer
     *
     * @return boolean
     */
    private boolean isNotUniqueRfidToken(Customer customer) {
        Optional<Customer> optional = customerRepository.findByRfidToken(customer.getRfidToken());

        if (optional.isPresent()) {
            Customer temp = optional.get();

            return !(customer.getKey().equals(temp.getKey()));
        } else {
            return false;
        }
    }
}
