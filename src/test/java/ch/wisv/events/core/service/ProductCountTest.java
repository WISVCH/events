package ch.wisv.events.core.service;

import ch.wisv.events.ControllerTest;
import ch.wisv.events.EventsApplicationTest;
import ch.wisv.events.core.model.order.Order;
import ch.wisv.events.core.model.order.OrderStatus;
import ch.wisv.events.core.model.product.Product;
import ch.wisv.events.core.service.product.ProductService;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
import static org.junit.Assert.assertEquals;

/**
 * Tests that the Product sold/reserved counters are changed in the database on order status changes, and that
 * saving a Product entity can not overwrite them with a stale value.
 */
@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = EventsApplicationTest.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class ProductCountTest extends ControllerTest {

    @Autowired
    private ProductService productService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    public void testPaidIncreasesSold() throws Exception {
        Product product = this.createProduct();
        Order order = this.createOrderSingleProduct(this.createCustomer(), product, 3L, OrderStatus.ASSIGNED, "test");

        orderService.updateOrderStatus(order, OrderStatus.PAID);

        assertCounters(product, 3, 0);
    }

    @Test
    public void testReservationThenPaidMovesReservedToSold() throws Exception {
        Product product = this.createProduct();
        Order order = this.createOrderSingleProduct(this.createCustomer(), product, 2L, OrderStatus.ASSIGNED, "test");

        orderService.updateOrderStatus(order, OrderStatus.RESERVATION);
        assertCounters(product, 0, 2);

        orderService.updateOrderStatus(order, OrderStatus.PAID);
        assertCounters(product, 2, 0);
    }

    @Test
    public void testPaidThenRejectedRevertsSold() throws Exception {
        Product product = this.createProduct();
        Order order = this.createOrderSingleProduct(this.createCustomer(), product, 2L, OrderStatus.ASSIGNED, "test");

        orderService.updateOrderStatus(order, OrderStatus.PAID);
        assertCounters(product, 2, 0);

        orderService.updateOrderStatus(order, OrderStatus.REJECTED);
        assertCounters(product, 0, 0);
    }

    @Test
    public void testChildProductCountsOnOwnRowAndInParentTotal() throws Exception {
        Product parent = this.createProduct();
        parent.setMaxSold(10);
        Product child = this.createProduct();
        child.setParentProduct(parent);
        productRepository.saveAndFlush(child);
        parent.setChildProducts(new ArrayList<>(List.of(child)));

        Order order = this.createOrderSingleProduct(this.createCustomer(), child, 2L, OrderStatus.ASSIGNED, "test");
        orderService.updateOrderStatus(order, OrderStatus.PAID);

        assertCounters(child, 2, 0);
        assertCounters(parent, 0, 0);
        assertEquals(Integer.valueOf(2), parent.getTotalSold());
        assertEquals(Integer.valueOf(2), child.getTotalSold());
    }

    @Test
    public void testStaleSaveDoesNotOverwriteCounters() throws Exception {
        Product product = this.createProduct();

        // Another request changes the counters in the database; this entity still holds 0.
        productRepository.increaseSold(product.getId(), 5);
        productRepository.increaseReserved(product.getId(), 3);
        assertEquals(0, product.getSold());

        product.setTitle("Updated title");
        productService.update(product);
        productRepository.flush();

        assertEquals(Integer.valueOf(5), dbCounter(product, "sold"));
        assertEquals(Integer.valueOf(3), dbCounter(product, "reserved"));
        assertEquals("Updated title", jdbcTemplate.queryForObject(
                "select title from product where id = ?", String.class, product.getId()));
    }

    private void assertCounters(Product product, int sold, int reserved) {
        assertEquals(sold, product.getSold());
        assertEquals(reserved, product.getReserved());
        assertEquals(Integer.valueOf(sold), dbCounter(product, "sold"));
        assertEquals(Integer.valueOf(reserved), dbCounter(product, "reserved"));
    }

    private Integer dbCounter(Product product, String column) {
        String sql = "sold".equals(column)
                ? "select sold from product where id = ?"
                : "select reserved from product where id = ?";

        return jdbcTemplate.queryForObject(sql, Integer.class, product.getId());
    }
}
