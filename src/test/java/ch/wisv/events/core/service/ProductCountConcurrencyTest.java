package ch.wisv.events.core.service;

import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderProduct;
import ch.wisv.events.core.model.product.Product;
import ch.wisv.events.core.repository.ProductRepository;
import ch.wisv.events.core.service.product.ProductService;
import ch.wisv.events.core.util.VatRate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import static org.junit.Assert.assertEquals;

/**
 * Runs increaseProductCount from several threads at once, outside a test transaction, to check that no
 * counter update gets lost (issue #454).
 */
@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class ProductCountConcurrencyTest {

    private static final int THREADS = 8;

    private static final int ORDERS_PER_THREAD = 25;

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository productRepository;

    private Product product;

    @Before
    public void setUp() {
        product = new Product();
        product.setTitle("Concurrency product");
        product.setCost(1.d);
        product.setVatRate(VatRate.VAT_HIGH);
        product.setSellStart(LocalDateTime.now());
        product.setProducts(new ArrayList<>());
        product.setMaxSoldPerCustomer(1);
        product = productRepository.saveAndFlush(product);
    }

    @After
    public void tearDown() {
        productRepository.deleteById(product.getId());
    }

    @Test
    public void testConcurrentIncreasesAreNotLost() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < THREADS; i++) {
            futures.add(executor.submit(() -> {
                start.await();
                for (int j = 0; j < ORDERS_PER_THREAD; j++) {
                    // Every "request" works on its own copy of the product, as separate HTTP requests would.
                    Product copy = productRepository.findById(product.getId()).orElseThrow();
                    productService.increaseProductCount(createOrder(copy, 2L), false, false);
                    productService.increaseProductCount(createOrder(copy, 1L), true, false);
                }
                return null;
            }));
        }

        start.countDown();
        try {
            for (Future<?> future : futures) {
                future.get(60, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        Product result = productRepository.findById(product.getId()).orElseThrow();
        assertEquals(THREADS * ORDERS_PER_THREAD * 2, result.getSold());
        assertEquals(THREADS * ORDERS_PER_THREAD, result.getReserved());
    }

    private Order createOrder(Product product, Long amount) {
        Order order = new Order();
        order.addOrderProduct(new OrderProduct(product, product.getCost(), amount));

        return order;
    }
}
