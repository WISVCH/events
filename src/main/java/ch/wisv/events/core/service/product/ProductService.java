package ch.wisv.events.core.service.product;

import ch.wisv.events.api.request.ProductDto;
import ch.wisv.events.core.exception.normal.ProductInvalidException;
import ch.wisv.events.core.exception.normal.ProductNotFoundException;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.product.Product;
import ch.wisv.events.core.model.product.ProductOverviewRow;
import ch.wisv.events.core.repository.EventOverviewPeriod;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * ProductService interface.
 */
public interface ProductService {

    /**
     * Get all products.
     *
     * @return List of Products
     */
    List<Product> getAllProducts();

    /**
     * One page of product summaries for the admin overview, without loading Product entities.
     *
     * @param search   free text, split into words that must all occur in the title (case-insensitive); null/blank = all
     * @param period   only products of upcoming or past events (relative to {@code now}), or all products
     * @param now      the moment that separates upcoming from past events
     * @param pageable page and sort (sort on "title", "eventStart" or "cost")
     * @return page of ProductOverviewRow
     */
    Page<ProductOverviewRow> getOverview(String search, EventOverviewPeriod period, LocalDateTime now, Pageable pageable);

    /**
     * Get the count of all products.
     *
     * @return number of products
     */
    long count();

    /**
     * Get all available products.
     *
     * @return Collection of Products
     */
    List<Product> getAvailableProducts();

    /**
     * Get possible parent products.
     *
     * @return Collection of Products
     */
    List<Product> getPossibleParentProductsByProduct(Product product);

    /**
     * Get the parent, children, and sibling products, including the original product
     *
     * @return Collection of Products
     */
    List<Product> getRelatedProducts(Product product);

    /**
     * Get Product by Key.
     *
     * @param key key of a Product
     *
     * @return Product
     *
     * @throws ProductNotFoundException when Product is not found
     */
    Product getByKey(String key) throws ProductNotFoundException;

    /**
     * Add a new Product using a Product.
     *
     * @param product of type Product
     *
     * @return Product
     *
     * @throws ProductInvalidException when Product is invalid
     */
    Product create(Product product) throws ProductInvalidException;

    /**
     * Create a new Product from a ProductDTO.
     *
     * @param productDto of type ProductDto
     *
     * @return Product
     *
     * @throws ProductInvalidException when Product is invalid
     */
    Product create(ProductDto productDto) throws ProductInvalidException;

    /**
     * Update Product using a Product.
     *
     * @param product Product containing the new product information
     *
     * @return the persisted Product with the updates applied
     *
     * @throws ProductNotFoundException when Product is not found
     * @throws ProductInvalidException  when Product is invalid
     */
    Product update(Product product) throws ProductNotFoundException, ProductInvalidException;

    /**
     * Set the event that owns a Product.
     *
     * @param product Product to associate
     * @param event   Event that owns the product, or null to remove the association
     *
     * @throws ProductNotFoundException when Product is not found
     */
    void setEvent(Product product, Event event) throws ProductNotFoundException;

    /**
     * Remove a Product.
     *
     * @param product Product to be deleted.
     */
    void delete(Product product);

    /**
     * Change Product sold count.
     *
     * @param order            of type Order
     * @param reservationCount of type boolean
     * @param decrease         of type boolean
     */
    void increaseProductCount(Order order, boolean reservationCount, boolean decrease);

}
