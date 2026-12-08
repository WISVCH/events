package ch.wisv.events.core.service.product;

import ch.wisv.events.api.request.ProductDto;
import ch.wisv.events.core.exception.normal.ProductInvalidException;
import ch.wisv.events.core.exception.normal.ProductNotFoundException;
import ch.wisv.events.core.exception.runtime.ProductAlreadyLinkedException;
import ch.wisv.events.core.model.event.Event;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.product.Product;
import ch.wisv.events.core.model.product.ProductOverviewRow;
import ch.wisv.events.core.repository.EventOverviewPeriod;
import ch.wisv.events.core.repository.OverviewSearch;
import ch.wisv.events.core.repository.ProductRepository;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/**
 * ProductServiceImpl class.
 */
@Service
public class ProductServiceImpl implements ProductService {

    /** ProductRepository. */
    private final ProductRepository productRepository;

    /**
     * Constructor ProductServiceImpl creates a new ProductServiceImpl instance.
     *
     * @param productRepository of type ProductRepository
     */
    @Autowired
    public ProductServiceImpl(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Get all products.
     *
     * @return List of Products
     */
    @Override
    public List<Product> getAllProducts() {
        return this.productRepository.findAll();
    }

    @Override
    public Page<ProductOverviewRow> getOverview(
            String search, EventOverviewPeriod period, LocalDateTime now, Pageable pageable
    ) {
        return productRepository.findOverview(OverviewSearch.containsPatterns(search), period, now, pageable);
    }

    @Override
    public long count() {
        return productRepository.count();
    }

    /**
     * Get all available products.
     *
     * @return Collection of Products
     */
    @Override
    public List<Product> getAvailableProducts() {
        return productRepository.findAllBySellStartBefore(LocalDateTime.now()).stream()
                .filter(product -> (product.getSellEnd() == null || !product.getSellEnd()
                        .isBefore(LocalDateTime.now())) && (product.getMaxSold() == null || product.getTotalSold() < product.getMaxSold()))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    /**
     * Get possible parent products.
     *
     * @return Collection of Products
     */
    @Override
    public List<Product> getPossibleParentProductsByProduct(Product product) {
        if (product.getEvent() == null) {
            return new ArrayList<>();
        }
        return product.getEvent().getProducts().stream()
                .filter(p -> p.getParentProduct() == null && !p.getKey().equals(product.getKey()))
                .collect(Collectors.toList());
    }

    /**
     * Get the parent, children, and sibling products, including the original product
     *
     * @return Collection of Products
     */
    @Override
    public List<Product> getRelatedProducts(Product product) {
        List<Product> result = new ArrayList<>();
        Product parent = product;
        while (parent.getParentProduct() != null) {
            parent = parent.getParentProduct();
        }
        Queue<Product> q = new LinkedList<>();
        q.add(parent);
        while (!q.isEmpty()) {
            Product p = q.remove();
            result.add(p);
            q.addAll(p.getChildProducts());
        }
        return result;
    }

    /**
     * Get Product by Key.
     *
     * @param key key of a Product
     *
     * @return Product
     */
    @Override
    public Product getByKey(String key) throws ProductNotFoundException {
        Optional<Product> product = productRepository.findByKey(key);

        return product.orElseThrow(() -> new ProductNotFoundException("key " + key));
    }

    /**
     * Add a new Product using a Product.
     *
     * @param product of type Product
     */
    @Override
    public Product create(Product product) throws ProductInvalidException {
        if (product.getSellStart() == null) {
            // Set sell start by default to now.
            product.setSellStart(LocalDateTime.now());
        }

        this.assertIsValidProduct(product);
        this.updateLinkedProducts(product, product.getProducts(), true);

        return productRepository.saveAndFlush(product);
    }

    /**
     * Method create ...
     *
     * @param productDto of type ProductDto
     */
    @Override
    public Product create(ProductDto productDto) throws ProductInvalidException {
        Product product = new Product(productDto);

        return this.create(product);
    }

    /**
     * Update Product using a Product.
     *
     * @param product Product containing the new product information
     */
    @Override
    public Product update(Product product) throws ProductNotFoundException, ProductInvalidException {
        this.assertIsValidProduct(product);

        Product model = this.getByKey(product.getKey());
        this.updateLinkedProducts(product, model.getProducts(), false);

        model.setTitle(product.getTitle());
        model.setDescription(product.getDescription());
        model.setRedirectUrl(product.getRedirectUrl());
        model.setCost(product.getCost());
        model.setVatRate(product.getVatRate());
        model.setMaxSold(product.getMaxSold());
        model.setSellStart(product.getSellStart());
        model.setSellEnd(product.getSellEnd());
        model.setProducts(product.getProducts());
        model.setMaxSoldPerCustomer(product.getMaxSoldPerCustomer());
        model.setChOnly(product.isChOnly());
        model.setReservable(product.isReservable());
        model.setParentProduct(product.getParentProduct());

        this.updateLinkedProducts(product, model.getProducts(), true);
        return productRepository.save(model);
    }

    /**
     * Set the event that owns a Product.
     *
     * @param product Product to associate
     * @param event   Event that owns the product, or null to remove the association
     */
    @Override
    public void setEvent(Product product, Event event) throws ProductNotFoundException {
        Product model = this.getByKey(product.getKey());
        model.setEvent(event);
        productRepository.save(model);
    }

    /**
     * Remove a Product.
     *
     * @param product Product to be deleted.
     */
    @Override
    public void delete(Product product) {
        if (product.isLinked()) {
            throw new ProductAlreadyLinkedException();
        }

        productRepository.delete(product);
    }

    /**
     * Change Product sold count.
     *
     * @param order            of type Order
     * @param reservationCount of type boolean
     * @param decrease         of type boolean
     */
    @Override
    public void increaseProductCount(Order order, boolean reservationCount, boolean decrease) {
        order.getOrderProducts().forEach(orderProduct -> {
            Product product = orderProduct.getProduct();
            int delta = orderProduct.getAmount().intValue() * (decrease ? -1 : 1);

            // Update the counter atomically in the database, then mirror it on the loaded entity so later
            // reads in this request see the change. The counter columns are not updatable through saves.
            if (reservationCount) {
                productRepository.increaseReserved(product.getId(), delta);
                product.increaseReserved(delta);
            } else {
                productRepository.increaseSold(product.getId(), delta);
                product.increaseSold(delta);
            }
        });
    }

    /**
     * Method assertIsValidProduct ...
     *
     * @param product of type Product
     */
    private void assertIsValidProduct(Product product) throws ProductInvalidException {
        if (product.getTitle() == null || product.getTitle().equals("")) {
            throw new ProductInvalidException("Title is required, and therefore should be filled in!");
        }

        if (product.getSellStart() == null) {
            throw new ProductInvalidException("Starting date for selling is required, and therefore should be filled in!");
        }

        if (product.getSellEnd() != null && product.getSellStart().isAfter(product.getSellEnd())) {
            throw new ProductInvalidException("Starting date for selling should be before the ending time");
        }

        if (product.getCost() == null) {
            throw new ProductInvalidException("Price is required, and therefore should be filled in!");
        }

        if (product.getVatRate() == null) {
            throw new ProductInvalidException("VAT rate is required, and therefore should be filled in!");
        }

        if (product.getProducts().stream().distinct().count() != product.getProducts().size()) {
            throw new ProductInvalidException("It is not possible to add the same product twice or more!");
        }

        if (product.getParentProduct() == null && (product.getMaxSoldPerCustomer() == null || product.getMaxSoldPerCustomer() < 1 || product.getMaxSoldPerCustomer() > 25)) {
            throw new ProductInvalidException("Max sold per customer should be between 1 and 25!");
        }

        if (product.getParentProduct() != null && product.getChildProducts() != null && product.getChildProducts().size() > 0) {
            throw new ProductInvalidException("A product can not have a parent product and be a parent product at the same time!");
        }
    }

    /**
     * Update the linked status of Products.
     *
     * @param product  of type Product
     * @param products List of Products
     * @param linked   linked status
     */
    private void updateLinkedProducts(Product product, List<Product> products, boolean linked) {
        products.forEach(p -> {
            p.setLinked(linked);
            p.setSellEnd((linked) ? product.getSellEnd() : null);

            productRepository.save(p);
        });
    }
}
